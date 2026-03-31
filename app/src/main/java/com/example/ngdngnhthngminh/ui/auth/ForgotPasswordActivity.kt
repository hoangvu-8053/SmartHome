package com.example.ngdngnhthngminh.ui.auth

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.ngdngnhthngminh.databinding.ActivityForgotPasswordBinding
import com.example.ngdngnhthngminh.data.AuthRepository
import com.example.ngdngnhthngminh.utils.LocaleHelper
import android.util.Patterns

class ForgotPasswordActivity : AppCompatActivity() {
    private lateinit var binding: ActivityForgotPasswordBinding
    private lateinit var authRepository: AuthRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityForgotPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authRepository = AuthRepository.getInstance(this)

        setupClickListeners()
    }

    private fun setupClickListeners() {
        binding.buttonSendResetLink.setOnClickListener {
            performForgotPassword()
        }

        binding.textViewBackToLogin.setOnClickListener {
            finish()
        }
    }

    private fun performForgotPassword() {
        val email = binding.editTextEmail.text.toString().trim()

        // Validation
        if (email.isEmpty()) {
            binding.editTextEmail.error = "Vui lòng nhập email"
            binding.editTextEmail.requestFocus()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.editTextEmail.error = "Email không hợp lệ"
            binding.editTextEmail.requestFocus()
            return
        }

        binding.buttonSendResetLink.isEnabled = false
        binding.progressBar.visibility = android.view.View.VISIBLE

        authRepository.forgotPassword(email) { result ->
            binding.buttonSendResetLink.isEnabled = true
            binding.progressBar.visibility = android.view.View.GONE

            result.onSuccess { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                // Có thể tự động quay lại màn hình đăng nhập sau vài giây
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    finish()
                }, 2000)
            }.onFailure { exception ->
                Toast.makeText(this, exception.message, Toast.LENGTH_LONG).show()
            }
        }
    }
}

