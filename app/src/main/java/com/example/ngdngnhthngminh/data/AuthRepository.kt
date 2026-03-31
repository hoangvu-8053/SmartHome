package com.example.ngdngnhthngminh.data

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.LiveData
import java.util.UUID

class AuthRepository(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
    private val usersPrefs: SharedPreferences = context.getSharedPreferences("users_prefs", Context.MODE_PRIVATE)
    
    private val _currentUser = MutableLiveData<User?>()
    val currentUser: LiveData<User?> = _currentUser
    
    private val emailService = EmailService(context)

    companion object {
        @Volatile
        private var INSTANCE: AuthRepository? = null

        fun getInstance(context: Context): AuthRepository {
            return INSTANCE ?: synchronized(this) {
                val instance = AuthRepository(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }

    init {
        // Khôi phục user đã đăng nhập
        val userId = prefs.getString("current_user_id", null)
        if (userId != null) {
            val user = getUserById(userId)
            _currentUser.value = user
        }
    }

    fun register(email: String, password: String, name: String, callback: (Result<String>) -> Unit) {
        // Kiểm tra email đã tồn tại chưa
        if (isEmailExists(email)) {
            callback(Result.failure(Exception("Email đã được sử dụng")))
            return
        }

        // Tạo user mới
        val userId = UUID.randomUUID().toString()
        val user = User(
            id = userId,
            email = email,
            password = password, // Trong thực tế nên hash
            name = name,
            isEmailVerified = false
        )

        // Lưu user
        saveUser(user)

        // Gửi email xác nhận
        emailService.sendWelcomeEmail(
            email = email,
            name = name,
            onSuccess = {
                callback(Result.success("Đăng ký thành công! Vui lòng kiểm tra email để xác nhận tài khoản."))
            },
            onError = { error ->
                // Vẫn đăng ký thành công dù email gửi lỗi
                callback(Result.success("Đăng ký thành công! (Lưu ý: Không thể gửi email xác nhận)"))
            }
        )
    }

    fun login(email: String, password: String, callback: (Result<User>) -> Unit) {
        val user = getUserByEmail(email)
        if (user == null) {
            callback(Result.failure(Exception("Email không tồn tại")))
            return
        }

        if (user.password != password) {
            callback(Result.failure(Exception("Mật khẩu không đúng")))
            return
        }

        // Lưu session
        saveCurrentUser(user)
        _currentUser.value = user
        callback(Result.success(user))
    }

    fun logout() {
        prefs.edit().remove("current_user_id").apply()
        _currentUser.value = null
    }

    fun forgotPassword(email: String, callback: (Result<String>) -> Unit) {
        val user = getUserByEmail(email)
        if (user == null) {
            callback(Result.failure(Exception("Email không tồn tại")))
            return
        }

        // Tạo mật khẩu mới tạm thời
        val tempPassword = generateTempPassword()
        
        // Cập nhật mật khẩu
        val updatedUser = user.copy(password = tempPassword)
        saveUser(updatedUser)

        // Gửi email với mật khẩu mới
        emailService.sendPasswordResetEmail(
            email = email,
            name = user.name,
            tempPassword = tempPassword,
            onSuccess = {
                callback(Result.success("Mật khẩu mới đã được gửi đến email của bạn. Vui lòng kiểm tra hộp thư."))
            },
            onError = { error ->
                callback(Result.failure(Exception("Không thể gửi email. Vui lòng thử lại sau.")))
            }
        )
    }

    fun changePassword(email: String, oldPassword: String, newPassword: String, callback: (Result<String>) -> Unit) {
        val user = getUserByEmail(email)
        if (user == null) {
            callback(Result.failure(Exception("Email không tồn tại")))
            return
        }

        if (user.password != oldPassword) {
            callback(Result.failure(Exception("Mật khẩu cũ không đúng")))
            return
        }

        // Cập nhật mật khẩu
        val updatedUser = user.copy(password = newPassword)
        saveUser(updatedUser)

        // Nếu là user hiện tại, cập nhật session
        if (_currentUser.value?.id == user.id) {
            saveCurrentUser(updatedUser)
            _currentUser.value = updatedUser
        }

        // Gửi email thông báo
        emailService.sendPasswordChangedEmail(
            email = email,
            name = user.name,
            onSuccess = {
                callback(Result.success("Đổi mật khẩu thành công! Email thông báo đã được gửi."))
            },
            onError = { error ->
                callback(Result.success("Đổi mật khẩu thành công! (Không thể gửi email thông báo)"))
            }
        )
    }

    fun isLoggedIn(): Boolean {
        return _currentUser.value != null
    }

    private fun saveUser(user: User) {
        val userJson = """
            {
                "id": "${user.id}",
                "email": "${user.email}",
                "password": "${user.password}",
                "name": "${user.name}",
                "createdAt": ${user.createdAt},
                "isEmailVerified": ${user.isEmailVerified}
            }
        """.trimIndent()
        usersPrefs.edit().putString("user_${user.email}", userJson).apply()
    }

    private fun getUserByEmail(email: String): User? {
        val userJson = usersPrefs.getString("user_$email", null) ?: return null
        return parseUserFromJson(userJson)
    }

    private fun getUserById(userId: String): User? {
        val allEntries = usersPrefs.all
        for ((_, value) in allEntries) {
            if (value is String && value.contains("\"id\":\"$userId\"")) {
                return parseUserFromJson(value)
            }
        }
        return null
    }

    private fun isEmailExists(email: String): Boolean {
        return usersPrefs.contains("user_$email")
    }

    private fun saveCurrentUser(user: User) {
        prefs.edit().putString("current_user_id", user.id).apply()
    }

    private fun parseUserFromJson(json: String): User? {
        try {
            val id = extractJsonValue(json, "id") ?: return null
            val email = extractJsonValue(json, "email") ?: return null
            val password = extractJsonValue(json, "password") ?: return null
            val name = extractJsonValue(json, "name") ?: return null
            val createdAt = extractJsonValue(json, "createdAt")?.toLongOrNull() ?: System.currentTimeMillis()
            val isEmailVerified = extractJsonValue(json, "isEmailVerified")?.toBoolean() ?: false

            return User(id, email, password, name, createdAt, isEmailVerified)
        } catch (e: Exception) {
            return null
        }
    }

    private fun extractJsonValue(json: String, key: String): String? {
        val pattern = "\"$key\"\\s*:\\s*\"([^\"]+)\"".toRegex()
        return pattern.find(json)?.groupValues?.get(1)
    }

    private fun generateTempPassword(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        return (1..12)
            .map { chars.random() }
            .joinToString("")
    }
}

