package com.alvin.pulselink.presentation.senior.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    
    init {
        loadFontSize()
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
            _uiState.update { 
                it.copy(
                    isDeletingAccount = true,
                    accountDeletionError = null,
                    accountDeletionSuccess = false
                ) 
            }

            try {
                // 调用云函数（无需传递参数，后端会使用 context.auth.uid）
                val result = functions
                    .getHttpsCallable("deleteSeniorAccountSelf")
                    .call()
                    .await()

                val data = result.data as? Map<*, *>
                val success = data?.get("success") as? Boolean ?: false

                if (success) {
                    _uiState.update { 
                        it.copy(
                            isDeletingAccount = false,
                            accountDeletionSuccess = true,
                            accountDeletionError = null
                        ) 
                    }
                } else {
                    val message = data?.get("message") as? String ?: "Unknown error"
                    _uiState.update { 
                        it.copy(
                            isDeletingAccount = false,
                            accountDeletionError = message
                        ) 
                    }
                }
            } catch (e: Exception) {
                val errorMessage = when {
                    e.message?.contains("still linked") == true -> 
                        "Cannot delete account: caregivers still linked. Please ask them to remove you first."
                    e.message?.contains("unauthenticated") == true -> 
                        "Please log in first"
                    e.message?.contains("permission-denied") == true -> 
                        "Only senior accounts can use this feature"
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
}
