package com.example.ngdngnhthngminh.ui.auth

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.ngdngnhthngminh.databinding.ActivityChangePasswordBinding
import com.example.ngdngnhthngminh.data.AuthRepository
import com.example.ngdngnhthngminh.utils.LocaleHelper

class ChangePasswordActivity : AppCompatActivity() {
    private lateinit var binding: ActivityChangePasswordBinding
    private lateinit var authRepository: AuthRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChangePasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authRepository = AuthRepository.getInstance(this)

        // Kiểm tra đăng nhập
        val currentUser = authRepository.currentUser.value
        if (currentUser == null) {
            Toast.makeText(this, "Vui lòng đăng nhập", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupClickListeners()
    }

    private fun setupClickListeners() {
        binding.buttonChangePassword.setOnClickListener {
            performChangePassword()
        }
    }

    private fun performChangePassword() {
        val currentUser = authRepository.currentUser.value ?: return
        val oldPassword = binding.editTextOldPassword.text.toString()
        val newPassword = binding.editTextNewPassword.text.toString()
        val confirmPassword = binding.editTextConfirmPassword.text.toString()

        // Validation
        if (oldPassword.isEmpty()) {
            binding.editTextOldPassword.error = "Vui lòng nhập mật khẩu cũ"
            binding.editTextOldPassword.requestFocus()
            return
        }

        if (newPassword.isEmpty()) {
            binding.editTextNewPassword.error = "Vui lòng nhập mật khẩu mới"
            binding.editTextNewPassword.requestFocus()
            return
        }

        if (newPassword.length < 6) {
            binding.editTextNewPassword.error = "Mật khẩu phải có ít nhất 6 ký tự"
            binding.editTextNewPassword.requestFocus()
            return
        }

        if (newPassword != confirmPassword) {
            binding.editTextConfirmPassword.error = "Mật khẩu không khớp"
            binding.editTextConfirmPassword.requestFocus()
            return
        }

        if (oldPassword == newPassword) {
            binding.editTextNewPassword.error = "Mật khẩu mới phải khác mật khẩu cũ"
            binding.editTextNewPassword.requestFocus()
            return
        }

        binding.buttonChangePassword.isEnabled = false
        binding.progressBar.visibility = android.view.View.VISIBLE

        authRepository.changePassword(
            currentUser.email,
            oldPassword,
            newPassword
        ) { result ->
            binding.buttonChangePassword.isEnabled = true
            binding.progressBar.visibility = android.view.View.GONE

            result.onSuccess { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                finish()
            }.onFailure { exception ->
                Toast.makeText(this, exception.message, Toast.LENGTH_LONG).show()
            }
        }
    }
}

