package com.alvin.pulselink.presentation.senior.settings

import com.alvin.pulselink.data.local.FontSize

data class SettingsUiState(
    val fontSize: FontSize = FontSize.STANDARD,
    val shareDataWithFamily: Boolean = true,
    val healthData: Boolean = true,
    val activityData: Boolean = true,
    val isLoading: Boolean = false,
    // Change Password fields
    val newPassword: String = "",
    val confirmPassword: String = "",
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val shareHealthDataWithCaregiver: Boolean = true,
    val shareReminderDataWithCaregiver: Boolean = true,
    val allowAiReadPersonalData: Boolean = true,
    )

val SettingsUiState.shareDataWithCaregiver: Boolean
    get() = shareHealthDataWithCaregiver || shareReminderDataWithCaregiver
