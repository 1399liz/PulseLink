package com.alvin.pulselink.presentation.senior.settings

import com.alvin.pulselink.data.local.FontSize

data class SettingsUiState(
    val fontSize: FontSize = FontSize.STANDARD,
    val shareDataWithFamily: Boolean = true,
    val healthData: Boolean = true,
    val activityData: Boolean = true,
    val isLoading: Boolean = false
)
