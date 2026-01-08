package com.alvin.pulselink.presentation.senior.voice

import android.Manifest
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.alvin.pulselink.domain.model.ChatMessage
import com.alvin.pulselink.presentation.common.components.PulseLinkSnackbar
import com.alvin.pulselink.presentation.common.components.SeniorBottomNavigationBar
import com.alvin.pulselink.presentation.common.state.SnackbarType
import com.alvin.pulselink.presentation.common.theme.scaledSp
import com.alvin.pulselink.util.AvatarHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantScreen(
    viewModel: AssistantViewModel = hiltViewModel(),
    onClose: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateProfile: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    
    // 上滑取消状态 - 提升到根层级
    var swipeOffset by remember { mutableStateOf(0f) }
    var showCancelHint by remember { mutableStateOf(false) }
    
    // 显示错误提示 - 使用 PulseLinkSnackbar
    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = error,
                    duration = SnackbarDuration.Short
                )
            }
            // 自动清除错误状态
            viewModel.clearError()
        }
    }
    
    // 检查权限状态
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }
    
    // 权限请求
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission = isGranted
        if (!isGranted) {
            showPermissionDeniedDialog = true
        } else {
            // 权限授予后立即开始录音
            viewModel.onMicPressed()
        }
    }
    
    // 权限拒绝对话框
    if (showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDeniedDialog = false },
            title = { Text("Microphone Permission Required") },
            text = { Text("Voice input requires microphone permission. Please grant permission in app settings.") },
            confirmButton = {
                TextButton(onClick = { showPermissionDeniedDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Voice Assistant",
                        fontSize = 24.scaledSp(),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    // TTS toggle button
                    IconButton(onClick = { viewModel.toggleTTS() }) {
                        Icon(
                            imageVector = if (uiState.ttsEnabled) {
                                Icons.Default.VolumeUp
                            } else {
                                Icons.Default.VolumeOff
                            },
                            contentDescription = if (uiState.ttsEnabled) {
                                "Disable voice reading"
                            } else {
                                "Enable voice reading"
                            },
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF448AFF)
                )
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { snackbarData ->
                PulseLinkSnackbar(
                    snackbarData = snackbarData,
                    type = SnackbarType.ERROR
                )
            }
        },
        bottomBar = {
            BottomBar(
                inputText = uiState.inputText,
                onInputChange = viewModel::onInputChange,
                onSendClick = viewModel::sendTextMessage,
                onStopAiResponse = viewModel::stopAiResponse,
                onMicPressed = {
                    Log.d("VoiceDebug", "Mic pressed! hasPermission=$hasAudioPermission")
                    if (hasAudioPermission) {
                        Log.d("VoiceDebug", "Starting audio recording...")
                        viewModel.onMicPressed()
                    } else {
                        Log.d("VoiceDebug", "Requesting permission...")
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onMicReleased = {
                    Log.d("VoiceDebug", "Mic released!")
                    if (hasAudioPermission) {
                        Log.d("VoiceDebug", "Stopping audio recording...")
                        viewModel.onMicReleased()
                    }
                },
                onMicCancelled = {
                    Log.d("VoiceDebug", "Mic cancelled by swipe up!")
                    if (hasAudioPermission) {
                        viewModel.onMicCancelled()
                    }
                },
                onNavigateHome = onNavigateHome,
                onNavigateProfile = onNavigateProfile,
                sending = uiState.sending,
                isRecording = uiState.isRecording,
                swipeOffset = swipeOffset,
                onSwipeOffsetChange = { swipeOffset = it },
                showCancelHint = showCancelHint,
                onShowCancelHintChange = { showCancelHint = it },
                uiState = uiState
            )
        }
        ) { paddingValues ->
            // Main content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFF2F6FB), Color(0xFFE9EEF4))
                        )
                    )
                    .padding(paddingValues),
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                ChatList(
                    messages = uiState.messages,
                    isAiThinking = uiState.sending,
                    userAvatarEmoji = uiState.userAvatarEmoji,
                    userAvatarUrl = uiState.userAvatarUrl,
                    playingMessageId = uiState.playingMessageId,
                    onPlayAudio = { messageId, downloadUrl ->
                        if (messageId.isBlank()) {
                            viewModel.stopAudioPlayback()
                        } else {
                            viewModel.playAudioMessage(messageId, downloadUrl)
                        }
                    }
                )
            }
        }
        
        // Recording overlay with voice visualization - 在最顶层
        RecordingOverlay(
            isRecording = uiState.isRecording,
            amplitude = uiState.recordingAmplitude,
            isCancelling = showCancelHint
        )
    }
}

@Composable
private fun ChatList(
    messages: List<ChatMessage>, 
    isAiThinking: Boolean = false, 
    userAvatarEmoji: String = "🧓",
    userAvatarUrl: String? = null,
    playingMessageId: String? = null,
    onPlayAudio: (String, String) -> Unit
) {
    val listState = rememberLazyListState()
    
    // 调试日志：验证 ChatList 是否收到了更新
    LaunchedEffect(messages.size) {
        Log.d("ChatList", "========== ChatList Recomposed ==========")
        Log.d("ChatList", "Total messages: ${messages.size}")
        if (messages.isNotEmpty()) {
            Log.d("ChatList", "Last message: ${if (messages.last().fromAssistant) "AI" else "User"}: ${messages.last().text.take(50)}")
        }
    }
    
    // Auto-scroll to bottom when new messages arrive or AI starts thinking
    LaunchedEffect(messages.size, isAiThinking) {
        if (messages.isNotEmpty() || isAiThinking) {
            val targetIndex = if (isAiThinking) messages.size else messages.size - 1
            Log.d("ChatList", "Scrolling to index: $targetIndex (total: ${messages.size})")
            // 使用 scrollToItem 而不是 animateScrollToItem 确保立即滚动
            listState.scrollToItem(targetIndex)
            Log.d("ChatList", "Scroll completed, firstVisibleItemIndex: ${listState.firstVisibleItemIndex}")
        }
    }
    
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 200.dp),
    ) {
        items(messages, key = { it.id }) { msg ->
            ChatMessageItem(
                message = msg, 
                userAvatarEmoji = userAvatarEmoji,
                userAvatarUrl = userAvatarUrl,
                playingMessageId = playingMessageId,
                onPlayAudio = onPlayAudio
            )
        }
        
        // AI thinking indicator
        if (isAiThinking) {
            item(key = "ai_thinking") {
                AiThinkingIndicator()
            }
        }
    }
}

@Composable
private fun ChatMessageItem(
    message: ChatMessage, 
    userAvatarEmoji: String = "🧓",
    userAvatarUrl: String? = null,
    playingMessageId: String? = null,
    onPlayAudio: (String, String) -> Unit = { _, _ -> }
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = if (message.fromAssistant) Arrangement.Start else Arrangement.End
    ) {
        if (message.fromAssistant) {
            // AI Avatar
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = Color(0xFF448AFF)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = "AI",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        
        // 根据消息类型显示不同内容
        when (message.type) {
            com.alvin.pulselink.domain.model.MessageType.TEXT -> {
                // 检查是否为已阻断消息
                val isBlocked = message.status == com.alvin.pulselink.domain.model.MessageStatus.BLOCKED
                
                // 文本消息气泡
                Surface(
                    color = if (isBlocked) {
                        Color(0xFFFFF3E0) // 浅橙色背景表示已阻断
                    } else if (message.fromAssistant) {
                        Color.White
                    } else {
                        Color(0xFFE3F2FD)
                    },
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier.widthIn(max = 280.dp)
                ) {
                    Text(
                        text = message.text,
                        fontSize = 18.scaledSp(),
                        color = if (isBlocked) Color(0xFFE65100) else Color(0xFF0F172A), // 深橙色文字
                        modifier = Modifier.padding(12.dp),
                        fontStyle = if (isBlocked) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal
                    )
                }
            }
            com.alvin.pulselink.domain.model.MessageType.AUDIO -> {
                // 音频消息卡片
                com.alvin.pulselink.presentation.common.components.AudioMessageCard(
                    duration = message.duration,
                    isPlaying = playingMessageId == message.id,
                    isFromAssistant = message.fromAssistant,
                    backgroundColor = if (message.fromAssistant) Color.White else Color(0xFFE3F2FD),
                    buttonColor = if (message.fromAssistant) Color(0xFF448AFF) else Color(0xFF1976D2),
                    buttonSize = 48.dp,
                    onPlayClick = {
                        android.util.Log.d("VoiceAssistantScreen", "Audio card clicked - ID: ${message.id}, URL: ${message.audioDownloadUrl}")
                        if (playingMessageId == message.id) {
                            // 如果正在播放，则停止
                            android.util.Log.d("VoiceAssistantScreen", "Stopping playback")
                            onPlayAudio("", "")
                        } else {
                            // 否则开始播放
                            android.util.Log.d("VoiceAssistantScreen", "Starting playback")
                            onPlayAudio(message.id, message.audioDownloadUrl ?: "")
                        }
                    }
                )
            }
        }
        
        if (!message.fromAssistant) {
            Spacer(modifier = Modifier.width(8.dp))
            // User Avatar - 使用统一的头像显示逻辑
            val avatarDisplay = AvatarHelper.getDisplayAvatar(
                customAvatarUrl = userAvatarUrl,
                age = 0,
                gender = "",
                avatarType = ""
            )
            
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = Color(0xFFF3F4F6)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (avatarDisplay.first && userAvatarUrl != null) {
                        // 显示自定义头像
                        AsyncImage(
                            model = userAvatarUrl,
                            contentDescription = "User Avatar",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        // 显示emoji
                        Text(
                            text = userAvatarEmoji,
                            fontSize = 24.scaledSp()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiThinkingIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "thinking")
    val alpha1 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot1"
    )
    val alpha2 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot2"
    )
    val alpha3 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, delayMillis = 400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot3"
    )
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        // AI Avatar
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = Color(0xFF448AFF)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.SmartToy,
                    contentDescription = "AI",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        
        // Thinking bubble
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 2.dp,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Thinking",
                    fontSize = 16.scaledSp(),
                    color = Color(0xFF64748B),
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "●",
                    fontSize = 18.scaledSp(),
                    color = Color(0xFF448AFF),
                    modifier = Modifier.alpha(alpha1)
                )
                Text(
                    text = "●",
                    fontSize = 18.scaledSp(),
                    color = Color(0xFF448AFF),
                    modifier = Modifier.alpha(alpha2)
                )
                Text(
                    text = "●",
                    fontSize = 18.scaledSp(),
                    color = Color(0xFF448AFF),
                    modifier = Modifier.alpha(alpha3)
                )
            }
        }
    }
}

@Composable
private fun BottomBar(
    inputText: androidx.compose.ui.text.input.TextFieldValue,
    onInputChange: (androidx.compose.ui.text.input.TextFieldValue) -> Unit,
    onSendClick: () -> Unit,
    onStopAiResponse: () -> Unit,
    onMicPressed: () -> Unit,
    onMicReleased: () -> Unit,
    onMicCancelled: () -> Unit,
    onNavigateHome: () -> Unit,
    onNavigateProfile: () -> Unit,
    sending: Boolean,
    isRecording: Boolean,
    swipeOffset: Float,
    onSwipeOffsetChange: (Float) -> Unit,
    showCancelHint: Boolean,
    onShowCancelHintChange: (Boolean) -> Unit,
    uiState: AssistantUiState
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.0f))
    ) {
        // Input row - simplified (no left mic button)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            // Input field row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Text input
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    enabled = !sending, // AI 回复时禁用输入
                    placeholder = { 
                        Text(
                            if (sending) "AI is responding..." else "Type message here...", 
                            fontSize = 16.scaledSp(),
                            color = Color(0xFF94A3B8)
                        ) 
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                    shape = if (isRecording) {
                        RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp, topStart = 0.dp, topEnd = 0.dp)
                    } else {
                        RoundedCornerShape(16.dp)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = if (sending) Color(0xFFF5F5F5) else Color.White,
                        unfocusedContainerColor = if (sending) Color(0xFFF5F5F5) else Color.White,
                        disabledContainerColor = Color(0xFFF5F5F5),
                        focusedBorderColor = Color(0xFF448AFF),
                        unfocusedBorderColor = Color(0xFFCBD5E1),
                        disabledBorderColor = Color(0xFFE2E8F0)
                    ),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.scaledSp())
                )

                Spacer(modifier = Modifier.width(12.dp))

                // Send / Stop button
                if (sending) {
                    // AI 正在回复 - 显示暂停按钮
                    Surface(
                        onClick = onStopAiResponse,
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFFF5252) // 红色暂停按钮
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Stop AI",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                } else {
                    // 正常状态 - 显示发送按钮
                    val enabled = inputText.text.isNotBlank()
                    Surface(
                        onClick = { if (enabled) onSendClick() },
                        shape = RoundedCornerShape(16.dp),
                        color = if (enabled) Color(0xFF448AFF) else Color(0xFFE2E8F0)
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "Send",
                                tint = if (enabled) Color.White else Color(0xFF94A3B8),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom navigation - 启用语音输入功能（AI回复时禁用）
        SeniorBottomNavigationBar(
            selectedItem = 1,
            onItemSelected = { index ->
                when (index) {
                    0 -> onNavigateHome()
                    1 -> { /* Already on voice assistant screen */ }
                    2 -> onNavigateProfile()
                }
            },
            enableVoiceInput = !sending, // AI 回复时禁用语音输入
            isRecording = isRecording,
            recordingAmplitude = uiState.recordingAmplitude, // 传递振幅数据
            swipeOffset = swipeOffset,
            onSwipeOffsetChange = onSwipeOffsetChange,
            showCancelHint = showCancelHint,
            onShowCancelHintChange = onShowCancelHintChange,
            onMicPressed = if (!sending) onMicPressed else {{}}, // AI 回复时不响应
            onMicReleased = if (!sending) onMicReleased else {{}},
            onMicCancelled = if (!sending) onMicCancelled else {{}} // 上滑取消
        )
    }
}

/**
 * Recording overlay with voice visualization using Canvas and Spring animations
 */
@Composable
private fun RecordingOverlay(
    isRecording: Boolean,
    amplitude: Float,
    isCancelling: Boolean
) {
    // Animated background color
    val backgroundColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isRecording) Color.Black.copy(alpha = 0.6f) else Color.Transparent,
        animationSpec = tween(durationMillis = 300),
        label = "backgroundColor"
    )
    
    // 性能优化：不录音且背景透明时不渲染
    if (!isRecording && backgroundColor == Color.Transparent) return
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        // Siri-like wave visualization with cancel state
        SiriWaveVisualization(
            volume = amplitude,
            isCancelling = isCancelling
        )
        
        // Recording status text
        RecordingStatusText(isCancelling = isCancelling)
    }
}

/**
 * Siri-like waveform visualization using Canvas with attenuation and spring physics
 */
@Composable
private fun SiriWaveVisualization(
    volume: Float,
    isCancelling: Boolean
) {
    // A. 物理弹性动画：将输入的原始音量转化为平滑的振幅
    // 即使音量为0，也保持一个最小振幅 (0.1f)，让波浪保持呼吸感
    // 取消时振幅降至0.05f，波浪接近平直，暗示音频输入被切断
    val targetAmplitude = if (isCancelling) 0.05f else (volume.coerceIn(0f, 1f) * 1.5f + 0.1f)
    
    val animatedAmplitude by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy, // 无回弹，紧跟声音
            stiffness = Spring.StiffnessLow // 低刚度，产生类似液体的流动感
        ),
        label = "waveAmplitude"
    )
    
    // B. 相位动画：让波浪不断向右流动
    val infiniteTransition = rememberInfiniteTransition(label = "waveBreathing")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * kotlin.math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    
    // C. 颜色状态：正常是多彩的，取消时变为柔和的珊瑚红
    val softCoralRed = Color(0xFFFF8A80) // 柔和的珊瑚红色
    val waveColor1 by androidx.compose.animation.animateColorAsState(
        targetValue = if (isCancelling) softCoralRed else Color.Cyan,
        label = "waveColor1"
    )
    val waveColor2 by androidx.compose.animation.animateColorAsState(
        targetValue = if (isCancelling) softCoralRed else Color.Magenta,
        label = "waveColor2"
    )
    val waveColor3 by androidx.compose.animation.animateColorAsState(
        targetValue = if (isCancelling) softCoralRed else Color.White,
        label = "waveColor3"
    )
    
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .alpha(0.9f) // 轻微透明
    ) {
        val width = size.width
        val height = size.height
        val centerY = height / 2f
        
        // 绘制三条正弦波，参数略有不同以产生交错感
        
        // 波浪 1 (Cyan/Red)
        drawSineWave(
            amplitude = animatedAmplitude * 50.dp.toPx(),
            frequency = 1.0f,
            phase = phase,
            color = waveColor1.copy(alpha = 0.7f),
            width = width,
            centerY = centerY,
            strokeWidth = 3.dp.toPx()
        )
        
        // 波浪 2 (Magenta/Red) - 相位偏移，频率稍慢
        drawSineWave(
            amplitude = animatedAmplitude * 40.dp.toPx(),
            frequency = 0.8f,
            phase = phase + 1.5f,
            color = waveColor2.copy(alpha = 0.6f),
            width = width,
            centerY = centerY,
            strokeWidth = 3.dp.toPx()
        )
        
        // 波浪 3 (White/Red) - 主波浪，振幅最大
        drawSineWave(
            amplitude = animatedAmplitude * 60.dp.toPx(),
            frequency = 1.2f,
            phase = phase + 3.0f,
            color = waveColor3.copy(alpha = 0.8f),
            width = width,
            centerY = centerY,
            strokeWidth = 4.dp.toPx()
        )
        
        // Draw center microphone icon circle with gradient effect
        // 正常状态：柔和的蓝紫色，取消状态：柔和的珊瑚红
        val micButtonColor = if (isCancelling) Color(0xFFFF8A80) else Color(0xFF6366F1) // Indigo-500
        
        drawCircle(
            color = micButtonColor,
            radius = 60.dp.toPx(),
            center = Offset(width / 2f, centerY),
            style = Fill,
            alpha = 0.9f
        )
    }
    
    // Microphone icon overlay
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = "Recording",
            tint = Color.White,
            modifier = Modifier.size(48.dp)
        )
    }
}

/**
 * 绘制单条正弦波的辅助函数（带衰减效果）
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSineWave(
    amplitude: Float,
    frequency: Float,
    phase: Float,
    color: Color,
    width: Float,
    centerY: Float,
    strokeWidth: Float
) {
    val path = androidx.compose.ui.graphics.Path()
    path.reset()
    
    // 步长：5-10px 是性能与平滑度的好平衡点
    val step = 5f
    
    path.moveTo(0f, centerY)
    
    var x = 0f
    while (x <= width) {
        // 正弦波公式: y = A * sin(ωx + φ)
        val rawSine = kotlin.math.sin((x / width) * (2 * kotlin.math.PI.toFloat()) * frequency + phase)
        
        // 衰减因子 (Attenuation): 让波浪在屏幕两端逐渐变细
        // 使用抛物线衰减: 4 * x * (1-x) 在 0 和 1 处为 0，在 0.5 处为 1
        val normalizedX = x / width
        val attenuation = 4 * normalizedX * (1 - normalizedX)
        
        val y = centerY + rawSine * amplitude * attenuation
        
        path.lineTo(x, y)
        x += step
    }
    
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = strokeWidth,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    )
}

/**
 * Recording status text with animated dots
 */
@Composable
private fun RecordingStatusText(isCancelling: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        if (isCancelling) {
            // Cancel state - show warning with soft coral red
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Cancel,
                    contentDescription = "Cancel",
                    tint = Color(0xFFFF8A80),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Release to Cancel",
                    fontSize = 28.scaledSp(),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF8A80)
                )
            }
        } else {
            // Normal recording state
            val infiniteTransition = rememberInfiniteTransition(label = "recording")
            val dotAlpha by infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dotAlpha"
            )
            
            // Listening indicator
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(
                        color = Color(0xFF6366F1).copy(alpha = 0.2f),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Listening",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Listening",
                    fontSize = 18.scaledSp(),
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                repeat(3) {
                    Text(
                        text = "●",
                        fontSize = 16.scaledSp(),
                        color = Color.White.copy(alpha = dotAlpha),
                        modifier = Modifier.padding(start = 3.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = "Release to stop • Swipe up to cancel",
                fontSize = 15.scaledSp(),
                color = Color.White.copy(alpha = 0.85f),
                fontWeight = FontWeight.Medium
            )
        }
    }
}
