package com.alvin.pulselink.presentation.senior.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alvin.pulselink.data.local.FontSize
import com.alvin.pulselink.data.local.FontSizePreferencesManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val fontSizePreferencesManager: FontSizePreferencesManager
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
}
