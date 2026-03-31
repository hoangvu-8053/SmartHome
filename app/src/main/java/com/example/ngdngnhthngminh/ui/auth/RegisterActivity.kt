package com.example.ngdngnhthngminh.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.databinding.ActivityRegisterBinding
import com.example.ngdngnhthngminh.data.AuthRepository
import com.example.ngdngnhthngminh.utils.LocaleHelper
import android.util.Patterns

class RegisterActivity : AppCompatActivity() {
    private lateinit var binding: ActivityRegisterBinding
    private lateinit var authRepository: AuthRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authRepository = AuthRepository.getInstance(this)

        setupClickListeners()
        setupPasswordToggles()
        setupBackButton()
    }

    private fun setupBackButton() {
        binding.imageBack.setOnClickListener {
            finish()
        }
    }

    private fun setupPasswordToggles() {
        var isPasswordVisible = false
        var isConfirmPasswordVisible = false

        binding.imagePasswordToggle.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            val inputType = if (isPasswordVisible) {
                android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            binding.editTextPassword.inputType = inputType
            binding.editTextPassword.setSelection(binding.editTextPassword.text?.length ?: 0)
        }

        binding.imageConfirmPasswordToggle.setOnClickListener {
            isConfirmPasswordVisible = !isConfirmPasswordVisible
            val inputType = if (isConfirmPasswordVisible) {
                android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            binding.editTextConfirmPassword.inputType = inputType
            binding.editTextConfirmPassword.setSelection(binding.editTextConfirmPassword.text?.length ?: 0)
        }
    }

    private fun setupClickListeners() {
        binding.buttonRegister.setOnClickListener {
            performRegister()
        }

        binding.textViewLogin.setOnClickListener {
            finish()
        }
    }

    private fun performRegister() {
        val name = binding.editTextName.text.toString().trim()
        val email = binding.editTextEmail.text.toString().trim()
        val password = binding.editTextPassword.text.toString()
        val confirmPassword = binding.editTextConfirmPassword.text.toString()

        // Validation
        if (name.isEmpty()) {
            binding.editTextName.error = "Vui lòng nhập tên"
            binding.editTextName.requestFocus()
            return
        }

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

        if (password.isEmpty()) {
            binding.editTextPassword.error = "Vui lòng nhập mật khẩu"
            binding.editTextPassword.requestFocus()
            return
        }

        if (password.length < 6) {
            binding.editTextPassword.error = "Mật khẩu phải có ít nhất 6 ký tự"
            binding.editTextPassword.requestFocus()
            return
        }

        if (password != confirmPassword) {
            binding.editTextConfirmPassword.error = "Mật khẩu không khớp"
            binding.editTextConfirmPassword.requestFocus()
            return
        }

        binding.buttonRegister.isEnabled = false
        binding.progressBar.visibility = android.view.View.VISIBLE

        authRepository.register(email, password, name) { result ->
            binding.buttonRegister.isEnabled = true
            binding.progressBar.visibility = android.view.View.GONE

            result.onSuccess { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                finish() // Quay lại màn hình đăng nhập
            }.onFailure { exception ->
                Toast.makeText(this, exception.message, Toast.LENGTH_LONG).show()
            }
        }
    }
}

