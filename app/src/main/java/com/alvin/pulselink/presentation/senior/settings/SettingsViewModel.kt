package com.alvin.pulselink.presentation.senior.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.alvin.pulselink.data.local.FontSize
import com.alvin.pulselink.data.local.FontSizePreferencesManager
import com.alvin.pulselink.domain.usecase.ChangePasswordUseCase
import com.alvin.pulselink.domain.repository.CaregiverRelationRepository
import com.alvin.pulselink.domain.repository.SeniorProfileRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(

    private val fontSizePreferencesManager: FontSizePreferencesManager,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val firebaseAuth: FirebaseAuth,
    private val seniorProfileRepository: SeniorProfileRepository,
    private val caregiverRelationRepository: CaregiverRelationRepository,
    private val functions: FirebaseFunctions
) : ViewModel() {

    companion object {
        private const val TAG = "SettingsViewModel"
    }

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    
    init {
        loadFontSize()
        checkAuthStatus()
    }
    
    private fun checkAuthStatus() {
        val currentUser = firebaseAuth.currentUser
        Log.d(TAG, "checkAuthStatus: currentUser = ${currentUser?.uid ?: "null"}")
        if (currentUser != null) {
            Log.d(TAG, "checkAuthStatus: User is logged in, email = ${currentUser.email}")
        } else {
            Log.e(TAG, "checkAuthStatus: User is NOT logged in!")
        }
    }
    
    private fun loadFontSize() {
        viewModelScope.launch {
            fontSizePreferencesManager.fontSizeFlow.collect { fontSize ->
                _uiState.update { it.copy(fontSize = fontSize) }
            }
        }
    }

    private var currentSeniorProfileId: String? = null

    init {
        loadPrivacySettings()
    }

    private fun loadPrivacySettings() {
        val authUid = firebaseAuth.currentUser?.uid
        if (authUid.isNullOrBlank()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val profile = seniorProfileRepository.getProfileByUserId(authUid).getOrNull()
                ?: seniorProfileRepository.getProfileById(authUid).getOrNull()

            if (profile == null) {
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }

            currentSeniorProfileId = profile.id
            _uiState.update {
                it.copy(
                    shareHealthDataWithCaregiver = profile.shareHealthDataWithCaregiver,
                    shareReminderDataWithCaregiver = profile.shareReminderDataWithCaregiver,
                    allowAiReadPersonalData = profile.allowAiReadPersonalData,
                    isLoading = false
                )
            }
        }
    }

    fun setFontSize(fontSize: FontSize) {
        _uiState.update { it.copy(fontSize = fontSize) }
        viewModelScope.launch {
            fontSizePreferencesManager.saveFontSize(fontSize)
        }
    }

    /**
     * Master toggle:
     * - Off => disables BOTH health + reminder sharing
     * - On  => enables BOTH health + reminder sharing
     */
    fun toggleShareDataWithCaregiver(enabled: Boolean) {
        val newHealth = enabled
        val newReminders = enabled

        _uiState.update {
            it.copy(
                shareHealthDataWithCaregiver = newHealth,
                shareReminderDataWithCaregiver = newReminders
            )
        }

        persistPrivacySettings(
            shareHealth = newHealth,
            shareReminders = newReminders,
            allowAiReadPersonalData = _uiState.value.allowAiReadPersonalData
        )

        propagateSharingToCaregivers(shareHealth = newHealth, shareReminders = newReminders)
    }

    fun toggleShareHealthDataWithCaregiver(enabled: Boolean) {
        val newHealth = enabled
        val current = _uiState.value

        _uiState.update { it.copy(shareHealthDataWithCaregiver = newHealth) }
        persistPrivacySettings(
            shareHealth = newHealth,
            shareReminders = current.shareReminderDataWithCaregiver,
            allowAiReadPersonalData = current.allowAiReadPersonalData
        )
        propagateSharingToCaregivers(shareHealth = newHealth, shareReminders = current.shareReminderDataWithCaregiver)
    }

    fun toggleShareReminderDataWithCaregiver(enabled: Boolean) {
        val newReminders = enabled
        val current = _uiState.value

        _uiState.update { it.copy(shareReminderDataWithCaregiver = newReminders) }
        persistPrivacySettings(
            shareHealth = current.shareHealthDataWithCaregiver,
            shareReminders = newReminders,
            allowAiReadPersonalData = current.allowAiReadPersonalData
        )
        propagateSharingToCaregivers(shareHealth = current.shareHealthDataWithCaregiver, shareReminders = newReminders)
    }

    /**
     * Whether AI chat is allowed to read personal-related information.
     * This includes health context, medication/reminder records, etc.
     */
    fun toggleAllowAiReadPersonalData(enabled: Boolean) {
        val current = _uiState.value
        _uiState.update { it.copy(allowAiReadPersonalData = enabled) }
        persistPrivacySettings(
            shareHealth = current.shareHealthDataWithCaregiver,
            shareReminders = current.shareReminderDataWithCaregiver,
            allowAiReadPersonalData = enabled
        )
    }

    private fun persistPrivacySettings(
        shareHealth: Boolean,
        shareReminders: Boolean,
        allowAiReadPersonalData: Boolean
    ) {
        val seniorId = currentSeniorProfileId ?: return

        viewModelScope.launch {
            seniorProfileRepository.getProfileById(seniorId)
                .onSuccess { profile ->
                    seniorProfileRepository.updateProfile(
                        profile.copy(
                            shareHealthDataWithCaregiver = shareHealth,
                            shareReminderDataWithCaregiver = shareReminders,
                            allowAiReadPersonalData = allowAiReadPersonalData
                        )
                    )
                }
        }
    }

    private fun propagateSharingToCaregivers(
        shareHealth: Boolean,
        shareReminders: Boolean
    ) {
        val seniorId = currentSeniorProfileId ?: return

        viewModelScope.launch {
            caregiverRelationRepository.getActiveRelationsBySenior(seniorId)
                .onSuccess { relations ->
                    relations.forEach { relation ->
                        caregiverRelationRepository.updatePermissions(
                            relationId = relation.id,
                            canViewHealthData = shareHealth,
                            canEditHealthData = if (shareHealth) relation.canEditHealthData else false,
                            canViewReminders = shareReminders,
                            // Reminder data is what caregivers use to manage reminders; if disabled, disable edit.
                            // When re-enabled via global privacy toggle, restore edit access.
                            canEditReminders = shareReminders,
                            canApproveRequests = relation.canApproveRequests
                        )
                    }
                }
        }
    }

    fun clearChatHistory() {
        // TODO: Implement chat history clearing
        // Call repository to delete chat messages
    }

    // Change Password Methods
    fun onNewPasswordChanged(password: String) {
        _uiState.update { it.copy(
            newPassword = password,
            newPasswordError = null
        ) }
    }

    fun onConfirmPasswordChanged(password: String) {
        _uiState.update { it.copy(
            confirmPassword = password,
            confirmPasswordError = null
        ) }
    }

    fun changePassword() {
        // Validate inputs
        val newPassword = _uiState.value.newPassword
        val confirmPassword = _uiState.value.confirmPassword
        
        var hasError = false
        
        // Validate new password
        if (newPassword.isEmpty()) {
            _uiState.update { it.copy(newPasswordError = "Password cannot be empty") }
            hasError = true
        } else if (newPassword.length < 8) {
            _uiState.update { it.copy(newPasswordError = "Password must be at least 8 characters") }
            hasError = true
        } else if (!isPasswordStrong(newPassword)) {
            _uiState.update { it.copy(
                newPasswordError = "Password must include uppercase, lowercase, number, and special character"
            ) }
            hasError = true
        }
        
        // Validate confirm password
        if (confirmPassword.isEmpty()) {
            _uiState.update { it.copy(confirmPasswordError = "Please confirm your password") }
            hasError = true
        } else if (newPassword != confirmPassword) {
            _uiState.update { it.copy(confirmPasswordError = "Passwords do not match") }
            hasError = true
        }
        
        if (hasError) return
        
        // Proceed with password change (using saved credentials)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            
            changePasswordUseCase(null, newPassword)
                .onSuccess {
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            newPassword = "",
                            confirmPassword = "",
                            successMessage = "Password changed successfully!"
                        ) 
                    }
                    // Clear success message after 3 seconds
                    kotlinx.coroutines.delay(3000)
                    _uiState.update { it.copy(successMessage = null) }
                }
                .onFailure { error ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Failed to change password"
                        ) 
                    }
                }
        }
    }

    private fun isPasswordStrong(password: String): Boolean {
        val hasUppercase = password.any { it.isUpperCase() }
        val hasLowercase = password.any { it.isLowerCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSpecialChar = password.any { !it.isLetterOrDigit() }
        return hasUppercase && hasLowercase && hasDigit && hasSpecialChar
    }

    /**
     * 老人端自主删除账号
     * 
     * 调用云函数 deleteSeniorAccountSelf，执行以下操作：
     * 1. 删除所有 caregiver_relations
     * 2. 删除 users 文档
     * 3. 删除 senior_profiles 文档
     * 4. 删除 Firebase Auth 账户
     * 
     * 成功后会更新 accountDeletionSuccess 状态，UI 层应监听该状态并导航到登录页
     */
    fun deleteSeniorAccount() {
        viewModelScope.launch {
            Log.d(TAG, "=== deleteSeniorAccount called ===")
            
            // 验证用户是否已登录
            val currentUser = firebaseAuth.currentUser
            Log.d(TAG, "deleteSeniorAccount: Checking auth state...")
            Log.d(TAG, "deleteSeniorAccount: currentUser = ${if (currentUser != null) "NOT NULL" else "NULL"}")
            
            if (currentUser == null) {
                Log.e(TAG, "deleteSeniorAccount: User not logged in - currentUser is null")
                Log.e(TAG, "deleteSeniorAccount: FirebaseAuth instance = $firebaseAuth")
                _uiState.update { 
                    it.copy(
                        isDeletingAccount = false,
                        accountDeletionError = "Please log in first"
                    ) 
                }
                return@launch
            }

            Log.d(TAG, "deleteSeniorAccount: Current user UID = ${currentUser.uid}")
            Log.d(TAG, "deleteSeniorAccount: Current user email = ${currentUser.email}")

            _uiState.update { 
                it.copy(
                    isDeletingAccount = true,
                    accountDeletionError = null,
                    accountDeletionSuccess = false
                ) 
            }

            try {
                // 强制刷新 ID Token 以确保最新
                val idTokenResult = currentUser.getIdToken(true).await()  // true = force refresh
                val idToken = idTokenResult.token
                Log.d(TAG, "deleteSeniorAccount: Got ID token (length=${idToken?.length ?: 0})")
                
                if (idToken == null) {
                    Log.e(TAG, "deleteSeniorAccount: ID token is null!")
                    _uiState.update { 
                        it.copy(
                            isDeletingAccount = false,
                            accountDeletionError = "Failed to get authentication token. Please try logging out and back in."
                        ) 
                    }
                    return@launch
                }
                
                // 调用云函数
                Log.d(TAG, "deleteSeniorAccount: Calling cloud function with refreshed auth...")
                
                // 传递空的 HashMap（和子女端调用方式保持一致）
                val requestData = hashMapOf<String, Any>()
                
                val result = functions
                    .getHttpsCallable("deleteSeniorAccountSelf")
                    .call(requestData)
                    .await()

                Log.d(TAG, "deleteSeniorAccount: Cloud function returned successfully")

                val responseData = result.data as? Map<*, *>
                val success = responseData?.get("success") as? Boolean ?: false

                if (success) {
                    _uiState.update { 
                        it.copy(
                            isDeletingAccount = false,
                            accountDeletionSuccess = true,
                            accountDeletionError = null
                        ) 
                    }
                } else {
                    val message = responseData?.get("message") as? String ?: "Unknown error"
                    _uiState.update { 
                        it.copy(
                            isDeletingAccount = false,
                            accountDeletionError = message
                        ) 
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "deleteSeniorAccount failed", e)
                val errorMessage = when {
                    e.message?.contains("still linked", ignoreCase = true) == true -> 
                        "Cannot delete account: caregivers still linked. Please ask them to remove you first."
                    e.message?.contains("unauthenticated", ignoreCase = true) == true -> 
                        "Please log in first"
                    e.message?.contains("permission-denied", ignoreCase = true) == true -> 
                        "Only senior accounts can use this feature"
                    e.message?.contains("NOT_FOUND", ignoreCase = true) == true ||
                    e.message?.contains("not-found", ignoreCase = true) == true -> 
                        "Account information not found. Please contact support."
                    e.message?.contains("INTERNAL", ignoreCase = true) == true -> 
                        "Server error. Please try again later or contact support."
                    e.message?.contains("network", ignoreCase = true) == true -> 
                        "Network error. Please check your connection and try again."
                    else -> 
                        "Failed to delete account: ${e.message ?: "Unknown error"}"
                }

                _uiState.update { 
                    it.copy(
                        isDeletingAccount = false,
                        accountDeletionError = errorMessage
                    ) 
                }
            }
        }
    }

    /**
     * 清除账号删除成功状态
     * UI 导航完成后应调用此方法重置状态
     */
    fun clearAccountDeletionSuccess() {
        _uiState.update { it.copy(accountDeletionSuccess = false) }
    }
    
    /**
     * 测试方法：刷新认证状态
     */
    fun refreshAuthState() {
        checkAuthStatus()
        val currentUser = firebaseAuth.currentUser
        _uiState.update { 
            it.copy(
                accountDeletionError = if (currentUser == null) {
                    "Auth state: NOT logged in"
                } else {
                    "Auth state: Logged in as ${currentUser.email} (${currentUser.uid})"
                }
            )
        }
    }
}
