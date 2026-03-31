package com.example.ngdngnhthngminh.data.database

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY lastUpdate DESC")
    fun getAllDevices(): LiveData<List<DeviceEntity>>
    
    @Query("SELECT * FROM devices ORDER BY lastUpdate DESC")
    suspend fun getAllDevicesSync(): List<DeviceEntity>
    
    @Query("SELECT * FROM devices WHERE id = :deviceId")
    suspend fun getDeviceById(deviceId: String): DeviceEntity?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevice(device: DeviceEntity)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDevices(devices: List<DeviceEntity>)
    
    @Update
    suspend fun updateDevice(device: DeviceEntity)
    
    @Delete
    suspend fun deleteDevice(device: DeviceEntity)
    
    @Query("DELETE FROM devices")
    suspend fun deleteAllDevices()
    
    @Query("SELECT COUNT(*) FROM devices WHERE status = 'ON'")
    suspend fun getActiveDeviceCount(): Int
    
    @Query("SELECT SUM(powerConsumption) FROM devices WHERE status = 'ON'")
    suspend fun getTotalPowerConsumption(): Float?
    
    @Query("SELECT * FROM devices WHERE location = :location ORDER BY lastUpdate DESC")
    fun getDevicesByLocation(location: String): LiveData<List<DeviceEntity>>
    
    @Query("SELECT * FROM devices WHERE type = :type ORDER BY lastUpdate DESC")
    fun getDevicesByType(type: String): LiveData<List<DeviceEntity>>
}




