package com.alvin.pulselink.presentation.common.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

/**
 * 屏幕适配工具类
 * 提供动态尺寸计算，确保UI在不同设备上正确显示
 */
object ScreenAdaptation {
    
    /**
     * 获取屏幕缩放因子
     * 基于标准屏幕尺寸 (400dp宽 x 800dp高) 计算
     */
    @Composable
    fun getScaleFactor(
        minScale: Float = 0.75f,
        maxScale: Float = 1.2f
    ): Float {
        val configuration = LocalConfiguration.current
        val screenHeight = configuration.screenHeightDp
        val screenWidth = configuration.screenWidthDp
        
        // 基于宽度和高度计算缩放因子，取较小值
        val widthScale = screenWidth / 400f
        val heightScale = screenHeight / 800f
        val scale = min(widthScale, heightScale)
        
        return scale.coerceIn(minScale, maxScale)
    }
    
    /**
     * 获取屏幕宽度dp
     */
    @Composable
    fun getScreenWidthDp(): Int {
        return LocalConfiguration.current.screenWidthDp
    }
    
    /**
     * 获取屏幕高度dp
     */
    @Composable
    fun getScreenHeightDp(): Int {
        return LocalConfiguration.current.screenHeightDp
    }
    
    /**
     * 判断是否为小屏设备
     */
    @Composable
    fun isSmallScreen(): Boolean {
        val configuration = LocalConfiguration.current
        return configuration.screenHeightDp < 600 || configuration.screenWidthDp < 360
    }
    
    /**
     * 判断是否为大屏设备
     */
    @Composable
    fun isLargeScreen(): Boolean {
        val configuration = LocalConfiguration.current
        return configuration.screenWidthDp >= 600
    }
    
    /**
     * 获取安全的内容padding
     * 适配不同屏幕尺寸
     */
    @Composable
    fun getContentPadding(
        scaleFactor: Float = getScaleFactor()
    ): Dp {
        return (24.dp.value * scaleFactor).coerceIn(16f, 32f).dp
    }
    
    /**
     * 获取安全的间距
     */
    @Composable
    fun getSpacing(
        scaleFactor: Float = getScaleFactor()
    ): Dp {
        return (16.dp.value * scaleFactor).coerceIn(12f, 24f).dp
    }
}

/**
 * Composable扩展函数：获取响应式字体大小
 */
@Composable
fun responsiveFontSize(
    baseSize: TextUnit,
    minSize: Float = baseSize.value * 0.8f,
    maxSize: Float = baseSize.value * 1.2f
): TextUnit {
    val scaleFactor = ScreenAdaptation.getScaleFactor()
    return (baseSize.value * scaleFactor).coerceIn(minSize, maxSize).sp
}

/**
 * Composable扩展函数：获取响应式尺寸
 */
@Composable
fun responsiveSize(
    baseSize: Dp,
    minSize: Float = baseSize.value * 0.7f,
    maxSize: Float = baseSize.value * 1.3f
): Dp {
    val scaleFactor = ScreenAdaptation.getScaleFactor()
    return (baseSize.value * scaleFactor).coerceIn(minSize, maxSize).dp
}
