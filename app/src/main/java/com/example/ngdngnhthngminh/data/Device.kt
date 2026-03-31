package com.example.ngdngnhthngminh.data

import java.util.Date

enum class DeviceType {
    LIGHT,           // Đèn
    AIR_CONDITIONER, // Máy lạnh
    FAN,             // Quạt
    TV,              // Tivi
    REFRIGERATOR,    // Tủ lạnh
    WASHING_MACHINE, // Máy giặt
    MICROWAVE,       // Lò vi sóng
    WATER_HEATER,    // Máy nước nóng
    CAMERA,          // Camera
    SENSOR           // Cảm biến
}

enum class DeviceStatus {
    ON,              // Bật
    OFF,             // Tắt
    ERROR,           // Lỗi
    SCHEDULED        // Đã hẹn giờ
}

data class Device(
    val id: String,
    val name: String,
    val type: DeviceType,
    val status: DeviceStatus,
    val location: String,           // Vị trí: Phòng khách, Phòng ngủ, Nhà bếp, etc.
    val powerConsumption: Float = 0f, // Công suất tiêu thụ (W)
    val arduinoPin: Int? = null,    // Pin Arduino (4-13)
    val isScheduled: Boolean = false,
    val scheduleTime: Date? = null,
    val scheduleTurnOn: Boolean = true, // true = bật khi đến giờ, false = tắt khi đến giờ
    val lastUpdate: Date = Date()
)

data class Alert(
    val id: String,
    val type: AlertType,
    val message: String,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val timestamp: Date = Date(),
    val severity: AlertSeverity,
    val isResolved: Boolean = false
)

enum class AlertType {
    ELECTRICAL_SHORT,    // Chập điện
    FIRE,                // Cháy
    EXPLOSION,           // Nổ
    OVERLOAD,            // Quá tải
    DEVICE_FAILURE,      // Thiết bị hỏng
    SENSOR_ANOMALY       // Cảm biến bất thường
}

enum class AlertSeverity {
    LOW,      // Thấp
    MEDIUM,   // Trung bình
    HIGH,     // Cao
    CRITICAL  // Nghiêm trọng
}

