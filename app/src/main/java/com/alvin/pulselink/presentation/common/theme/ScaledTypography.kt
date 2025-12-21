package com.alvin.pulselink.presentation.common.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Provides scaled typography styles based on user's font size preference
 * These can be used throughout the app for consistent text sizing
 */
object ScaledTypography {
    
    /**
     * Display text styles (largest)
     */
    @Composable
    fun displayLarge() = TextStyle(
        fontSize = 57.scaledSp(),
        lineHeight = 64.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    @Composable
    fun displayMedium() = TextStyle(
        fontSize = 45.scaledSp(),
        lineHeight = 52.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    @Composable
    fun displaySmall() = TextStyle(
        fontSize = 36.scaledSp(),
        lineHeight = 44.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    /**
     * Headline text styles
     */
    @Composable
    fun headlineLarge() = TextStyle(
        fontSize = 32.scaledSp(),
        lineHeight = 40.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    @Composable
    fun headlineMedium() = TextStyle(
        fontSize = 28.scaledSp(),
        lineHeight = 36.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    @Composable
    fun headlineSmall() = TextStyle(
        fontSize = 24.scaledSp(),
        lineHeight = 32.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    /**
     * Title text styles
     */
    @Composable
    fun titleLarge() = TextStyle(
        fontSize = 22.scaledSp(),
        lineHeight = 28.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    @Composable
    fun titleMedium() = TextStyle(
        fontSize = 16.scaledSp(),
        lineHeight = 24.scaledSp(),
        fontWeight = FontWeight.Medium
    )
    
    @Composable
    fun titleSmall() = TextStyle(
        fontSize = 14.scaledSp(),
        lineHeight = 20.scaledSp(),
        fontWeight = FontWeight.Medium
    )
    
    /**
     * Body text styles
     */
    @Composable
    fun bodyLarge() = TextStyle(
        fontSize = 16.scaledSp(),
        lineHeight = 24.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    @Composable
    fun bodyMedium() = TextStyle(
        fontSize = 14.scaledSp(),
        lineHeight = 20.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    @Composable
    fun bodySmall() = TextStyle(
        fontSize = 12.scaledSp(),
        lineHeight = 16.scaledSp(),
        fontWeight = FontWeight.Normal
    )
    
    /**
     * Label text styles (smallest)
     */
    @Composable
    fun labelLarge() = TextStyle(
        fontSize = 14.scaledSp(),
        lineHeight = 20.scaledSp(),
        fontWeight = FontWeight.Medium
    )
    
    @Composable
    fun labelMedium() = TextStyle(
        fontSize = 12.scaledSp(),
        lineHeight = 16.scaledSp(),
        fontWeight = FontWeight.Medium
    )
    
    @Composable
    fun labelSmall() = TextStyle(
        fontSize = 11.scaledSp(),
        lineHeight = 16.scaledSp(),
        fontWeight = FontWeight.Medium
    )
}
