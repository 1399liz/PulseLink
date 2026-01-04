package com.alvin.pulselink.presentation.senior.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.app.Activity
import com.alvin.pulselink.R
import com.alvin.pulselink.ui.theme.*
import com.alvin.pulselink.presentation.common.components.SeniorBottomNavigationBar
import com.alvin.pulselink.presentation.common.components.ErrorBanner
import com.alvin.pulselink.presentation.common.components.LoadingScreen
import com.alvin.pulselink.presentation.common.theme.scaledSp
import kotlin.math.min

@Composable
fun HomeScreen(
    viewModel: HomeViewModel = hiltViewModel(),
    onNavigateToHealthData: () -> Unit = {},
    onNavigateToHealthHistory: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToAssistant: () -> Unit = {},
    onNavigateToReminder: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedItem by remember { mutableStateOf(0) }
    val context = LocalContext.current
    
    // 处理返回手势：在一级页面时退出应用
    BackHandler {
        (context as? Activity)?.finish()
    }
    
    Scaffold(
        containerColor = BackgroundLight,
        bottomBar = {
            SeniorBottomNavigationBar(
                selectedItem = selectedItem,
                onItemSelected = { 
                    selectedItem = it
                    when (it) {
                        1 -> onNavigateToAssistant()
                        2 -> onNavigateToProfile()
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            LoadingScreen()
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp)
            ) {
                uiState.error?.let { ErrorBanner(message = it) }
                // Header Section
                HeaderSection(username = uiState.username)
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Feature Cards Grid
                FeatureCardsGrid(
                    uiState = uiState,
                    onHealthDataClick = onNavigateToHealthData,
                    onHealthHistoryClick = onNavigateToHealthHistory,
                    onReminderClick = onNavigateToReminder
                )
            }
        }
    }
}

@Composable
fun HeaderSection(username: String) {
    // 获取屏幕配置和字体缩放
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val screenWidth = configuration.screenWidthDp
    
    // 动态计算字体大小（更激进的大字体控制）
    val titleFontSize = when {
        fontScale > 1.5f -> min(20f, 24f / fontScale)  // 超大字体
        fontScale > 1.3f -> min(21f, 26f / fontScale)  // 特大字体
        screenWidth < 360 -> min(22f, 28f / fontScale)
        screenWidth < 400 -> min(26f, 30f / fontScale)
        else -> min(28f, 32f / fontScale.coerceAtLeast(1f))
    }.sp
    
    val subtitleFontSize = when {
        fontScale > 1.5f -> min(12f, 14f / fontScale)  // 超大字体
        fontScale > 1.3f -> min(13f, 14f / fontScale)  // 特大字体
        screenWidth < 360 -> min(13f, 15f / fontScale)
        else -> min(15f, 16f / fontScale.coerceAtLeast(1f))
    }.sp
    
    // 动态计算icon大小（大字体时减小）
    val iconSize = when {
        fontScale > 1.3f -> 46.dp  // 大字体减小
        screenWidth < 360 -> 48.dp
        else -> 52.dp
    }
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        ) {
            Text(
                text = "Hello, $username",
                fontSize = titleFontSize,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                lineHeight = titleFontSize * 1.2f,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.greeting_subtitle),
                fontSize = subtitleFontSize,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        
        // Notification Icon
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(CircleShape)
                .background(SmartHomeBlue),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Notifications,
                contentDescription = "Notifications",
                tint = Color.White,
                modifier = Modifier.size(iconSize * 0.5f)
            )
        }
    }
}

@Composable
fun FeatureCardsGrid(
    uiState: HomeUiState,
    onHealthDataClick: () -> Unit = {},
    onHealthHistoryClick: () -> Unit = {},
    onReminderClick: () -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp
    
    // 动态计算间距
    val cardSpacing = when {
        screenWidth < 360 -> 12.dp
        else -> 14.dp
    }
    
    Column(
        verticalArrangement = Arrangement.spacedBy(cardSpacing)
    ) {
        // First Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            FeatureCard(
                title = stringResource(R.string.health_data_title),
                subtitle = uiState.healthData?.let { "BP ${it.systolic}/${it.diastolic}" }
                    ?: stringResource(R.string.health_data_value),
                icon = Icons.Default.Favorite,
                backgroundColor = HealthGreen,
                modifier = Modifier.weight(1f),
                onClick = onHealthDataClick
            )
            FeatureCard(
                title = stringResource(R.string.reminders_title),
                subtitle = if (uiState.nextReminderTime == "No reminders") "All clear!" else uiState.nextReminderTime,
                icon = Icons.Default.Notifications,
                backgroundColor = ReminderOrange,
                modifier = Modifier.weight(1f),
                onClick = onReminderClick,
                isEmpty = uiState.nextReminderTime == "No reminders"
            )
        }
        
        // Second Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            FeatureCard(
                title = stringResource(R.string.health_history_title),
                subtitle = if (uiState.healthData == null) "No records yet" else stringResource(R.string.health_history_subtitle),
                icon = Icons.Outlined.Timeline,
                backgroundColor = SmartHomeBlue,
                modifier = Modifier.weight(1f),
                onClick = onHealthHistoryClick,
                isEmpty = uiState.healthData == null
            )
            FeatureCard(
                title = stringResource(R.string.smart_device_title),
                subtitle = stringResource(R.string.smart_device_subtitle),
                icon = Icons.Outlined.Smartphone,
                backgroundColor = Color(0xFFAB47BC),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    isEmpty: Boolean = false,
    onClick: () -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val screenWidth = configuration.screenWidthDp
    val screenHeight = configuration.screenHeightDp
    
    // 动态计算卡片高度（大字体时增加高度）
    val cardHeight = when {
        fontScale > 1.5f && screenHeight < 700 -> 230.dp  // 超大字体小屏
        fontScale > 1.5f && screenHeight < 800 -> 240.dp  // 超大字体中屏
        fontScale > 1.5f -> 250.dp  // 超大字体大屏
        fontScale > 1.3f && screenHeight < 700 -> 205.dp  // 大字体小屏
        fontScale > 1.3f && screenHeight < 800 -> 215.dp  // 大字体中屏
        fontScale > 1.3f -> 225.dp  // 大字体大屏
        screenHeight < 700 -> 160.dp  // 小屏手机
        screenHeight < 800 -> 170.dp  // 中等屏幕
        else -> 180.dp  // 大屏幕
    }
    
    // 动态计算padding（大字体时减小padding）
    val cardPadding = when {
        fontScale > 1.5f -> 10.dp  // 超大字体更小padding
        fontScale > 1.3f -> 11.dp  // 大字体减小padding
        screenWidth < 360 -> 16.dp
        else -> 18.dp
    }
    
    // 动态计算字体大小（更激进的缩放控制）
    val titleFontSize = when {
        fontScale > 1.5f -> min(11f, 14f / fontScale)  // 超大字体
        fontScale > 1.3f -> min(12f, 15f / fontScale)  // 特大字体
        screenWidth < 360 -> min(17f, 20f / fontScale)
        else -> min(19f, 22f / fontScale)
    }
    
    val subtitleFontSize = when {
        fontScale > 1.5f -> min(10f, 12f / fontScale)  // 超大字体
        fontScale > 1.3f -> min(10.5f, 12.5f / fontScale)  // 特大字体
        screenWidth < 360 -> min(13f, 15f / fontScale)
        else -> min(14f, 16f / fontScale)
    }
    
    val iconSize = when {
        fontScale > 1.5f -> 34.dp  // 超大字体更小icon
        fontScale > 1.3f -> 36.dp  // 大字体减小icon
        screenWidth < 360 -> 48.dp
        else -> 52.dp
    }
    
    val emptyBadgeFontSize = when {
        fontScale > 1.5f -> 7.scaledSp()
        fontScale > 1.3f -> 7.5f.scaledSp()
        else -> 9.scaledSp()
    }
    
    val emptyBadgePadding = when {
        fontScale > 1.3f -> PaddingValues(horizontal = 5.dp, vertical = 2.dp)
        else -> PaddingValues(horizontal = 6.dp, vertical = 3.dp)
    }
    
    Card(
        modifier = modifier.height(cardHeight),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(cardPadding),
            verticalArrangement = Arrangement.Top
        ) {
            // 顶部icon区域
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .background(
                            color = if (isEmpty) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(if (isEmpty) iconSize * 0.5f else iconSize * 0.6f)
                    )
                }
                
                // Show empty state indicator with pulsing animation
                if (isEmpty) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.padding(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(emptyBadgePadding),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (fontScale > 1.3f) 4.dp else 5.dp)
                                    .background(Color.White, CircleShape)
                            )
                            Text(
                                text = "Empty",
                                fontSize = emptyBadgeFontSize,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            
            // 添加灵活的间距，将文字内容推向底部但保留足够空间
            Spacer(modifier = Modifier.weight(1f))
            
            Column {
                Text(
                    text = title,
                    fontSize = titleFontSize.scaledSp(),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    lineHeight = (titleFontSize * if (fontScale > 1.3f) 1.1f else 1.15f).sp,
                    maxLines = if (fontScale > 1.5f) 3 else if (fontScale > 1.3f) 2 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(
                    if (fontScale > 1.5f) 0.dp 
                    else if (fontScale > 1.3f) 1.dp 
                    else if (fontScale > 1.3f) 2.dp 
                    else 4.dp
                ))
                
                if (isEmpty) {
                    // Empty state with icon
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(if (fontScale > 1.5f) 11.dp else if (fontScale > 1.3f) 12.dp else 14.dp)
                        )
                        Text(
                            text = subtitle,
                            fontSize = subtitleFontSize.scaledSp(),
                            color = Color.White.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Medium,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                } else {
                    Text(
                        text = subtitle,
                        fontSize = subtitleFontSize.scaledSp(),
                        color = Color.White.copy(alpha = 0.95f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// BottomNavigationBar moved to shared component: SeniorBottomNavigationBar

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
    PulseLinkTheme {
        HomeScreen()
    }
}
