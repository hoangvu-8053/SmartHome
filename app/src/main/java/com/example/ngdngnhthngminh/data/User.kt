package com.example.ngdngnhthngminh.data

data class User(
    val id: String,
    val email: String,
    val password: String, // Trong thực tế nên hash password
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isEmailVerified: Boolean = false
)

