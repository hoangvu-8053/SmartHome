package com.example.ngdngnhthngminh

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.navigation.NavigationView
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Observer
import com.example.ngdngnhthngminh.databinding.ActivityMainBinding
import com.example.ngdngnhthngminh.data.AuthRepository
import com.example.ngdngnhthngminh.ui.auth.ChangePasswordActivity
import com.example.ngdngnhthngminh.ui.auth.LoginActivity
import com.example.ngdngnhthngminh.utils.LocaleHelper

class MainActivity : AppCompatActivity() {

    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var binding: ActivityMainBinding
    private lateinit var authRepository: AuthRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase))
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        applyFontSize()
        super.onCreate(savedInstanceState)
        
        authRepository = AuthRepository.getInstance(this)
        
        // Kiểm tra đăng nhập
        if (!authRepository.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.appBarMain.toolbar)
        
        // Quan sát thay đổi user để tự động đăng xuất nếu cần
        authRepository.currentUser.observe(this, Observer { user ->
            if (user == null) {
                startActivity(Intent(this, LoginActivity::class.java))
                finish()
            }
        })

        // FAB có thể được sử dụng cho các hành động nhanh trong tương lai
        binding.appBarMain.fab?.setOnClickListener { view ->
            // Có thể thêm menu nhanh hoặc hành động ở đây
        }

        val navHostFragment =
            (supportFragmentManager.findFragmentById(R.id.nav_host_fragment_content_main) as NavHostFragment?)!!
        val navController = navHostFragment.navController

        binding.navView?.let {
            appBarConfiguration = AppBarConfiguration(
                setOf(
                    R.id.nav_dashboard, R.id.nav_device_control, R.id.nav_device_management, R.id.nav_camera, R.id.nav_alerts, R.id.nav_chat, R.id.nav_settings
                ),
                binding.drawerLayout
            )
            setupActionBarWithNavController(navController, appBarConfiguration)
            it.setupWithNavController(navController)
            
            // Xử lý click menu items
            it.setNavigationItemSelectedListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.nav_change_password -> {
                        startActivity(Intent(this, ChangePasswordActivity::class.java))
                        binding.drawerLayout?.closeDrawers()
                        true
                    }
                    R.id.nav_logout -> {
                        performLogout()
                        true
                    }
                    else -> {
                        // Xử lý navigation bình thường
                        menuItem.isChecked = true
                        binding.drawerLayout?.closeDrawers()
                        navController.navigate(menuItem.itemId)
                        true
                    }
                }
            }
        }

        binding.appBarMain.contentMain.bottomNavView?.let {
            appBarConfiguration = AppBarConfiguration(
                setOf(
                    R.id.nav_dashboard, R.id.nav_device_control, R.id.nav_device_management, R.id.nav_camera, R.id.nav_alerts, R.id.nav_chat
                )
            )
            setupActionBarWithNavController(navController, appBarConfiguration)
            it.setupWithNavController(navController)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        val result = super.onCreateOptionsMenu(menu)
        // Using findViewById because NavigationView exists in different layout files
        // between w600dp and w1240dp
        val navView: NavigationView? = findViewById(R.id.nav_view)
        if (navView == null) {
            // The navigation drawer already has the items including the items in the overflow menu
            // We only inflate the overflow menu if the navigation drawer isn't visible
            menuInflater.inflate(R.menu.overflow, menu)
        }
        return result
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_settings -> {
                val navController = findNavController(R.id.nav_host_fragment_content_main)
                navController.navigate(R.id.nav_settings)
            }
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean {
        val navController = findNavController(R.id.nav_host_fragment_content_main)
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }
    
    private fun performLogout() {
        authRepository.logout()
        Toast.makeText(this, "Đã đăng xuất", Toast.LENGTH_SHORT).show()
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
    
    private fun applyFontSize() {
        val sharedPreferences = getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val scale = sharedPreferences.getFloat("font_size_scale", 1.0f)
        val config = resources.configuration
        config.fontScale = scale
        resources.updateConfiguration(config, resources.displayMetrics)
    }
}