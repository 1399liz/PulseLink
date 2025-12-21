package com.alvin.pulselink.presentation.common.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.alvin.pulselink.data.local.FontSize
import com.alvin.pulselink.data.local.FontSizePreferencesManager

/**
 * CompositionLocal for providing font size throughout the app
 */
val LocalFontSize = compositionLocalOf { FontSize.STANDARD }

/**
 * Provider for font size that can be used to wrap the app content
 */
@Composable
fun FontSizeProvider(
    fontSizeManager: FontSizePreferencesManager,
    content: @Composable () -> Unit
) {
    val fontSize by fontSizeManager.fontSizeFlow.collectAsState(initial = FontSize.STANDARD)
    
    CompositionLocalProvider(LocalFontSize provides fontSize) {
        content()
    }
}

/**
 * Extension function to scale text size based on current font size setting
 */
@Composable
fun Int.scaledSp(): TextUnit {
    val fontSizeScale = LocalFontSize.current.scaleFactor
    return (this * fontSizeScale).sp
}

/**
 * Extension function for Float to scale text size
 */
@Composable
fun Float.scaledSp(): TextUnit {
    val fontSizeScale = LocalFontSize.current.scaleFactor
    return (this * fontSizeScale).sp
}

/**
 * Helper function to get scaled text unit
 */
@Composable
fun scaledTextSize(baseSize: Int): TextUnit {
    return baseSize.scaledSp()
}

/**
 * Helper function to get scaled text unit from float
 */
@Composable
fun scaledTextSize(baseSize: Float): TextUnit {
    return baseSize.scaledSp()
}
