package com.example.ngdngnhthngminh.ui.auth

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.ngdngnhthngminh.MainActivity
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.databinding.ActivityLoginBinding
import com.example.ngdngnhthngminh.data.AuthRepository
import com.example.ngdngnhthngminh.utils.LocaleHelper
import android.util.Patterns

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding
    private lateinit var authRepository: AuthRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authRepository = AuthRepository.getInstance(this)

        // Kiểm tra nếu đã đăng nhập
        if (authRepository.isLoggedIn()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        setupClickListeners()
        setupPasswordToggle()
    }

    private fun setupPasswordToggle() {
        var isPasswordVisible = false
        binding.imagePasswordToggle.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            val inputType = if (isPasswordVisible) {
                android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            binding.editTextPassword.inputType = inputType
            binding.editTextPassword.setSelection(binding.editTextPassword.text?.length ?: 0)
            
            // Update icon
            binding.imagePasswordToggle.setImageResource(
                if (isPasswordVisible) android.R.drawable.ic_menu_view else android.R.drawable.ic_menu_view
            )
        }
    }

    private fun setupClickListeners() {
        binding.buttonLogin.setOnClickListener {
            performLogin()
        }

        binding.textViewRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        binding.textViewForgotPassword.setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }
    }

    private fun performLogin() {
        val email = binding.editTextEmail.text.toString().trim()
        val password = binding.editTextPassword.text.toString()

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

        if (password.isEmpty()) {
            binding.editTextPassword.error = "Vui lòng nhập mật khẩu"
            binding.editTextPassword.requestFocus()
            return
        }

        binding.buttonLogin.isEnabled = false
        binding.progressBar.visibility = android.view.View.VISIBLE

        authRepository.login(email, password) { result ->
            binding.buttonLogin.isEnabled = true
            binding.progressBar.visibility = android.view.View.GONE

            result.onSuccess { user ->
                Toast.makeText(this, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }.onFailure { exception ->
                Toast.makeText(this, exception.message, Toast.LENGTH_LONG).show()
            }
        }
    }
}

