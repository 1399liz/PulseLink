package com.alvin.pulselink.presentation.caregiver.aichat

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.alvin.pulselink.domain.model.ChatMessage
import com.alvin.pulselink.domain.model.MessageType
import com.alvin.pulselink.presentation.common.components.AudioMessageCard
import com.alvin.pulselink.util.AvatarHelper
import kotlinx.coroutines.launch
import androidx.compose.animation.core.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Caregiver AI Chat Screen
 * Caregiver 与 AI 对话，咨询关于特定老人的信息
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaregiverAIChatScreen(
    seniorId: String,
    seniorName: String,
    nickname: String,
    onNavigateBack: () -> Unit,
    viewModel: CaregiverAIChatViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var swipeOffset by remember { mutableStateOf(0f) }
    var showCancelHint by remember { mutableStateOf(false) }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission = isGranted
        if (isGranted) {
            // Keep consistent with senior flow: start recording right away after grant.
            viewModel.onMicPressed()
        }
    }

    // 初始化 ViewModel
    LaunchedEffect(seniorId) {
        viewModel.initialize(seniorId)
    }

    // 自动滚动到底部
    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            coroutineScope.launch {
                listState.animateScrollToItem(uiState.messages.size - 1)
            }
        }
    }

    // 显示错误
    uiState.error?.let { error ->
        LaunchedEffect(error) {
            // 可以在这里显示 Snackbar
            viewModel.clearError()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 紫色渐变顶部栏
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF9333EA),
                shadowElevation = 4.dp
            ) {
                Column {
                    Spacer(modifier = Modifier.height(40.dp)) // 为系统状态栏预留空间
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = seniorName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 20.sp
                            )
                            Text(
                                text = nickname,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 14.sp
                            )
                        }
                        
                        // 老人头像 - 使用统一的头像显示逻辑
                        val avatarDisplay = AvatarHelper.getDisplayAvatar(
                            customAvatarUrl = uiState.seniorAvatarUrl,
                            age = 0,
                            gender = "",
                            avatarType = ""
                        )
                        
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarDisplay.first && uiState.seniorAvatarUrl != null) {
                                // 显示自定义头像
                                AsyncImage(
                                    model = uiState.seniorAvatarUrl,
                                    contentDescription = "Senior Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                // 显示emoji
                                Text(
                                    text = uiState.seniorAvatarEmoji,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontSize = 28.sp
                                )
                            }
                        }
                    }
                }
            }

            // 聊天消息列表
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFF5F5F5))
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color(0xFF9333EA)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 欢迎消息
                        item {
                            WelcomeMessage(seniorName = seniorName)
                        }
                        
                        // 聊天消息
                        items(
                            items = uiState.messages,
                            key = { it.id }
                        ) { message ->
                            MessageBubble(
                                message = message,
                                caregiverAvatarUrl = uiState.caregiverAvatarUrl,
                                isPlaying = uiState.playingMessageId == message.id,
                                onPlayClick = { id, url -> viewModel.playAudioMessage(id, url) },
                                onPauseClick = { viewModel.stopAudioPlayback() }
                            )
                        }
                        
                        // AI thinking indicator
                        if (uiState.sending) {
                            item(key = "ai_thinking") {
                                AiThinkingIndicator()
                            }
                        }
                    }
                }
            }

            // 底部输入区域
            BottomInputArea(
                text = uiState.inputText,
                onTextChange = viewModel::updateInputText,
                onSend = { viewModel.sendTextMessage(uiState.inputText) },
                onQuestionClick = { viewModel.sendQuickQuestion(it) },
                enabled = !uiState.sending,
                sending = uiState.sending,
                isRecording = uiState.isRecording,
                recordingAmplitude = uiState.recordingAmplitude,
                swipeOffset = swipeOffset,
                onSwipeOffsetChange = { swipeOffset = it },
                showCancelHint = showCancelHint,
                onShowCancelHintChange = { showCancelHint = it },
                onMicPressed = {
                    if (uiState.sending) return@BottomInputArea
                    if (hasAudioPermission) {
                        viewModel.onMicPressed()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onMicReleased = { viewModel.onMicReleased() },
                onMicCancelled = { viewModel.onMicCancelled() }
            )
        }

        // Recording overlay (same concept as senior voice assistant)
        RecordingOverlay(
            isRecording = uiState.isRecording,
            amplitude = uiState.recordingAmplitude,
            isCancelling = showCancelHint
        )
    }
}

/**
 * 欢迎消息
 */
@Composable
private fun WelcomeMessage(
    seniorName: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        // AI Avatar
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = Color(0xFF9333EA)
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
        
        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(12.dp)
        ) {
            Text(
                text = "You are now consulting about $seniorName. What would you like to know?",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF374151),
                fontSize = 16.sp
            )
        }
    }
}

/**
 * 消息气泡
 */
@Composable
private fun MessageBubble(
    message: ChatMessage,
    caregiverAvatarUrl: String? = null,
    isPlaying: Boolean = false,
    onPlayClick: (String, String) -> Unit = { _, _ -> },
    onPauseClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isAssistant = message.fromAssistant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = if (isAssistant) Arrangement.Start else Arrangement.End
    ) {
        if (isAssistant) {
            // AI Avatar
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = Color(0xFF9333EA)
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
        
        if (message.type == MessageType.AUDIO) {
            AudioMessageCard(
                duration = message.duration,
                isPlaying = isPlaying,
                isFromAssistant = isAssistant,
                onPlayClick = { onPlayClick(message.id, message.audioDownloadUrl ?: "") },
                backgroundColor = if (isAssistant) Color.White else Color(0xFFE9D5FF),
                buttonColor = Color(0xFF9333EA),
                buttonSize = 40.dp
            )
        } else {
            Box(
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isAssistant) {
                            Color.White
                        } else {
                            Color(0xFFE9D5FF) // 浅紫色
                        }
                    )
                    .padding(12.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF1F2937),
                    fontSize = 16.sp
                )
            }
        }
        
        if (!isAssistant) {
            Spacer(modifier = Modifier.width(8.dp))
            // Caregiver Avatar - 使用自定义头像
            val avatarDisplay = AvatarHelper.getDisplayAvatar(
                customAvatarUrl = caregiverAvatarUrl,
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
                    if (avatarDisplay.first && caregiverAvatarUrl != null) {
                        AsyncImage(
                            model = caregiverAvatarUrl,
                            contentDescription = "Caregiver",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Caregiver",
                            tint = Color(0xFF6B7280),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * AI Thinking Indicator
 */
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
            color = Color(0xFF9333EA)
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
        
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 1.dp,
            shadowElevation = 1.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(alpha1)
                        .background(Color(0xFF9333EA), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(alpha2)
                        .background(Color(0xFF9333EA), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(alpha3)
                        .background(Color(0xFF9333EA), CircleShape)
                )
            }
        }
    }
}

/**
 * 底部输入区域（包含输入框和快捷问题）
 */
@Composable
private fun BottomInputArea(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onQuestionClick: (String) -> Unit,
    enabled: Boolean,
    sending: Boolean,
    isRecording: Boolean,
    recordingAmplitude: Float,
    swipeOffset: Float,
    onSwipeOffsetChange: (Float) -> Unit,
    showCancelHint: Boolean,
    onShowCancelHintChange: (Boolean) -> Unit,
    onMicPressed: () -> Unit,
    onMicReleased: () -> Unit,
    onMicCancelled: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.White,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // 输入框和按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = "Type your question...",
                            color = Color(0xFF9CA3AF)
                        )
                    },
                    enabled = enabled,
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFE5E7EB),
                        unfocusedBorderColor = Color(0xFFE5E7EB),
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )

                // 麦克风按钮（按住说话，上滑取消）
                val cancelThreshold = 120f
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .pointerInput(enabled, sending) {
                            if (enabled && !sending) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val downPosition = down.position
                                    down.consume()

                                    onSwipeOffsetChange(0f)
                                    onShowCancelHintChange(false)

                                    onMicPressed()

                                    var isCancelled = false
                                    var isReleased = false
                                    do {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { change ->
                                            if (change.id == down.id) {
                                                val currentPosition = change.position
                                                val deltaY = currentPosition.y - downPosition.y
                                                val offset = -deltaY
                                                onSwipeOffsetChange(offset)
                                                onShowCancelHintChange(offset > 80f)
                                                if (offset > cancelThreshold) isCancelled = true
                                                change.consume()
                                                if (!change.pressed) isReleased = true
                                            }
                                        }
                                    } while (!isReleased)

                                    onSwipeOffsetChange(0f)
                                    onShowCancelHintChange(false)

                                    if (isCancelled) onMicCancelled() else onMicReleased()
                                }
                            }
                        },
                    shape = CircleShape,
                    color = if (isRecording) Color(0xFFFF5252) else Color(0xFF9333EA)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Hold to talk",
                            tint = Color.White
                        )
                    }
                }

                // 发送按钮（灰色圆形）
                IconButton(
                    onClick = onSend,
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (enabled && text.isNotBlank()) Color(0xFF9333EA) else Color(0xFFE5E7EB),
                            CircleShape
                        ),
                    enabled = enabled && text.isNotBlank()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (enabled && text.isNotBlank()) Color.White else Color(0xFF9CA3AF)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 快捷问题标题
            Text(
                text = "Quick Questions:",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF374151)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 快捷问题按钮（2x2 网格）
            QuickQuestionsGrid(
                onQuestionClick = onQuestionClick,
                enabled = enabled
            )
        }
    }
}

@Composable
private fun RecordingOverlay(
    isRecording: Boolean,
    amplitude: Float,
    isCancelling: Boolean
) {
    val backgroundColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (isRecording) Color.Black.copy(alpha = 0.6f) else Color.Transparent,
        animationSpec = tween(durationMillis = 250),
        label = "cg_recording_bg"
    )

    if (!isRecording && backgroundColor == Color.Transparent) return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        val infinite = rememberInfiniteTransition(label = "cg_wave")
        val a1 by infinite.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "a1"
        )
        val a2 by infinite.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(600, delayMillis = 200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "a2"
        )
        val a3 by infinite.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(600, delayMillis = 400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "a3"
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Simple amplitude indicator (kept lightweight vs full Siri wave)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val base = (0.2f + amplitude.coerceIn(0f, 1f) * 0.8f)
                val color = if (isCancelling) Color(0xFFFF8A80) else Color(0xFF9333EA)
                Box(
                    modifier = Modifier
                        .size((10.dp.value * base).dp)
                        .alpha(a1)
                        .background(color, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size((10.dp.value * base).dp)
                        .alpha(a2)
                        .background(color, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size((10.dp.value * base).dp)
                        .alpha(a3)
                        .background(color, CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = if (isCancelling) "Release to cancel" else "Recording…",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isCancelling) "Swipe up to cancel" else "Swipe up to cancel",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/**
 * 快捷问题网格
 */
@Composable
private fun QuickQuestionsGrid(
    onQuestionClick: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val quickQuestions = listOf(
        "How is their health today?",
        "Did they take medication?",
        "Any emergency alerts?",
        "Recent activity summary"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 第一行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickQuestionCard(
                question = quickQuestions[0],
                onClick = { onQuestionClick(quickQuestions[0]) },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
            QuickQuestionCard(
                question = quickQuestions[1],
                onClick = { onQuestionClick(quickQuestions[1]) },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
        }
        
        // 第二行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickQuestionCard(
                question = quickQuestions[2],
                onClick = { onQuestionClick(quickQuestions[2]) },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
            QuickQuestionCard(
                question = quickQuestions[3],
                onClick = { onQuestionClick(quickQuestions[3]) },
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * 快捷问题卡片
 */
@Composable
private fun QuickQuestionCard(
    question: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF374151)
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5E7EB))
    ) {
        Text(
            text = question,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}
