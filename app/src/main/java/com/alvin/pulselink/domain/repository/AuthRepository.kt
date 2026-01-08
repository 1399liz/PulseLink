package com.alvin.pulselink.domain.repository

import com.alvin.pulselink.domain.model.User
import com.alvin.pulselink.domain.model.UserRole

interface AuthRepository {
    // 登录
    suspend fun login(email: String, password: String): Result<Unit>
    
    // 注册（自动发送验证邮件）- Caregiver 注册
    suspend fun register(email: String, password: String, username: String, role: UserRole): Result<Unit>
    
    // 老人自主注册（需要额外的年龄和性别信息）
    suspend fun registerSenior(
        email: String, 
        password: String, 
        name: String, 
        age: Int, 
        gender: String
    ): Result<Unit>
    
    // 忘记密码
    suspend fun resetPassword(email: String): Result<Unit>
    
    // 检查邮箱验证状态
    suspend fun isEmailVerified(): Boolean
    
    // 重新发送验证邮件
    suspend fun sendEmailVerification(): Result<Unit>
    
    // 获取当前用户 UID
    suspend fun getCurrentUid(): String?
    
    // 获取当前用户信息
    suspend fun getCurrentUser(): User?
    
    // 根据用户ID获取用户信息
    suspend fun getUserById(userId: String): Result<User>
    
    // 登出
    suspend fun logout()
    
    // 检查登录状态
    suspend fun isLoggedIn(): Boolean
    
    // 修改密码
    suspend fun changePassword(currentPassword: String?, newPassword: String): Result<Unit>
    
    // 更新用户名
    suspend fun updateUserName(newName: String): Result<Unit>
    
    // 更新自定义头像URL
    suspend fun updateAvatarUrl(avatarUrl: String): Result<Unit>
    
    // 保存当前登录凭证（用于重新认证）
    fun saveCurrentCredentials(email: String, password: String)
    
    // 删除账户
    suspend fun deleteAccount(): Result<Unit>
}
