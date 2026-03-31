package com.example.ngdngnhthngminh.ui.devicemanagement

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceRepository

class DeviceManagementViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeviceRepository.getInstance(application)
    
    val devices: LiveData<List<Device>> = repository.devices

    fun addDevice(device: Device) {
        repository.addDevice(device)
    }

    fun updateDevice(device: Device) {
        repository.updateDevice(device)
    }

    fun deleteDevice(deviceId: String) {
        repository.deleteDevice(deviceId)
    }
}



