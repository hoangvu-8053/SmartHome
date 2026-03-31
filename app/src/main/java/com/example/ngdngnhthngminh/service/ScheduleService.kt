package com.example.ngdngnhthngminh.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.ngdngnhthngminh.MainActivity
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.data.DeviceRepository

class ScheduleService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var checkScheduleRunnable: Runnable? = null
    private lateinit var repository: DeviceRepository
    
    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "schedule_service_channel"
        private const val CHECK_INTERVAL = 1000L // 1 giây (check mỗi 1 giây để đảm bảo chính xác và chỉ trigger 1 lần)
        
        fun startService(context: Context) {
            try {
                val intent = Intent(context, ScheduleService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                // Fallback: thử startService thông thường nếu startForegroundService thất bại
                try {
                    val intent = Intent(context, ScheduleService::class.java)
                    context.startService(intent)
                } catch (e2: Exception) {
                    e2.printStackTrace()
                }
            }
        }
        
        fun stopService(context: Context) {
            val intent = Intent(context, ScheduleService::class.java)
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        try {
            // Khởi tạo repository với application context
            repository = DeviceRepository.getInstance(applicationContext)
            createNotificationChannel()
            startForeground(NOTIFICATION_ID, createNotification())
            startScheduleChecker()
        } catch (e: Exception) {
            e.printStackTrace()
            // Nếu có lỗi, dừng service
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY // Service sẽ tự động restart nếu bị kill
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        stopScheduleChecker()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Dịch vụ hẹn giờ thiết bị",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Dịch vụ chạy nền để thực thi hẹn giờ thiết bị"
                setShowBadge(false)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Ứng dụng Nhà Thông Minh")
            .setContentText("Đang chạy nền để thực thi hẹn giờ thiết bị")
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startScheduleChecker() {
        try {
            // KHÔNG gọi repository.startScheduleChecker() - chỉ chạy checker trong Service
            // để tránh duplicate execution
            
            checkScheduleRunnable = object : Runnable {
                override fun run() {
                    try {
                        checkScheduledDevices()
                        handler.postDelayed(this, CHECK_INTERVAL)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
            handler.post(checkScheduleRunnable!!)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopScheduleChecker() {
        // KHÔNG cần dừng repository checker vì không dùng nó
        
        checkScheduleRunnable?.let {
            handler.removeCallbacks(it)
            checkScheduleRunnable = null
        }
    }

    private var lastNotificationUpdate = 0L
    private var lastScheduledCount = 0
    
    private fun checkScheduledDevices() {
        try {
            if (!::repository.isInitialized) {
                return
            }
            
            // Gọi hàm check từ repository để thực thi hẹn giờ
            repository.checkScheduledDevicesNow()
            
            val devices = repository.devices.value ?: return
            val hasScheduledDevices = devices.any { it.isScheduled && it.scheduleTime != null }
            
            // Nếu không còn thiết bị nào hẹn giờ, dừng service
            if (!hasScheduledDevices) {
                stopSelf()
                return
            }
            
            // Chỉ update notification mỗi 30 giây hoặc khi số lượng thay đổi
            val scheduledCount = devices.count { it.isScheduled && it.scheduleTime != null }
            val now = System.currentTimeMillis()
            if (scheduledCount != lastScheduledCount || (now - lastNotificationUpdate) > 30000) {
                updateNotification(scheduledCount)
                lastScheduledCount = scheduledCount
                lastNotificationUpdate = now
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateNotification(scheduledCount: Int) {
        try {
            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Ứng dụng Nhà Thông Minh")
                .setContentText("Đang theo dõi $scheduledCount thiết bị đã hẹn giờ")
                .setSmallIcon(android.R.drawable.ic_menu_recent_history)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
            
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

