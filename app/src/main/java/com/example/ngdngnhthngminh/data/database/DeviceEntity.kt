package com.example.ngdngnhthngminh.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceStatus
import com.example.ngdngnhthngminh.data.DeviceType
import java.util.Date

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val type: String,  // Lưu dưới dạng String để dễ dàng
    val status: String,
    val location: String,
    val powerConsumption: Float,
    val arduinoPin: Int?,  // Pin Arduino (4-13)
    val isScheduled: Boolean,
    val scheduleTime: Long?,  // Lưu timestamp
    val scheduleTurnOn: Boolean,
    val lastUpdate: Long  // Lưu timestamp
) {
    // Chuyển đổi từ Device sang DeviceEntity
    companion object {
        fun fromDevice(device: Device): DeviceEntity {
            return DeviceEntity(
                id = device.id,
                name = device.name,
                type = device.type.name,
                status = device.status.name,
                location = device.location,
                powerConsumption = device.powerConsumption,
                arduinoPin = device.arduinoPin,
                isScheduled = device.isScheduled,
                scheduleTime = device.scheduleTime?.time,
                scheduleTurnOn = device.scheduleTurnOn,
                lastUpdate = device.lastUpdate.time
            )
        }
    }
    
    // Chuyển đổi từ DeviceEntity sang Device
    fun toDevice(): Device {
        return Device(
            id = id,
            name = name,
            type = DeviceType.valueOf(type),
            status = DeviceStatus.valueOf(status),
            location = location,
            powerConsumption = powerConsumption,
            arduinoPin = arduinoPin,
            isScheduled = isScheduled,
            scheduleTime = scheduleTime?.let { Date(it) },
            scheduleTurnOn = scheduleTurnOn,
            lastUpdate = Date(lastUpdate)
        )
    }
}




