package com.alvin.pulselink.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.fontSizeDataStore: DataStore<Preferences> by preferencesDataStore(name = "font_size_preferences")

/**
 * Font size enum
 */
enum class FontSize(val displayName: String, val scaleFactor: Float) {
    STANDARD("Standard", 1.0f),
    LARGE("Large", 1.2f),
    EXTRA_LARGE("Extra Large", 1.4f);
    
    companion object {
        fun fromString(value: String): FontSize {
            return values().find { it.name == value } ?: STANDARD
        }
    }
}

/**
 * Font size preferences manager
 * Used to save and retrieve user's font size preferences
 */
@Singleton
class FontSizePreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.fontSizeDataStore
    
    companion object {
        private val FONT_SIZE_KEY = stringPreferencesKey("font_size")
    }
    
    /**
     * Get font size settings as Flow
     */
    val fontSizeFlow: Flow<FontSize> = dataStore.data.map { preferences ->
        val fontSizeString = preferences[FONT_SIZE_KEY] ?: FontSize.STANDARD.name
        FontSize.fromString(fontSizeString)
    }
    
    /**
     * Save font size setting
     */
    suspend fun saveFontSize(fontSize: FontSize) {
        dataStore.edit { preferences ->
            preferences[FONT_SIZE_KEY] = fontSize.name
        }
    }
    
    /**
     * Get current font size setting (suspend function)
     */
    suspend fun getFontSize(): FontSize {
        return fontSizeFlow.first()
    }
}
