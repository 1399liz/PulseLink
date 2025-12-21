package com.alvin.pulselink.presentation.caregiver.settings

import com.alvin.pulselink.data.local.FontSize

/**
 * Caregiver settings screen UI state
 */
data class CareSettingsUiState(
    val fontSize: FontSize = FontSize.STANDARD,
    val newPassword: String = "",
    val confirmPassword: String = "",
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val isLoading: Boolean = false,
    val successMessage: String? = null,
    val errorMessage: String? = null
)
