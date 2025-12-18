package com.alvin.pulselink.presentation.common.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.alvin.pulselink.presentation.common.theme.LocalFontSize

/**
 * Scalable Text component that automatically applies font size scaling
 * Use this instead of regular Text for all user-visible text
 */
@Composable
fun ScalableText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current
) {
    val fontSizeScale = LocalFontSize.current.scaleFactor
    
    val scaledFontSize = if (fontSize != TextUnit.Unspecified) {
        fontSize * fontSizeScale
    } else if (style.fontSize != TextUnit.Unspecified) {
        style.fontSize * fontSizeScale
    } else {
        TextUnit.Unspecified
    }
    
    val scaledLineHeight = if (lineHeight != TextUnit.Unspecified) {
        lineHeight * fontSizeScale
    } else if (style.lineHeight != TextUnit.Unspecified) {
        style.lineHeight * fontSizeScale
    } else {
        TextUnit.Unspecified
    }
    
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = scaledFontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = scaledLineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style
    )
}
