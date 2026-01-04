package com.alvin.pulselink.presentation.common.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.min

/**
 * 响应式标题组件
 * 根据屏幕大小和系统字体设置自动调整字体大小，防止文字挤压
 * 
 * @param text 标题文本
 * @param modifier 修饰符
 * @param baseFontSize 基础字体大小（标准屏幕下的字体大小）
 * @param color 文字颜色
 * @param fontWeight 字体粗细
 * @param maxLines 最大行数
 * @param textAlign 文本对齐方式
 */
@Composable
fun ResponsiveTitle(
    text: String,
    modifier: Modifier = Modifier,
    baseFontSize: Float = 32f,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = 2,
    textAlign: TextAlign? = null
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val screenWidth = configuration.screenWidthDp
    
    // 根据屏幕宽度和系统字体缩放计算实际字体大小
    val fontSize = calculateResponsiveFontSize(
        screenWidth = screenWidth,
        fontScale = fontScale,
        baseFontSize = baseFontSize
    )
    
    Text(
        text = text,
        fontSize = fontSize,
        fontWeight = fontWeight,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        lineHeight = fontSize * 1.25f,
        textAlign = textAlign,
        modifier = modifier
    )
}

/**
 * 响应式副标题组件
 * 
 * @param text 副标题文本
 * @param modifier 修饰符
 * @param baseFontSize 基础字体大小
 * @param color 文字颜色
 * @param fontWeight 字体粗细
 * @param maxLines 最大行数
 */
@Composable
fun ResponsiveSubtitle(
    text: String,
    modifier: Modifier = Modifier,
    baseFontSize: Float = 16f,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val screenWidth = configuration.screenWidthDp
    
    val fontSize = calculateResponsiveFontSize(
        screenWidth = screenWidth,
        fontScale = fontScale,
        baseFontSize = baseFontSize
    )
    
    Text(
        text = text,
        fontSize = fontSize,
        fontWeight = fontWeight,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * 计算响应式字体大小
 * 
 * @param screenWidth 屏幕宽度（dp）
 * @param fontScale 系统字体缩放比例
 * @param baseFontSize 基础字体大小
 * @return 计算后的字体大小
 */
private fun calculateResponsiveFontSize(
    screenWidth: Int,
    fontScale: Float,
    baseFontSize: Float
): TextUnit {
    // 根据屏幕宽度和字体缩放计算
    val adjustedSize = when {
        // 小屏设备
        screenWidth < 360 -> {
            // 限制字体大小，避免过大
            min(baseFontSize * 0.75f, baseFontSize / fontScale)
        }
        // 中小屏设备
        screenWidth < 400 -> {
            min(baseFontSize * 0.875f, baseFontSize / fontScale)
        }
        // 标准屏及以上
        else -> {
            // 字体缩放超过1.0时，适当限制最大值
            min(baseFontSize, baseFontSize / fontScale.coerceAtLeast(1f))
        }
    }
    
    return adjustedSize.sp
}
