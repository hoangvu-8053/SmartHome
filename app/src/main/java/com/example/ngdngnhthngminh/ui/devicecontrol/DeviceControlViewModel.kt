package com.example.ngdngnhthngminh.ui.devicecontrol

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceRepository
import kotlinx.coroutines.runBlocking
import java.util.Date

class DeviceControlViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeviceRepository.getInstance(application)
    
    val devices: LiveData<List<Device>> = repository.devices

    fun toggleDevice(deviceId: String) {
        repository.toggleDevice(deviceId)
    }

    fun scheduleDevice(deviceId: String, scheduleTime: Date, turnOn: Boolean, context: Context? = null) {
        repository.scheduleDevice(deviceId, scheduleTime, turnOn, context)
    }

    fun getDeviceById(deviceId: String): Device? {
        return runBlocking {
            repository.getDeviceById(deviceId)
        }
    }
}
