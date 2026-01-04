package com.alvin.pulselink.presentation.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alvin.pulselink.R
import com.alvin.pulselink.ui.theme.PulseLinkTheme
import kotlin.math.min

@Composable
fun WelcomeScreen(
    onNavigateToSeniorLogin: () -> Unit = {},
    onNavigateToCaregiverLogin: () -> Unit = {}
) {
    // 获取屏幕配置信息
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp
    val screenWidth = configuration.screenWidthDp
    
    // 根据屏幕大小动态调整尺寸
    val scaleFactor = min(screenHeight / 800f, screenWidth / 400f).coerceIn(0.7f, 1.2f)
    
    val logoSize = (100.dp.value * scaleFactor).coerceIn(80f, 120f).dp
    val iconSize = (50.dp.value * scaleFactor).coerceIn(40f, 60f).dp
    val titleFontSize = (36.sp.value * scaleFactor).coerceIn(28f, 48f).sp
    val subtitleFontSize = (16.sp.value * scaleFactor).coerceIn(14f, 20f).sp
    val promptFontSize = (16.sp.value * scaleFactor).coerceIn(14f, 18f).sp
    val hintFontSize = (14.sp.value * scaleFactor).coerceIn(12f, 16f).sp
    
    val horizontalPadding = (24.dp.value * scaleFactor).coerceIn(16f, 32f).dp
    val verticalSpacing = (24.dp.value * scaleFactor).coerceIn(16f, 32f).dp
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE3E8F0),
                        Color(0xFFD6DDEB)
                    )
                )
            )
            .systemBarsPadding() // 处理系统栏
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()) // 添加滚动支持
                .padding(horizontal = horizontalPadding)
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(verticalSpacing)
        ) {
            // Logo and Title Section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Heart Icon with Gradient
                Box(
                    modifier = Modifier
                        .size(logoSize)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF6B8AFF),
                                    Color(0xFF9D6BFF)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Health Assistant Logo",
                        tint = Color.White,
                        modifier = Modifier.size(iconSize)
                    )
                }
                
                // Welcome Text
                Text(
                    text = stringResource(R.string.welcome_title),
                    fontSize = titleFontSize,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2C3E50),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                
                // Subtitle
                Text(
                    text = stringResource(R.string.welcome_subtitle),
                    fontSize = subtitleFontSize,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF5F6F7E),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Role Selection Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.welcome_role_prompt),
                    fontSize = promptFontSize,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xFF5F6F7E),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                
                // Senior Button
                RoleCard(
                    title = stringResource(R.string.role_senior_title),
                    subtitle = stringResource(R.string.role_senior_subtitle),
                    icon = Icons.Default.Person,
                    backgroundColor = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF4A90E2),
                            Color(0xFF357ABD)
                        )
                    ),
                    onClick = onNavigateToSeniorLogin,
                    scaleFactor = scaleFactor
                )
                
                // Caregiver Button
                RoleCard(
                    title = stringResource(R.string.role_caregiver_title),
                    subtitle = stringResource(R.string.role_caregiver_subtitle),
                    icon = Icons.Default.Favorite,
                    backgroundColor = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFFB863E8),
                            Color(0xFF9B4FD8)
                        )
                    ),
                    onClick = onNavigateToCaregiverLogin,
                    scaleFactor = scaleFactor
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Bottom hint text
            Text(
                text = stringResource(R.string.welcome_choose_hint),
                fontSize = hintFontSize,
                color = Color(0xFF9CA3AF),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            
            // 底部额外空间，确保内容不被裁剪
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backgroundColor: Brush,
    onClick: () -> Unit,
    scaleFactor: Float = 1f
) {
    // 动态计算尺寸
    val cardHeight = (120.dp.value * scaleFactor).coerceIn(100f, 140f).dp
    val iconCircleSize = (60.dp.value * scaleFactor).coerceIn(48f, 72f).dp
    val iconInnerSize = (28.dp.value * scaleFactor).coerceIn(24f, 36f).dp
    val titleFontSize = (22.sp.value * scaleFactor).coerceIn(18f, 26f).sp
    val subtitleFontSize = (13.sp.value * scaleFactor).coerceIn(11f, 15f).sp
    val horizontalPadding = (20.dp.value * scaleFactor).coerceIn(16f, 24f).dp
    val verticalPadding = (16.dp.value * scaleFactor).coerceIn(12f, 20f).dp
    
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = cardHeight), // 使用最小高度而非固定高度
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .padding(horizontal = horizontalPadding, vertical = verticalPadding)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Icon Circle
                Box(
                    modifier = Modifier
                        .size(iconCircleSize)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(iconInnerSize)
                    )
                }
                
                // Text Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        fontSize = titleFontSize,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        fontSize = subtitleFontSize,
                        color = Color.White.copy(alpha = 0.95f),
                        lineHeight = (subtitleFontSize.value * 1.3f).sp,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun WelcomeScreenPreview() {
    PulseLinkTheme {
        WelcomeScreen()
    }
}
