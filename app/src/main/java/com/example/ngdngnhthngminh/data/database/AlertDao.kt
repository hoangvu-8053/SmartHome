package com.example.ngdngnhthngminh.data.database

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface AlertDao {
    @Query("SELECT * FROM alerts ORDER BY timestamp DESC")
    fun getAllAlerts(): LiveData<List<AlertEntity>>
    
    @Query("SELECT * FROM alerts ORDER BY timestamp DESC")
    suspend fun getAllAlertsSync(): List<AlertEntity>
    
    @Query("SELECT * FROM alerts WHERE id = :alertId")
    suspend fun getAlertById(alertId: String): AlertEntity?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEntity)
    
    @Update
    suspend fun updateAlert(alert: AlertEntity)
    
    @Delete
    suspend fun deleteAlert(alert: AlertEntity)
    
    @Query("DELETE FROM alerts")
    suspend fun deleteAllAlerts()
    
    @Query("SELECT COUNT(*) FROM alerts WHERE isResolved = 0")
    suspend fun getUnresolvedAlertCount(): Int
}




