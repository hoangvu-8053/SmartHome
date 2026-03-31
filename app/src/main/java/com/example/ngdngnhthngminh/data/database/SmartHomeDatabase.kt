package com.example.ngdngnhthngminh.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DeviceEntity::class, AlertEntity::class],
    version = 2,
    exportSchema = false
)
abstract class SmartHomeDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
    abstract fun alertDao(): AlertDao
    
    companion object {
        @Volatile
        private var INSTANCE: SmartHomeDatabase? = null
        
        fun getDatabase(context: Context): SmartHomeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SmartHomeDatabase::class.java,
                    "smart_home_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}




