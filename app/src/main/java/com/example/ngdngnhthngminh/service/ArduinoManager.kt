package com.example.ngdngnhthngminh.service

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.util.Log
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import kotlinx.coroutines.*
import java.io.IOException
import java.net.Socket
import java.io.OutputStream
import java.io.InputStream
import com.example.ngdngnhthngminh.data.DeviceRepository

class ArduinoManager private constructor(private val context: Context) {
    
    private val deviceRepository: DeviceRepository by lazy { DeviceRepository.getInstance(context) }
    
    companion object {
        private const val TAG = "ArduinoManager"
        private const val BAUD_RATE = 9600  // Dùng 9600 (Arduino mặc định)
        private const val TIMEOUT = 50  // Giảm timeout xuống 50ms (từ 1000ms)
        
        // Cáº¥u hĂ¬nh TCP Bridge (cho development trĂªn mĂ¡y tĂ­nh)
        // Thay Ä‘á»•i IP nĂ y thĂ nh IP cá»§a mĂ¡y tĂ­nh cháº¡y bridge server
        // Äá»ƒ tĂ¬m IP: Cháº¡y bridge server vĂ  xem IP hiá»ƒn thá»‹, hoáº·c dĂ¹ng: ipconfig (Windows) / ifconfig (Linux/Mac)
        private const val TCP_BRIDGE_HOST = "192.168.88.224"  // IP mĂ¡y tĂ­nh (cho thiáº¿t bá»‹ tháº­t qua WiFi)
        // Náº¿u dĂ¹ng Android Emulator, Ä‘á»•i thĂ nh "10.0.2.2"
        private const val TCP_BRIDGE_PORT = 8888
        
        // Pin mapping sáº½ Ä‘Æ°á»£c láº¥y tá»« database thay vĂ¬ hardcode
        
        @Volatile
        private var INSTANCE: ArduinoManager? = null
        
        fun getInstance(context: Context): ArduinoManager {
            return INSTANCE ?: synchronized(this) {
                val instance = ArduinoManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
    
    private var usbSerialPort: UsbSerialPort? = null
    private var tcpSocket: Socket? = null
    private var tcpOutputStream: OutputStream? = null
    private var tcpInputStream: InputStream? = null
    private val usbManager: UsbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var isConnected = false
    private var connectionMode: ConnectionMode = ConnectionMode.USB
    // Debounce Ä‘á»ƒ trĂ¡nh gá»­i lá»‡nh quĂ¡ nhanh (giáº£m xuá»‘ng tá»‘i thiá»ƒu)
    private val lastCommandTime = mutableMapOf<String, Long>()
    private val lastCommandState = mutableMapOf<String, Boolean>() // LÆ°u state cuá»‘i cĂ¹ng
    private val lastSentCommand = mutableMapOf<String, Pair<Long, Boolean>>() // LÆ°u lá»‡nh cuá»‘i cĂ¹ng Ä‘Ă£ gá»­i
    private val COMMAND_DEBOUNCE_MS = 0L // 0ms - Không debounce để giảm độ trễ tối đa
    private val controlDeviceLock = java.util.concurrent.locks.ReentrantLock()
    private val globalCommandLock = java.util.concurrent.locks.ReentrantLock() // Lock toĂ n cá»¥c Ä‘á»ƒ trĂ¡nh gá»­i Ä‘á»“ng thá»i
    
    // Cache device pin Ä‘á»ƒ trĂ¡nh query database má»—i láº§n
    private val devicePinCache = mutableMapOf<String, Int?>()
    
    enum class ConnectionMode {
        USB,    // Káº¿t ná»‘i trá»±c tiáº¿p qua USB
        TCP     // Káº¿t ná»‘i qua TCP bridge (cho development)
    }
    
    /**
     * Káº¿t ná»‘i vá»›i Arduino qua USB
     */
    private fun connectUSB(): Boolean {
        return try {
            val availableDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)
            
            if (availableDrivers.isEmpty()) {
                Log.d(TAG, "KhĂ´ng tĂ¬m tháº¥y thiáº¿t bá»‹ USB serial, thá»­ káº¿t ná»‘i TCP...")
                return false
            }
            
            // TĂ¬m driver phĂ¹ há»£p (thÆ°á»ng lĂ  driver Ä‘áº§u tiĂªn)
            val driver = availableDrivers.firstOrNull()
            if (driver == null) {
                Log.d(TAG, "KhĂ´ng tĂ¬m tháº¥y driver USB serial phĂ¹ há»£p, thá»­ káº¿t ná»‘i TCP...")
                return false
            }
            
            val usbDevice: UsbDevice = driver.device
            
            // Kiá»ƒm tra quyá»n truy cáº­p USB
            if (!usbManager.hasPermission(usbDevice)) {
                Log.d(TAG, "KhĂ´ng cĂ³ quyá»n truy cáº­p USB, thá»­ káº¿t ná»‘i TCP...")
                return false
            }
            
            // Má»Ÿ káº¿t ná»‘i
            val port = driver.ports[0] // Arduino Uno thÆ°á»ng cĂ³ 1 port
            port.open(usbManager.openDevice(usbDevice))
            port.setParameters(BAUD_RATE, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            
            usbSerialPort = port
            connectionMode = ConnectionMode.USB
            isConnected = true
            
            Log.d(TAG, "ÄĂ£ káº¿t ná»‘i vá»›i Arduino qua USB thĂ nh cĂ´ng")
            true
        } catch (e: Exception) {
            Log.d(TAG, "Lá»—i khi káº¿t ná»‘i USB: ${e.message}, thá»­ káº¿t ná»‘i TCP...")
            false
        }
    }
    
    /**
     * Káº¿t ná»‘i vá»›i Arduino qua TCP Bridge (cho development trĂªn mĂ¡y tĂ­nh)
     */
    private fun connectTCP(): Boolean {
        return try {
            Log.d(TAG, "Đang kết nối với TCP Bridge tại $TCP_BRIDGE_HOST:$TCP_BRIDGE_PORT...")
            val socket = Socket(TCP_BRIDGE_HOST, TCP_BRIDGE_PORT)
            socket.soTimeout = TIMEOUT
            // Bật TCP_NODELAY để giảm độ trễ TCP (gửi ngay không đợi buffer đầy)
            socket.tcpNoDelay = true
            
            tcpSocket = socket
            tcpOutputStream = socket.getOutputStream()
            tcpInputStream = socket.getInputStream()
            connectionMode = ConnectionMode.TCP
            isConnected = true
            
            Log.d(TAG, "ÄĂ£ káº¿t ná»‘i vá»›i Arduino qua TCP Bridge thĂ nh cĂ´ng")
            true
        } catch (e: java.net.ConnectException) {
            Log.e(TAG, "❌ KHÔNG THỂ KẾT NỐI với TCP Bridge tại $TCP_BRIDGE_HOST:$TCP_BRIDGE_PORT")
            Log.e(TAG, "Nguyên nhân có thể:")
            Log.e(TAG, "  1. Bridge server chưa được chạy (chạy: python arduino_bridge_server.py)")
            Log.e(TAG, "  2. IP không đúng (IP hiện tại: $TCP_BRIDGE_HOST)")
            Log.e(TAG, "  3. Firewall đang chặn port $TCP_BRIDGE_PORT")
            Log.e(TAG, "  4. Thiết bị Android và máy tính không cùng mạng WiFi")
            false
        } catch (e: java.net.SocketTimeoutException) {
            Log.e(TAG, "⏱️ Kết nối TCP timeout - Server không phản hồi")
            Log.e(TAG, "Kiểm tra: Bridge server có đang chạy không?")
            false
        } catch (e: java.net.UnknownHostException) {
            Log.e(TAG, "❌ Không tìm thấy host: $TCP_BRIDGE_HOST")
            Log.e(TAG, "Kiểm tra: IP có đúng không? Thiết bị có cùng mạng WiFi không?")
            false
        } catch (e: Exception) {
            Log.e(TAG, "❌ Lỗi khi kết nối TCP: ${e.javaClass.simpleName} - ${e.message}")
            e.printStackTrace()
            false
        }
    }
    
    /**
     * Káº¿t ná»‘i vá»›i Arduino (thá»­ USB trÆ°á»›c, náº¿u khĂ´ng Ä‘Æ°á»£c thĂ¬ dĂ¹ng TCP)
     */
    fun connect(): Boolean {
        // Thá»­ káº¿t ná»‘i USB trÆ°á»›c
        if (connectUSB()) {
            return true
        }
        
        // Náº¿u USB khĂ´ng Ä‘Æ°á»£c, thá»­ TCP (cho development)
        if (connectTCP()) {
            return true
        }
        
        isConnected = false
        Log.e(TAG, "❌ KHÔNG THỂ KẾT NỐI với Arduino")
        Log.e(TAG, "Đã thử: USB → TCP Bridge")
        Log.e(TAG, "Hướng dẫn khắc phục:")
        Log.e(TAG, "  1. Kiểm tra Arduino đã kết nối USB chưa (cho USB)")
        Log.e(TAG, "  2. Chạy bridge server: python arduino_bridge_server.py (cho TCP)")
        Log.e(TAG, "  3. Kiểm tra IP trong code: $TCP_BRIDGE_HOST:$TCP_BRIDGE_PORT")
        Log.e(TAG, "  4. Đảm bảo thiết bị Android và máy tính cùng mạng WiFi")
        return false
    }
    
    /**
     * Ngáº¯t káº¿t ná»‘i vá»›i Arduino
     */
    fun disconnect() {
        try {
            when (connectionMode) {
                ConnectionMode.USB -> {
                    usbSerialPort?.close()
                    usbSerialPort = null
                }
                ConnectionMode.TCP -> {
                    tcpSocket?.close()
                    tcpSocket = null
                    tcpOutputStream = null
                    tcpInputStream = null
                }
            }
            isConnected = false
            Log.d(TAG, "ÄĂ£ ngáº¯t káº¿t ná»‘i vá»›i Arduino")
        } catch (e: Exception) {
            Log.e(TAG, "Lá»—i khi ngáº¯t káº¿t ná»‘i: ${e.message}", e)
        }
    }
    
    /**
     * Gá»­i lá»‡nh Ä‘iá»u khiá»ƒn thiáº¿t bá»‹
     * @param deviceId ID cá»§a thiáº¿t bá»‹ (1-10)
     * @param turnOn true Ä‘á»ƒ báº­t (HIGH), false Ä‘á»ƒ táº¯t (LOW)
     */
    fun controlDevice(deviceId: String, turnOn: Boolean) {
        scope.launch(Dispatchers.IO) { // Sá»­ dá»¥ng IO dispatcher Ä‘á»ƒ tá»‘i Æ°u
            // Sá»­ dá»¥ng global lock vá»›i timeout ngáº¯n hÆ¡n Ä‘á»ƒ tÄƒng tá»‘c Ä‘á»™
            if (!globalCommandLock.tryLock()) {
                Log.d(TAG, "Bá» qua lá»‡nh cho device $deviceId (Ä‘ang xá»­ lĂ½ lá»‡nh khĂ¡c)")
                return@launch
            }
            
            try {
                // Sá»­ dá»¥ng lock vá»›i timeout ngáº¯n Ä‘á»ƒ tÄƒng tá»‘c Ä‘á»™
                if (!controlDeviceLock.tryLock()) {
                    Log.d(TAG, "Bá» qua lá»‡nh cho device $deviceId (Ä‘ang xá»­ lĂ½ lá»‡nh khĂ¡c)")
                    return@launch
                }
                
                try {
                // Láº¥y pin tá»« cache hoáº·c database (cache Ä‘á»ƒ tÄƒng tá»‘c)
                var pin = devicePinCache[deviceId]
                if (pin == null) {
                    val device = deviceRepository.getDeviceById(deviceId)
                    pin = device?.arduinoPin
                    devicePinCache[deviceId] = pin
                }
                
                if (pin == null) {
                    Log.e(TAG, "Thiáº¿t bá»‹ $deviceId chÆ°a Ä‘Æ°á»£c cáº¥u hĂ¬nh pin Arduino")
                    return@launch
                }
                
                // Kiá»ƒm tra pin há»£p lá»‡ (4-13)
                if (pin < 4 || pin > 13) {
                    Log.e(TAG, "Pin $pin khĂ´ng há»£p lá»‡. Pin pháº£i tá»« 4-13")
                    return@launch
                }
                
                // Debounce: Kiá»ƒm tra xem Ä‘Ă£ gá»­i lá»‡nh gáº§n Ä‘Ă¢y chÆ°a
                val now = System.currentTimeMillis()
                val lastSent = lastSentCommand[deviceId]
                
                // Kiá»ƒm tra xem cĂ³ pháº£i lá»‡nh trĂ¹ng láº·p khĂ´ng
                if (lastSent != null) {
                    val (lastSentTime, lastSentState) = lastSent
                    val timeDiff = now - lastSentTime
                    
                // Chá»‰ debounce náº¿u cĂ¹ng state (trĂ¡nh spam cĂ¹ng lá»‡nh)
                if (lastSentState == turnOn && timeDiff < COMMAND_DEBOUNCE_MS) {
                    Log.d(TAG, "Bá» qua lá»‡nh cho device $deviceId (debounce - cĂ¹ng state, cĂ¡ch ${timeDiff}ms)")
                    return@launch
                }
                
                // Cho phĂ©p gá»­i ngay náº¿u state khĂ¡c (toggle)
                }
                
                // ÄĂ¡nh dáº¥u Ä‘Ă£ gá»­i lá»‡nh nĂ y
                lastSentCommand[deviceId] = Pair(now, turnOn)
                lastCommandTime[deviceId] = now
                lastCommandState[deviceId] = turnOn
                
                if (!isConnected) {
                    // Thá»­ káº¿t ná»‘i láº¡i
                    if (!connect()) {
                        Log.e(TAG, "KhĂ´ng thá»ƒ káº¿t ná»‘i vá»›i Arduino")
                        return@launch
                    }
                }
                
                // Táº¡o lá»‡nh: "PIN:STATE\n" (vĂ­ dá»¥: "4:HIGH\n" hoáº·c "4:LOW\n")
                val command = "$pin:${if (turnOn) "HIGH" else "LOW"}\n"
                val commandBytes = command.toByteArray()
                
                // Gá»­i lá»‡nh tĂ¹y theo cháº¿ Ä‘á»™ káº¿t ná»‘i
                when (connectionMode) {
                    ConnectionMode.USB -> {
                        if (usbSerialPort == null) {
                            Log.e(TAG, "USB port chÆ°a Ä‘Æ°á»£c khá»Ÿi táº¡o")
                            return@launch
                        }
                        usbSerialPort?.write(commandBytes, TIMEOUT)
                        
                        // Äá»c pháº£n há»“i khĂ´ng Ä‘á»“ng bá»™ (khĂ´ng block) - khĂ´ng delay
                        // Gá»­i lá»‡nh xong lĂ  xong, khĂ´ng Ä‘á»£i pháº£n há»“i Ä‘á»ƒ tÄƒng tá»‘c Ä‘á»™
                        // Náº¿u cáº§n pháº£n há»“i, cĂ³ thá»ƒ Ä‘á»c sau trong coroutine riĂªng
                    }
                    ConnectionMode.TCP -> {
                        if (tcpOutputStream == null || tcpSocket == null || tcpSocket!!.isClosed) {
                            Log.e(TAG, "TCP connection chÆ°a Ä‘Æ°á»£c khá»Ÿi táº¡o hoáº·c Ä‘Ă£ Ä‘Ă³ng")
                            // Thá»­ káº¿t ná»‘i láº¡i
                            try {
                                if (!connect()) {
                                    Log.e(TAG, "KhĂ´ng thá»ƒ káº¿t ná»‘i láº¡i TCP")
                                    return@launch
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "Lá»—i khi káº¿t ná»‘i láº¡i TCP: ${e.message}")
                                return@launch
                            }
                        }
                        
                        try {
                            // Kiá»ƒm tra láº¡i sau khi reconnect
                            if (tcpOutputStream == null) {
                                Log.e(TAG, "TCP output stream váº«n null sau khi reconnect")
                                return@launch
                            }
                            
                            tcpOutputStream?.write(commandBytes)
                            tcpOutputStream?.flush()
                            
                            // KhĂ´ng Ä‘á»c pháº£n há»“i Ä‘á»ƒ tÄƒng tá»‘c Ä‘á»™ gá»­i lá»‡nh
                            // Lá»‡nh Ä‘Ă£ Ä‘Æ°á»£c gá»­i vĂ  flush, khĂ´ng cáº§n Ä‘á»£i pháº£n há»“i
                        } catch (e: IOException) {
                            Log.e(TAG, "Lá»—i IO khi gá»­i lá»‡nh TCP: ${e.message}")
                            // ÄĂ¡nh dáº¥u disconnected nhÆ°ng khĂ´ng crash app
                            try {
                                isConnected = false
                                // KhĂ´ng thá»­ reconnect ngay, Ä‘á»ƒ trĂ¡nh loop
                            } catch (ex: Exception) {
                                Log.e(TAG, "Lá»—i khi Ä‘Ă¡nh dáº¥u disconnected: ${ex.message}")
                            }
                        } catch (e: Exception) {
                            // Catch táº¥t cáº£ exception khĂ¡c
                            Log.e(TAG, "Lá»—i khĂ´ng xĂ¡c Ä‘á»‹nh khi gá»­i lá»‡nh TCP: ${e.message}", e)
                        }
                    }
                }
                
                Log.d(TAG, "ÄĂ£ gá»­i lá»‡nh: $command cho device ID: $deviceId (Pin: $pin) qua ${connectionMode.name}")
                
            } catch (e: IOException) {
                Log.e(TAG, "Lá»—i IO khi gá»­i lá»‡nh: ${e.message}", e)
                // KhĂ´ng crash app, chá»‰ Ä‘Ă¡nh dáº¥u disconnected
                try {
                    isConnected = false
                } catch (ex: Exception) {
                    Log.e(TAG, "Lá»—i khi Ä‘Ă¡nh dáº¥u disconnected: ${ex.message}")
                }
            } catch (e: Exception) {
                // Catch táº¥t cáº£ exception Ä‘á»ƒ khĂ´ng crash app
                Log.e(TAG, "Lá»—i khi Ä‘iá»u khiá»ƒn thiáº¿t bá»‹: ${e.message}", e)
                e.printStackTrace()
                } finally {
                    try {
                        controlDeviceLock.unlock()
                    } catch (e: Exception) {
                        Log.e(TAG, "Lá»—i khi unlock: ${e.message}")
                    }
                }
            } finally {
                try {
                    globalCommandLock.unlock()
                } catch (e: Exception) {
                    Log.e(TAG, "Lá»—i khi unlock global lock: ${e.message}")
                }
            }
        }
    }
    
    /**
     * Kiá»ƒm tra tráº¡ng thĂ¡i káº¿t ná»‘i
     */
    fun isConnected(): Boolean {
        return when (connectionMode) {
            ConnectionMode.USB -> isConnected && usbSerialPort != null
            ConnectionMode.TCP -> isConnected && tcpSocket != null && !tcpSocket!!.isClosed
        }
    }
    
    /**
     * Láº¥y cháº¿ Ä‘á»™ káº¿t ná»‘i hiá»‡n táº¡i
     */
    fun getConnectionMode(): ConnectionMode {
        return connectionMode
    }
    
    /**
     * Khá»Ÿi táº¡o vĂ  tá»± Ä‘á»™ng káº¿t ná»‘i khi app khá»Ÿi Ä‘á»™ng
     */
    fun initialize() {
        scope.launch {
            delay(100) // Giảm delay xuống 100ms (từ 1000ms) để kết nối nhanh hơn
            connect()
        }
    }
    
    /**
     * Cleanup khi app Ä‘Ă³ng
     */
    fun cleanup() {
        disconnect()
        scope.cancel()
        devicePinCache.clear()
    }
    
    /**
     * Invalidate cache khi device Ä‘Æ°á»£c cáº­p nháº­t
     */
    fun invalidateDeviceCache(deviceId: String) {
        devicePinCache.remove(deviceId)
    }
}

