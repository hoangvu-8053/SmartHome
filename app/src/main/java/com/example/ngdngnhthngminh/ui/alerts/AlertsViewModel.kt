package com.example.ngdngnhthngminh.ui.alerts

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import com.example.ngdngnhthngminh.data.Alert
import com.example.ngdngnhthngminh.data.AlertType
import com.example.ngdngnhthngminh.data.DeviceRepository

class AlertsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeviceRepository.getInstance(application)
    
    val alerts: LiveData<List<Alert>> = repository.alerts

    fun resolveAlert(alertId: String) {
        repository.resolveAlert(alertId)
    }

    fun getUnresolvedAlerts(): LiveData<List<Alert>> {
        return repository.alerts
    }

    // Hàm mô phỏng sự cố (để test)
    fun simulateIncident(alertType: AlertType, deviceId: String? = null) {
        repository.simulateIncident(alertType, deviceId)
    }
}
