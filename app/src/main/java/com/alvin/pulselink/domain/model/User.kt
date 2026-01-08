package com.alvin.pulselink.domain.model

data class User(
    val id: String,
    val email: String = "",
    val name: String = "",
    val username: String,
    val role: UserRole,
    val customAvatarUrl: String? = null  // 自定义头像 URL (Firebase Storage)
)

enum class UserRole {
    SENIOR,
    CAREGIVER
}
