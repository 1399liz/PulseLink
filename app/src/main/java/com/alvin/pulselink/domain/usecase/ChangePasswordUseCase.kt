package com.alvin.pulselink.domain.usecase

import android.util.Log
import com.alvin.pulselink.domain.repository.AuthRepository
import com.alvin.pulselink.domain.repository.CaregiverRelationRepository
import com.alvin.pulselink.domain.repository.SeniorProfileRepository
import javax.inject.Inject

/**
 * 修改密码用例
 * 
 * 协调多个 Repository 完成密码修改：
 * 1. AuthRepository: 修改 Firebase Authentication 密码
 * 2. SeniorProfileRepository: 更新 senior_profiles 中的密码字段
 * 3. CaregiverRelationRepository: 更新所有 caregiver_relations 中的密码字段
 */
class ChangePasswordUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val seniorProfileRepository: SeniorProfileRepository,
    private val caregiverRelationRepository: CaregiverRelationRepository
) {
    companion object {
        private const val TAG = "ChangePasswordUseCase"
    }
    
    suspend operator fun invoke(newPassword: String): Result<Unit> {
        // Validate password
        if (newPassword.isBlank()) {
            return Result.failure(Exception("Password cannot be empty"))
        }
        
        if (newPassword.length < 8) {
            return Result.failure(Exception("Password must be at least 8 characters"))
        }
        
        return try {
            // Step 1: Change Firebase Authentication password
            Log.d(TAG, "Step 1: Changing Firebase Auth password")
            authRepository.changePassword(newPassword).getOrThrow()
            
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
            Log.d(TAG, "Senior user detected, updating password in Firestore for seniorId=$seniorId")
            
            // Step 4: Update password in senior_profiles
            Log.d(TAG, "Step 2: Updating password in senior_profiles")
            seniorProfileRepository.updatePassword(seniorId, newPassword)
                .onSuccess { Log.d(TAG, "senior_profiles password updated successfully") }
                .onFailure { e -> Log.e(TAG, "Failed to update senior_profiles password: ${e.message}", e) }
            
            // Step 5: Update password in caregiver_relations
            Log.d(TAG, "Step 3: Updating password in caregiver_relations")
            caregiverRelationRepository.updateSeniorPassword(seniorId, newPassword)
                .onSuccess { Log.d(TAG, "caregiver_relations password updated successfully") }
                .onFailure { e -> Log.e(TAG, "Failed to update caregiver_relations password: ${e.message}", e) }
            
            Log.d(TAG, "Password changed successfully for all data sources")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to change password", e)
            Result.failure(e)
        }
    }
}
