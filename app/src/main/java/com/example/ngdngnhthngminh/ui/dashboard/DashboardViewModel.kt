package com.example.ngdngnhthngminh.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.map
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceRepository
import com.example.ngdngnhthngminh.data.DeviceStatus

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeviceRepository.getInstance(application)
    
    val devices: LiveData<List<Device>> = repository.devices
    val alerts = repository.alerts
    
    val totalPowerConsumption: LiveData<Float> = devices.map { deviceList ->
        deviceList
            .filter { device -> device.status == DeviceStatus.ON }
            .sumOf { device -> device.powerConsumption.toDouble() }
            .toFloat()
    }
    
    val onDeviceCount: LiveData<Int> = devices.map { deviceList ->
        deviceList.count { device -> device.status == DeviceStatus.ON }
    }

    fun toggleDevice(deviceId: String) {
        repository.toggleDevice(deviceId)
    }
}
