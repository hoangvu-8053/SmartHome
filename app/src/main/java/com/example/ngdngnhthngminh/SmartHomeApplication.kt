package com.example.ngdngnhthngminh

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.example.ngdngnhthngminh.service.ArduinoManager
import com.example.ngdngnhthngminh.utils.LocaleHelper

class SmartHomeApplication : Application() {
    
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.onAttach(base))
    }
    
    override fun onCreate() {
        super.onCreate()
        
        // Áp dụng Dark Mode setting khi app khởi động
        val sharedPreferences = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val isDarkMode = sharedPreferences.getBoolean("dark_mode", false)
        
        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
        
        // Khởi tạo và kết nối với Arduino (trong try-catch để tránh crash)
        try {
            ArduinoManager.getInstance(this).initialize()
        } catch (e: Exception) {
            android.util.Log.e("SmartHomeApplication", "Lỗi khi khởi tạo ArduinoManager: ${e.message}", e)
        }
    }
    
    override fun onTerminate() {
        super.onTerminate()
        // Ngắt kết nối Arduino khi app đóng
        ArduinoManager.getInstance(this).cleanup()
    }
}





