package com.example.ngdngnhthngminh.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ngdngnhthngminh.data.Alert
import com.example.ngdngnhthngminh.data.AlertSeverity
import com.example.ngdngnhthngminh.data.AlertType
import java.util.Date

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey
    val id: String,
    val type: String,
    val message: String,
    val deviceId: String?,
    val deviceName: String?,
    val timestamp: Long,
    val severity: String,
    val isResolved: Boolean
) {
    companion object {
        fun fromAlert(alert: Alert): AlertEntity {
            return AlertEntity(
                id = alert.id,
                type = alert.type.name,
                message = alert.message,
                deviceId = alert.deviceId,
                deviceName = alert.deviceName,
                timestamp = alert.timestamp.time,
                severity = alert.severity.name,
                isResolved = alert.isResolved
            )
        }
    }
    
    fun toAlert(): Alert {
        return Alert(
            id = id,
            type = AlertType.valueOf(type),
            message = message,
            deviceId = deviceId,
            deviceName = deviceName,
            timestamp = Date(timestamp),
            severity = AlertSeverity.valueOf(severity),
            isResolved = isResolved
        )
    }
}




