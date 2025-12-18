package com.alvin.pulselink.presentation.senior.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alvin.pulselink.data.local.FontSize
import com.alvin.pulselink.data.local.FontSizePreferencesManager
import com.alvin.pulselink.domain.usecase.ChangePasswordUseCase
import com.alvin.pulselink.domain.usecase.DeleteAccountUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val fontSizePreferencesManager: FontSizePreferencesManager,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase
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

    fun setFontSize(fontSize: FontSize) {
        _uiState.update { it.copy(fontSize = fontSize) }
        viewModelScope.launch {
            fontSizePreferencesManager.saveFontSize(fontSize)
        }
    }

    fun toggleShareDataWithFamily(enabled: Boolean) {
        _uiState.update { it.copy(shareDataWithFamily = enabled) }
        // TODO: Save to preferences
    }

    fun toggleHealthData(enabled: Boolean) {
        _uiState.update { it.copy(healthData = enabled) }
        // TODO: Save to preferences
    }

    fun toggleActivityData(enabled: Boolean) {
        _uiState.update { it.copy(activityData = enabled) }
        // TODO: Save to preferences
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

    fun deleteAccount(onSuccess: () -> Unit) {
        android.util.Log.d("SettingsViewModel", "deleteAccount called - starting deletion process")
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            android.util.Log.d("SettingsViewModel", "UI state updated to loading")
            
            deleteAccountUseCase()
                .onSuccess {
                    android.util.Log.d("SettingsViewModel", "Account deletion successful")
                    _uiState.update { it.copy(
                        isLoading = false,
                        successMessage = "Account deleted successfully"
                    ) }
                    onSuccess()
                }
                .onFailure { error ->
                    android.util.Log.e("SettingsViewModel", "Account deletion failed: ${error.message}", error)
                    _uiState.update { it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Failed to delete account"
                    ) }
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
}
