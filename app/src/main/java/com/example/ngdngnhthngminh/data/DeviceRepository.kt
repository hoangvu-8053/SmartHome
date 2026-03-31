package com.example.ngdngnhthngminh.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.map
import com.example.ngdngnhthngminh.data.database.AlertEntity
import com.example.ngdngnhthngminh.data.database.DeviceEntity
import com.example.ngdngnhthngminh.data.database.SmartHomeDatabase
import com.example.ngdngnhthngminh.data.DeviceType
import com.example.ngdngnhthngminh.service.ArduinoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.*

class DeviceRepository(context: Context) {
    private val database = SmartHomeDatabase.getDatabase(context)
    private val deviceDao = database.deviceDao()
    private val alertDao = database.alertDao()
    private val coroutineScope = CoroutineScope(Dispatchers.IO)
    private val arduinoManager: ArduinoManager by lazy { ArduinoManager.getInstance(context) }
    
    // LiveData từ database, tự động chuyển đổi Entity sang Model
    val devices: LiveData<List<Device>> = deviceDao.getAllDevices().map { entities ->
        entities.map { it.toDevice() }
    }
    
    val alerts: LiveData<List<Alert>> = alertDao.getAllAlerts().map { entities ->
        entities.map { it.toAlert() }
    }
    
    private val handler = Handler(Looper.getMainLooper())
    private var checkScheduleRunnable: Runnable? = null

    companion object {
        @Volatile
        private var INSTANCE: DeviceRepository? = null

        fun getInstance(context: Context): DeviceRepository {
            return INSTANCE ?: synchronized(this) {
                val instance = DeviceRepository(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }

    init {
        // Khởi tạo dữ liệu mẫu nếu database trống
        coroutineScope.launch {
            try {
                val existingDevices = deviceDao.getAllDevicesSync()
                if (existingDevices.isEmpty()) {
                    initializeSampleDevices()
                }
            } catch (e: Exception) {
                android.util.Log.e("DeviceRepository", "Lỗi khi khởi tạo database: ${e.message}", e)
                // Thử khởi tạo lại dữ liệu mẫu
                try {
                    initializeSampleDevices()
                } catch (e2: Exception) {
                    android.util.Log.e("DeviceRepository", "Lỗi khi khởi tạo dữ liệu mẫu: ${e2.message}", e2)
                }
            }
        }
    }
    
    fun startScheduleChecker() {
        if (checkScheduleRunnable != null) return // Đã chạy rồi
        
        checkScheduleRunnable = object : Runnable {
            override fun run() {
                checkScheduledDevices()
                // Kiểm tra mỗi 30 giây
                handler.postDelayed(this, 30000)
            }
        }
        handler.post(checkScheduleRunnable!!)
    }
    
    fun stopScheduleChecker() {
        checkScheduleRunnable?.let {
            handler.removeCallbacks(it)
            checkScheduleRunnable = null
        }
    }
    
    fun checkScheduledDevicesNow() {
        checkScheduledDevices()
    }
    
    // Lock để tránh race condition khi check schedule
    private var isCheckingSchedule = false
    // Set để lưu các device đã execute trong lần check này
    private val executedDevices = mutableSetOf<String>()
    
    fun checkScheduledDevices() {
        // Tránh multiple concurrent executions
        if (isCheckingSchedule) {
            return
        }
        
        coroutineScope.launch {
            try {
                isCheckingSchedule = true
                
                val currentDevices = deviceDao.getAllDevicesSync()
                val now = Date()
                val nowMillis = now.time
                
                currentDevices.forEach { deviceEntity ->
                    val device = deviceEntity.toDevice()
                    if (device.isScheduled && device.scheduleTime != null) {
                        // Kiểm tra xem device đã được execute chưa
                        if (executedDevices.contains(device.id)) {
                            return@forEach
                        }
                        
                        // Kiểm tra xem đã đến giờ chưa (chính xác đến từng giây)
                        val scheduleMillis = device.scheduleTime.time
                        val timeDiff = nowMillis - scheduleMillis
                        
                        // Chỉ thực thi khi vừa đến giờ (0-1000ms) để tránh trigger lại
                        // Tăng window time lên 1 giây để đảm bảo không bỏ lỡ nhưng vẫn chỉ trigger 1 lần
                        if (timeDiff >= 0 && timeDiff <= 1000) { // Trong vòng 1 giây đầu
                            // Đánh dấu device đã được execute NGAY LẬP TỨC
                            executedDevices.add(device.id)
                            
                            // Thực thi hẹn giờ - bật hoặc tắt theo scheduleTurnOn
                            val newStatus = if (device.scheduleTurnOn) {
                                DeviceStatus.ON
                            } else {
                                DeviceStatus.OFF
                            }
                            
                            // Cập nhật ngay lập tức để tránh trigger lại
                            val updatedDevice = device.copy(
                                status = newStatus,
                                isScheduled = false,
                                scheduleTime = null,
                                scheduleTurnOn = true,
                                lastUpdate = now
                            )
                            
                            // Update database TRƯỚC để đảm bảo không trigger lại
                            deviceDao.updateDevice(DeviceEntity.fromDevice(updatedDevice))
                            
                            // Đợi một chút để đảm bảo database đã update hoàn toàn
                            kotlinx.coroutines.delay(200)
                            
                            // Gửi lệnh điều khiển đến Arduino khi hẹn giờ thực thi (CHỈ 1 LẦN)
                            // Bọc trong try-catch để không crash app
                            try {
                                arduinoManager.controlDevice(device.id, newStatus == DeviceStatus.ON)
                            } catch (e: Exception) {
                                // Log lỗi nhưng không crash
                                android.util.Log.e("DeviceRepository", "Lỗi khi gửi lệnh đến Arduino: ${e.message}", e)
                            }
                            
                            // Tạo thông báo
                            val alert = Alert(
                                id = UUID.randomUUID().toString(),
                                type = AlertType.DEVICE_FAILURE,
                                message = "Thiết bị '${device.name}' đã được tự động ${if (newStatus == DeviceStatus.ON) "bật" else "tắt"} theo lịch hẹn giờ",
                                deviceName = device.name,
                                severity = AlertSeverity.LOW
                            )
                            addAlert(alert)
                            
                            // Xóa khỏi executed list sau 5 giây để cleanup
                            kotlinx.coroutines.delay(5000)
                            executedDevices.remove(device.id)
                        }
                    } else {
                        // Nếu device không còn scheduled, xóa khỏi executed list ngay lập tức
                        executedDevices.remove(device.id)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isCheckingSchedule = false
            }
        }
    }

    private fun initializeSampleDevices() {
        coroutineScope.launch {
            val sampleDevices = listOf(
                Device(
                    id = "1",
                    name = "Đèn phòng khách",
                    type = DeviceType.LIGHT,
                    status = DeviceStatus.OFF,
                    location = "Phòng khách",
                    powerConsumption = 15f,
                    arduinoPin = 4
                ),
                Device(
                    id = "2",
                    name = "Đèn phòng ngủ",
                    type = DeviceType.LIGHT,
                    status = DeviceStatus.OFF,
                    location = "Phòng ngủ",
                    powerConsumption = 12f,
                    arduinoPin = 5
                ),
                Device(
                    id = "3",
                    name = "Máy lạnh phòng khách",
                    type = DeviceType.AIR_CONDITIONER,
                    status = DeviceStatus.OFF,
                    location = "Phòng khách",
                    powerConsumption = 1500f,
                    arduinoPin = 6
                ),
                Device(
                    id = "4",
                    name = "Quạt trần",
                    type = DeviceType.FAN,
                    status = DeviceStatus.OFF,
                    location = "Phòng khách",
                    powerConsumption = 60f,
                    arduinoPin = 7
                ),
                Device(
                    id = "5",
                    name = "Tivi",
                    type = DeviceType.TV,
                    status = DeviceStatus.OFF,
                    location = "Phòng khách",
                    powerConsumption = 120f,
                    arduinoPin = 8
                ),
                Device(
                    id = "6",
                    name = "Tủ lạnh",
                    type = DeviceType.REFRIGERATOR,
                    status = DeviceStatus.OFF,
                    location = "Nhà bếp",
                    powerConsumption = 200f,
                    arduinoPin = 9
                ),
                Device(
                    id = "7",
                    name = "Máy giặt",
                    type = DeviceType.WASHING_MACHINE,
                    status = DeviceStatus.OFF,
                    location = "Phòng giặt",
                    powerConsumption = 500f,
                    arduinoPin = 10
                ),
                Device(
                    id = "8",
                    name = "Camera an ninh",
                    type = DeviceType.CAMERA,
                    status = DeviceStatus.OFF,
                    location = "Cửa trước",
                    powerConsumption = 5f,
                    arduinoPin = 11
                ),
                Device(
                    id = "9",
                    name = "Cảm biến khói",
                    type = DeviceType.SENSOR,
                    status = DeviceStatus.OFF,
                    location = "Phòng khách",
                    powerConsumption = 2f,
                    arduinoPin = 12
                ),
                Device(
                    id = "10",
                    name = "Máy nước nóng",
                    type = DeviceType.WATER_HEATER,
                    status = DeviceStatus.OFF,
                    location = "Phòng tắm",
                    powerConsumption = 2000f,
                    arduinoPin = 13
                )
            )
            
            val entities = sampleDevices.map { DeviceEntity.fromDevice(it) }
            deviceDao.insertAllDevices(entities)
        }
    }

    fun toggleDevice(deviceId: String) {
        coroutineScope.launch {
            try {
                val deviceEntity = deviceDao.getDeviceById(deviceId)
                if (deviceEntity != null) {
                    val device = deviceEntity.toDevice()
                    
                    // Hủy schedule nếu đang có
                    val newStatus = when (device.status) {
                        DeviceStatus.ON -> DeviceStatus.OFF
                        DeviceStatus.OFF -> DeviceStatus.ON
                        DeviceStatus.SCHEDULED -> {
                            // Nếu đang scheduled, toggle theo trạng thái hiện tại
                            if (device.scheduleTurnOn) DeviceStatus.OFF else DeviceStatus.ON
                        }
                        else -> device.status
                    }
                    
                    val updatedDevice = device.copy(
                        status = newStatus, 
                        isScheduled = false, // Hủy schedule khi user toggle thủ công
                        scheduleTime = null,
                        lastUpdate = Date()
                    )
                    deviceDao.updateDevice(DeviceEntity.fromDevice(updatedDevice))
                    
                    // Gửi lệnh điều khiển đến Arduino
                    val turnOn = newStatus == DeviceStatus.ON
                    try {
                        arduinoManager.controlDevice(deviceId, turnOn)
                    } catch (e: Exception) {
                        // Log lỗi nhưng không crash app
                        android.util.Log.e("DeviceRepository", "Lỗi khi gửi lệnh đến Arduino: ${e.message}", e)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun scheduleDevice(deviceId: String, scheduleTime: Date, turnOn: Boolean, context: android.content.Context? = null) {
        coroutineScope.launch {
            try {
                val deviceEntity = deviceDao.getDeviceById(deviceId)
                if (deviceEntity != null) {
                    val device = deviceEntity.toDevice()
                    val updatedDevice = device.copy(
                        isScheduled = true,
                        scheduleTime = scheduleTime,
                        scheduleTurnOn = turnOn,
                        status = if (turnOn) DeviceStatus.SCHEDULED else DeviceStatus.OFF,
                        lastUpdate = Date()
                    )
                    deviceDao.updateDevice(DeviceEntity.fromDevice(updatedDevice))
                    
                    // Khởi động service nếu có context
                    context?.let { ctx ->
                        try {
                            Handler(Looper.getMainLooper()).post {
                                try {
                                    com.example.ngdngnhthngminh.service.ScheduleService.startService(ctx)
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                    // Không crash app nếu không thể khởi động service
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun addAlert(alert: Alert) {
        coroutineScope.launch {
            try {
                alertDao.insertAlert(AlertEntity.fromAlert(alert))
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun resolveAlert(alertId: String) {
        coroutineScope.launch {
            try {
                val alertEntity = alertDao.getAlertById(alertId)
                if (alertEntity != null) {
                    val updatedAlert = alertEntity.copy(isResolved = true)
                    alertDao.updateAlert(updatedAlert)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun getDeviceById(deviceId: String): Device? {
        return try {
            deviceDao.getDeviceById(deviceId)?.toDevice()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    // Lấy thiết bị theo location (phòng)
    fun getDevicesByLocation(location: String): LiveData<List<Device>> {
        return deviceDao.getDevicesByLocation(location).map { entities ->
            entities.map { it.toDevice() }
        }
    }
    
    // Lấy thiết bị theo type (LIGHT, AIR_CONDITIONER, etc.)
    fun getDevicesByType(type: DeviceType): LiveData<List<Device>> {
        return deviceDao.getDevicesByType(type.name).map { entities ->
            entities.map { it.toDevice() }
        }
    }

    fun addDevice(device: Device) {
        coroutineScope.launch {
            try {
                deviceDao.insertDevice(DeviceEntity.fromDevice(device))
                // Invalidate cache trong ArduinoManager
                arduinoManager.invalidateDeviceCache(device.id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateDevice(device: Device) {
        coroutineScope.launch {
            try {
                deviceDao.updateDevice(DeviceEntity.fromDevice(device))
                // Invalidate cache trong ArduinoManager khi device được cập nhật
                arduinoManager.invalidateDeviceCache(device.id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun deleteDevice(deviceId: String) {
        coroutineScope.launch {
            try {
                val deviceEntity = deviceDao.getDeviceById(deviceId)
                deviceEntity?.let {
                    deviceDao.deleteDevice(it)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Mô phỏng phát hiện sự cố
    fun simulateIncident(alertType: AlertType, deviceId: String? = null) {
        coroutineScope.launch {
            try {
                val device = deviceId?.let { getDeviceById(it) }
                val severity = when (alertType) {
                    AlertType.FIRE, AlertType.EXPLOSION -> AlertSeverity.CRITICAL
                    AlertType.ELECTRICAL_SHORT -> AlertSeverity.HIGH
                    AlertType.OVERLOAD -> AlertSeverity.MEDIUM
                    else -> AlertSeverity.MEDIUM
                }
                
                val message = when (alertType) {
                    AlertType.FIRE -> "Cảnh báo: Phát hiện khói/lửa!"
                    AlertType.EXPLOSION -> "Cảnh báo: Phát hiện vụ nổ!"
                    AlertType.ELECTRICAL_SHORT -> "Cảnh báo: Chập điện phát hiện!"
                    AlertType.OVERLOAD -> "Cảnh báo: Hệ thống quá tải!"
                    AlertType.DEVICE_FAILURE -> "Cảnh báo: Thiết bị hỏng!"
                    AlertType.SENSOR_ANOMALY -> "Cảnh báo: Cảm biến bất thường!"
                }
                
                val alert = Alert(
                    id = UUID.randomUUID().toString(),
                    type = alertType,
                    message = message,
                    deviceId = deviceId,
                    deviceName = device?.name,
                    severity = severity
                )
                addAlert(alert)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
