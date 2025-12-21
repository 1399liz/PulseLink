package com.alvin.pulselink.domain.usecase

import android.util.Log
import com.alvin.pulselink.domain.repository.AuthRepository
import com.alvin.pulselink.domain.repository.CaregiverRelationRepository
import javax.inject.Inject

/**
 * 修改密码用例
 * 
 * 协调多个 Repository 完成密码修改：
 * 1. AuthRepository: 修改 Firebase Authentication 密码（核心）
 * 2. CaregiverRelationRepository: 更新 caregiver_relations 中的 virtualAccountPassword（用于 QR 码显示）
 * 
 * 注意：密码不存储在 senior_profiles 中，只存储在 Firebase Auth
 */
class ChangePasswordUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val caregiverRelationRepository: CaregiverRelationRepository
) {
    companion object {
        private const val TAG = "ChangePasswordUseCase"
    }
    
    suspend operator fun invoke(currentPassword: String?, newPassword: String): Result<Unit> {
        // Validate passwords
        if (newPassword.isBlank()) {
            return Result.failure(Exception("New password cannot be empty"))
        }
        
        if (newPassword.length < 8) {
            return Result.failure(Exception("Password must be at least 8 characters"))
        }
        
        if (currentPassword != null && currentPassword == newPassword) {
            return Result.failure(Exception("New password must be different from current password"))
        }
        
        return try {
            // Step 1: Change Firebase Authentication password with reauthentication
            Log.d(TAG, "Step 1: Changing Firebase Auth password")
            authRepository.changePassword(currentPassword, newPassword).getOrThrow()
            
            // Step 2: Get current user's info
            val currentUser = authRepository.getCurrentUser()
            if (currentUser == null) {
                Log.w(TAG, "No current user, password change completed for Auth only")
                return Result.success(Unit)
            }
            
            Log.d(TAG, "Current user: id=${currentUser.id}, role=${currentUser.role}")
            
            // Step 3: Check if this is a senior user
            // For senior users, currentUser.id is already the seniorId (SNR-XXX format)
            val isSeniorUser = currentUser.role == com.alvin.pulselink.domain.model.UserRole.SENIOR || 
                              currentUser.id.startsWith("SNR-")
            
            if (!isSeniorUser) {
                Log.d(TAG, "Not a senior user (role=${currentUser.role}), skipping Firestore password sync")
                return Result.success(Unit)
            }
            
            val seniorId = currentUser.id
            Log.d(TAG, "Senior user detected, updating password in caregiver_relations for seniorId=$seniorId")
            
            // Step 4: Update password in caregiver_relations (for QR code display)
            caregiverRelationRepository.updateSeniorPassword(seniorId, newPassword)
                .onSuccess { Log.d(TAG, "caregiver_relations password updated successfully") }
                .onFailure { e -> Log.e(TAG, "Failed to update caregiver_relations password: ${e.message}", e) }
            
            Log.d(TAG, "Password changed successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to change password", e)
            Result.failure(e)
        }
    }
}
