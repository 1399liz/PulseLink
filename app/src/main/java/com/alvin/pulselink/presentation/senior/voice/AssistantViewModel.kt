package com.alvin.pulselink.presentation.senior.voice

import android.content.Context
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alvin.pulselink.data.local.LocalDataSource
import com.alvin.pulselink.data.speech.AudioRecorderManager
import com.alvin.pulselink.domain.model.ChatMessage
import com.alvin.pulselink.domain.model.MessageType
import com.alvin.pulselink.domain.repository.ChatRepository
import com.alvin.pulselink.domain.repository.SeniorProfileRepository
import com.alvin.pulselink.domain.usecase.ChatWithAIUseCase
import com.alvin.pulselink.domain.usecase.GetHealthDataUseCase
import com.alvin.pulselink.domain.usecase.VoiceToTextUseCase
import com.alvin.pulselink.util.AvatarHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val chatWithAIUseCase: ChatWithAIUseCase,
    private val getHealthDataUseCase: GetHealthDataUseCase,
    private val chatRepository: ChatRepository,
    private val audioRecorderManager: AudioRecorderManager,
    private val voiceToTextUseCase: VoiceToTextUseCase,
    private val seniorProfileRepository: SeniorProfileRepository,
    private val firebaseAuth: com.google.firebase.auth.FirebaseAuth,
    @ApplicationContext private val context: Context
): ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()
    
    private val audioRecorder = com.alvin.pulselink.data.speech.AudioRecorder(context)
    private val audioPlayer = com.alvin.pulselink.data.speech.AudioPlayer(context)
    private var amplitudeJob: kotlinx.coroutines.Job? = null
    private var aiResponseJob: Job? = null // 用于取消 AI 回复任务
    private var pendingAiMessageId: String? = null // 预分配的 AI 消息 ID，用于阻断时写入
    private var pendingUserMessageId: String? = null // 用户消息 ID，用于标记停止请求
    
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    
    companion object {
        private const val TAG = "AssistantViewModel"
    }
    
    init {
        loadChatHistory()
        observeRecordingState()
        loadUserAvatar()
        observeAudioPlayback()
    }
    
    private fun observeRecordingState() {
        viewModelScope.launch {
            // 监听录音状态
            audioRecorderManager.isRecording.collect { isRecording ->
                _uiState.update { it.copy(listening = isRecording) }
            }
        }
        
        viewModelScope.launch {
            // 监听错误
            audioRecorderManager.error.collect { error ->
                if (error != null) {
                    _uiState.update { it.copy(error = error) }
                }
            }
        }
    }
    
    private fun observeAudioPlayback() {
        viewModelScope.launch {
            audioPlayer.isPlaying.collect { isPlaying ->
                if (!isPlaying) {
                    _uiState.update { it.copy(playingMessageId = null) }
                }
            }
        }
    }
    
    private fun loadChatHistory() {
        viewModelScope.launch {
            try {
                Log.d(TAG, "Starting to collect chat history...")
                chatRepository.getChatHistory().collect { allMessages ->
                    Log.d(TAG, "========== Chat History Update ==========")
                    Log.d(TAG, "Received ${allMessages.size} messages from Firestore (including blocked)")
                    
                    // 过滤掉 BLOCKED 状态的消息，只保留 NORMAL 消息
                    val messages = allMessages.filter { msg ->
                        if (msg.status == com.alvin.pulselink.domain.model.MessageStatus.BLOCKED) {
                            Log.d(TAG, "Filtering out BLOCKED message: ${msg.id} - ${msg.text.take(30)}")
                            false
                        } else {
                            true
                        }
                    }
                    
                    Log.d(TAG, "After filtering: ${messages.size} NORMAL messages")
                    messages.forEachIndexed { index, msg ->
                        Log.d(TAG, "  [$index] ${if (msg.fromAssistant) "AI" else "User"}: ${msg.text.take(50)}")
                    }
                    
                    // If no messages exist, add welcome message
                    if (messages.isEmpty()) {
                        val welcomeMessage = ChatMessage(
                            text = "Hello! I'm PulseLink, your health assistant.\n\nI can help you with:\n• Health advice based on your blood pressure\n• Medication reminders\n• General wellness tips\n\nHow can I help you today?",
                            fromAssistant = true,
                            timestamp = System.currentTimeMillis()
                        )
                        chatRepository.saveMessage(welcomeMessage)
                    }
                    
                    // 检查是否有新的 AI 回复
                    val newAiMessage = messages.lastOrNull()
                    val hasNewAiMessage = newAiMessage?.fromAssistant == true
                    
                    // 如果收到新的 AI 回复，清理 pending IDs
                    if (hasNewAiMessage && (pendingAiMessageId != null || pendingUserMessageId != null)) {
                        Log.d(TAG, "AI reply received, clearing pending IDs")
                        pendingAiMessageId = null
                        pendingUserMessageId = null
                    }
                    
                    // 总是更新UI状态（无论消息列表是否为空）
                    val sendingStatus = if (hasNewAiMessage) "false" else "keep current"
                    Log.d(TAG, "Updating UI with ${messages.size} messages, sending=$sendingStatus")
                    
                    _uiState.update { 
                        it.copy(
                            messages = messages,
                            isLoadingHistory = false,
                            sending = if (hasNewAiMessage) false else it.sending
                        ) 
                    }
                    
                    Log.d(TAG, "UI state updated, current messages count: ${_uiState.value.messages.size}")
                    Log.d(TAG, "========================================")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error loading chat history", e)
                _uiState.update { 
                    it.copy(
                        isLoadingHistory = false,
                        error = "Failed to load chat history"
                    ) 
                }
            }
        }
    }
    
    private fun loadUserAvatar() {
        viewModelScope.launch {
            try {
                // 获取当前用户的 senior ID
                val seniorId = firebaseAuth.currentUser?.uid
                
                if (seniorId.isNullOrBlank()) {
                    Log.w(TAG, "No senior ID found, using default avatar")
                    _uiState.update { it.copy(userAvatarEmoji = "🧓") }
                    return@launch
                }
                
                // 获取 senior 数据
                val result = seniorProfileRepository.getProfileById(seniorId)
                result.onSuccess { profile ->
                    val avatarEmoji = if (profile.avatarType.isNotBlank()) {
                        AvatarHelper.getAvatarEmoji(profile.avatarType)
                    } else {
                        AvatarHelper.getAvatarEmojiByAgeGender(profile.age, profile.gender)
                    }
                    Log.d(TAG, "User avatar loaded: $avatarEmoji (type: ${profile.avatarType})")
                    _uiState.update { it.copy(userAvatarEmoji = avatarEmoji) }
                }.onFailure { e ->
                    Log.e(TAG, "Failed to load user avatar", e)
                    // 使用默认头像
                    _uiState.update { it.copy(userAvatarEmoji = "🧓") }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error loading user avatar", e)
                _uiState.update { it.copy(userAvatarEmoji = "🧓") }
            }
        }
    }

    fun onInputChange(newValue: TextFieldValue) {
        _uiState.update { it.copy(inputText = newValue) }
    }

    fun sendTextMessage() {
        val text = _uiState.value.inputText.text.trim()
        if (text.isEmpty()) return
        
        Log.d(TAG, "========== Sending Text Message ==========")
        Log.d(TAG, "Message text: $text")
        
        aiResponseJob?.cancel() // 取消之前的任务
        
        // 乐观更新：立即显示用户消息
        val tempUserMessage = ChatMessage(
            id = "temp_text_${System.currentTimeMillis()}",
            text = text,
            fromAssistant = false,
            timestamp = System.currentTimeMillis()
        )
        
        val currentMessages = _uiState.value.messages.toMutableList()
        currentMessages.add(tempUserMessage)
        _uiState.update { 
            it.copy(
                messages = currentMessages,
                inputText = TextFieldValue("")
            ) 
        }
        
        Log.d(TAG, "Displayed temporary user message in UI")
        
        aiResponseJob = viewModelScope.launch {
            // Save user message to Firestore
            Log.d(TAG, "Saving user message to Firestore...")
            val saveResult = chatRepository.saveMessage(tempUserMessage.copy(id = "")) // 清空 ID 让 Firestore 生成
            Log.d(TAG, "Save result: ${if (saveResult.isSuccess) "SUCCESS" else "FAILED - ${saveResult.exceptionOrNull()?.message}"}")
            
            // 延迟显示 AI thinking，让用户先看到自己的消息
            kotlinx.coroutines.delay(300)
            
            // 预分配 AI 消息 ID（用于可能的阻断操作）
            val preAllocatedId = "ai_${System.currentTimeMillis()}_${(0..999).random()}"
            pendingAiMessageId = preAllocatedId
            Log.d(TAG, "Pre-allocated AI message ID: $preAllocatedId")
            
            _uiState.update { 
                it.copy(
                    sending = true,
                    error = null
                ) 
            }
            
            // 移除临时消息（Firestore 实时监听会添加真实消息）
            val updatedMessages = _uiState.value.messages.toMutableList()
            updatedMessages.removeAll { it.id == tempUserMessage.id }
            _uiState.update { it.copy(messages = updatedMessages) }
            
            try {
                // Get latest health data to provide context
                Log.d(TAG, "Fetching health data...")
                val healthDataResult = getHealthDataUseCase()
                val healthContext = healthDataResult.getOrNull()?.let { data ->
                    "Blood Pressure: ${data.systolic}/${data.diastolic} mmHg"
                }
                Log.d(TAG, "Health context: $healthContext")
                
                // Call AI Cloud Function
                Log.d(TAG, "Calling AI cloud function...")
                val aiResult = chatWithAIUseCase(text, healthContext)
                
                // 检查任务是否被取消（在 AI 调用完成后）
                if (!isActive) {
                    Log.d(TAG, "AI response cancelled after completion, checking for blocked status...")
                    pendingAiMessageId = null
                    _uiState.update { it.copy(sending = false) }
                    return@launch
                }
                
                if (aiResult.isSuccess) {
                    val reply = aiResult.getOrNull() ?: "Sorry, I couldn't process that."
                    Log.d(TAG, "AI Reply received: ${reply.take(50)}...")
                    
                    // 检查该消息 ID 是否已存在（用户点击了停止，已写入阻断消息）
                    val messageExists = _uiState.value.messages.any { it.id == preAllocatedId }
                    
                    if (messageExists) {
                        Log.d(TAG, "⚠️ Message ID already exists (user interrupted), saving AI reply as BLOCKED")
                        
                        // 将真实的 AI 回复标记为 BLOCKED 写入 Firestore（不显示在 UI）
                        val blockedAiReply = ChatMessage(
                            id = "${preAllocatedId}_blocked",  // 使用不同的 ID 避免冲突
                            text = reply,
                            fromAssistant = true,
                            timestamp = System.currentTimeMillis(),
                            status = com.alvin.pulselink.domain.model.MessageStatus.BLOCKED
                        )
                        chatRepository.saveMessage(blockedAiReply)
                        
                        pendingAiMessageId = null
                        _uiState.update { it.copy(sending = false) }
                        return@launch
                    }
                    
                    // 正常情况：使用预分配的 ID 保存 AI 回复（标记为 NORMAL）
                    val aiReply = ChatMessage(
                        id = preAllocatedId,
                        text = reply,
                        fromAssistant = true,
                        timestamp = System.currentTimeMillis(),
                        status = com.alvin.pulselink.domain.model.MessageStatus.NORMAL
                    )
                    
                    // Save AI response to Firestore（使用指定 ID）
                    chatRepository.saveMessage(aiReply)
                    
                    pendingAiMessageId = null
                    _uiState.update { 
                        it.copy(sending = false) 
                    }
                } else {
                    val error = aiResult.exceptionOrNull()
                    Log.e(TAG, "AI call failed", error)
                    
                    val errorMsg = ChatMessage(
                        id = preAllocatedId,
                        text = """
                            ❌ Error occurred:
                            
                            Type: ${error?.javaClass?.simpleName}
                            Message: ${error?.message}
                            
                            Please check:
                            1. Firebase Authentication (are you logged in?)
                            2. Cloud Function deployed?
                            3. API Key configured?
                            4. Internet connection?
                        """.trimIndent(),
                        fromAssistant = true,
                        timestamp = System.currentTimeMillis(),
                        status = com.alvin.pulselink.domain.model.MessageStatus.NORMAL
                    )
                    
                    chatRepository.saveMessage(errorMsg)
                    
                    pendingAiMessageId = null
                    _uiState.update { 
                        it.copy(
                            sending = false,
                            error = error?.message
                        ) 
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception in sendTextMessage", e)
                
                val errorMsg = ChatMessage(
                    id = preAllocatedId,
                    text = """
                        ❌ Exception occurred:
                        
                        Type: ${e.javaClass.simpleName}
                        Message: ${e.localizedMessage}
                        
                        Stack trace: ${e.stackTraceToString().take(500)}
                    """.trimIndent(),
                    fromAssistant = true,
                    timestamp = System.currentTimeMillis(),
                    status = com.alvin.pulselink.domain.model.MessageStatus.NORMAL
                )
                
                chatRepository.saveMessage(errorMsg)
                
                pendingAiMessageId = null
                _uiState.update { 
                    it.copy(
                        sending = false,
                        error = e.message
                    ) 
                }
            }
        }
    }
    
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
    
    fun stopAiResponse() {
        Log.d(TAG, "========== User Requested to Block AI Response ==========")
        
        val messageId = pendingAiMessageId
        if (messageId == null) {
            Log.w(TAG, "No pending AI message ID, cannot write blocked status")
            aiResponseJob?.cancel()
            aiResponseJob = null
            _uiState.update { it.copy(sending = false) }
            return
        }
        
        Log.d(TAG, "User requested to stop AI response for message: $messageId")
        
        val userMessageId = pendingUserMessageId
        if (userMessageId == null) {
            Log.w(TAG, "No pending user message ID, cannot mark stop request")
            aiResponseJob?.cancel()
            aiResponseJob = null
            pendingAiMessageId = null
            _uiState.update { it.copy(sending = false) }
            return
        }
        
        // 第一步：立即取消协程任务
        aiResponseJob?.cancel()
        aiResponseJob = null
        
        // 第二步：乐观更新 - 立即在 UI 显示阻断消息（标记为 NORMAL，正常显示）
        val interruptedMessage = ChatMessage(
            id = messageId,
            text = "⏸️ Response interrupted by user",
            fromAssistant = true,
            timestamp = System.currentTimeMillis(),
            status = com.alvin.pulselink.domain.model.MessageStatus.NORMAL  // 标记为 NORMAL，让它显示
        )
        
        val currentMessages = _uiState.value.messages.toMutableList()
        currentMessages.add(interruptedMessage)
        Log.d(TAG, "✅ Interrupted message displayed in UI immediately")
        
        // 第三步：立即更新 UI 状态（显示阻断消息 + 关闭 sending）
        _uiState.update { 
            it.copy(
                messages = currentMessages,
                sending = false
            ) 
        }
        
        // 第四步：异步标记用户消息的 stopRequested = true
        viewModelScope.launch {
            try {
                Log.d(TAG, "Marking user message as stop requested...")
                val updates = mapOf("stopRequested" to true)
                val result = chatRepository.updateMessage(userMessageId, updates)
                
                if (result.isSuccess) {
                    Log.d(TAG, "✅ Stop request marked in Firestore")
                } else {
                    Log.e(TAG, "❌ Failed to mark stop request: ${result.exceptionOrNull()?.message}")
                }
                
                // 清理状态
                pendingAiMessageId = null
                pendingUserMessageId = null
                
            } catch (e: Exception) {
                Log.e(TAG, "Exception while marking stop request", e)
            }
        }
        
        Log.d(TAG, "✅ AI response stop requested")
        Log.d(TAG, "=========================================")
    }
    
    fun clearChatHistory() {
        viewModelScope.launch {
            try {
                chatRepository.clearChatHistory().onSuccess {
                    Log.d(TAG, "Chat history cleared")
                }.onFailure { e ->
                    Log.e(TAG, "Failed to clear chat history", e)
                    _uiState.update { it.copy(error = "Failed to clear chat history") }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception clearing chat history", e)
            }
        }
    }

    private var recordingStartTime = 0L
    
    fun onMicPressed() {
        Log.d(TAG, "Starting audio recording with amplitude monitoring...")
        
        // 触觉反馈 - 按下震动
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(50)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Haptic feedback error", e)
        }
        
        try {
            val file = audioRecorder.startRecording()
            recordingStartTime = System.currentTimeMillis() // 记录开始时间
            
            _uiState.update { 
                it.copy(
                    isRecording = true,
                    recordedAudioFile = file,
                    recordingAmplitude = 0f
                ) 
            }
            
            // 启动音量监测协程
            amplitudeJob = viewModelScope.launch {
                while (isActive) {
                    val maxAmp = audioRecorder.getMaxAmplitude()
                    val normalizedAmp = (maxAmp / 32767f).coerceIn(0f, 1f)
                    _uiState.update { it.copy(recordingAmplitude = normalizedAmp) }
                    kotlinx.coroutines.delay(100) // 每100ms采样一次
                }
            }
            
            Log.d(TAG, "Recording started successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            _uiState.update { 
                it.copy(
                    isRecording = false,
                    recordingAmplitude = 0f,
                    error = "Failed to start recording: ${e.message}"
                ) 
            }
        }
    }
    
    fun onMicCancelled() {
        Log.d(TAG, "Recording cancelled by user (swipe up)")
        
        // 停止音量监测
        amplitudeJob?.cancel()
        amplitudeJob = null
        
        // 取消录音
        audioRecorder.cancelRecording()
        
        _uiState.update { 
            it.copy(
                isRecording = false,
                recordingAmplitude = 0f,
                recordedAudioFile = null,
                error = null // 取消不显示错误
            ) 
        }
    }
    
    fun onMicReleased() {
        Log.d(TAG, "Stopping audio recording and processing...")
        
        // 检查录音时长，避免误触
        val recordingDuration = System.currentTimeMillis() - recordingStartTime
        if (recordingDuration < 1200) { // 少于1.2秒认为说话太短
            Log.d(TAG, "Recording too short (${recordingDuration}ms), canceling...")
            amplitudeJob?.cancel()
            amplitudeJob = null
            audioRecorder.cancelRecording()
            
            _uiState.update { 
                it.copy(
                    isRecording = false,
                    recordingAmplitude = 0f,
                    recordedAudioFile = null,
                    error = "Speaking time is too short, please hold and speak longer"
                ) 
            }
            return
        }
        
        // 停止音量监测
        amplitudeJob?.cancel()
        amplitudeJob = null
        
        val audioFile = audioRecorder.stopRecording()
        if (audioFile == null) {
            Log.e(TAG, "No audio file generated")
            _uiState.update { 
                it.copy(
                    isRecording = false,
                    recordingAmplitude = 0f,
                    recordedAudioFile = null,
                    error = "Recording failed"
                ) 
            }
            return
        }
        
        // 立即更新UI状态，不等待上传
        _uiState.update { 
            it.copy(
                isRecording = false,
                recordingAmplitude = 0f,
                recordedAudioFile = null
            ) 
        }
        
        // 1. 先计算音频时长
        val duration = getAudioDuration(audioFile)
        Log.d(TAG, "Audio duration: ${duration}s")
        
        // 2. 乐观更新：立即在 UI 显示临时音频消息
        val tempAudioMessage = ChatMessage(
            id = "temp_audio_${System.currentTimeMillis()}",
            text = "",
            fromAssistant = false,
            type = MessageType.AUDIO,
            audioGcsUri = null,
            audioDownloadUrl = audioFile.absolutePath, // 临时使用本地路径
            duration = duration,
            timestamp = System.currentTimeMillis()
        )
        
        val currentMessages = _uiState.value.messages.toMutableList()
        currentMessages.add(tempAudioMessage)
        _uiState.update { it.copy(messages = currentMessages) }
        
        Log.d(TAG, "Displayed temporary audio message in UI, uploading in background...")
        
        // 3. 后台异步上传和发送
        aiResponseJob?.cancel() // 取消之前的任务
        aiResponseJob = viewModelScope.launch {
            try {
                // 延迟显示 AI thinking 状态，让用户先看到自己的消息
                kotlinx.coroutines.delay(300)
                
                // 预分配 AI 消息 ID（用于可能的阻断操作）
                val preAllocatedId = "ai_audio_${System.currentTimeMillis()}_${(0..999).random()}"
                pendingAiMessageId = preAllocatedId
                Log.d(TAG, "Pre-allocated AI message ID for voice: $preAllocatedId")
                
                _uiState.update { it.copy(sending = true) }
                
                // 异步上传，传递预分配的 AI 消息 ID
                val result = chatRepository.sendVoiceMessage(audioFile, duration, preAllocatedId)
                
                result.onSuccess { userMessageId ->
                    Log.d(TAG, "Voice message uploaded successfully with ID: $userMessageId")
                    // 保存用户消息 ID，用于可能的停止标记
                    pendingUserMessageId = userMessageId
                    
                    // 删除本地临时文件
                    audioFile.delete()
                    
                    // 移除临时消息（Firestore 实时监听会添加真实消息）
                    val updatedMessages = _uiState.value.messages.toMutableList()
                    updatedMessages.removeAll { it.id == tempAudioMessage.id }
                    _uiState.update { it.copy(messages = updatedMessages) }
                    
                    // 注意：此时 pendingAiMessageId 和 pendingUserMessageId 仍然有效
                    // 如果用户点击停止，会标记用户消息的 stopRequested = true
                }.onFailure { e ->
                    // 上传失败，清理状态
                    pendingAiMessageId = null
                    pendingUserMessageId = null
                    
                    // 移除临时消息
                    val updatedMessages = _uiState.value.messages.toMutableList()
                    updatedMessages.removeAll { it.id == tempAudioMessage.id }
                    _uiState.update { it.copy(messages = updatedMessages) }
                    throw e
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error processing audio message", e)
                audioFile?.delete()
                
                pendingAiMessageId = null
                pendingUserMessageId = null
                
                val errorMsg = ChatMessage(
                    text = "❌ Failed to process audio: ${e.message}",
                    fromAssistant = true,
                    type = com.alvin.pulselink.domain.model.MessageType.TEXT,
                    timestamp = System.currentTimeMillis()
                )
                chatRepository.saveMessage(errorMsg)
                
                _uiState.update { 
                    it.copy(
                        sending = false,
                        recordedAudioFile = null,
                        error = "Audio processing failed: ${e.message}"
                    ) 
                }
            }
        }
    }
    
    /**
     * 获取音频文件时长（秒）
     */
    private fun getAudioDuration(file: java.io.File): Int {
        return try {
            val mediaPlayer = android.media.MediaPlayer()
            mediaPlayer.setDataSource(file.absolutePath)
            mediaPlayer.prepare()
            val durationMs = mediaPlayer.duration
            mediaPlayer.release()
            (durationMs / 1000) // 转换为秒
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get audio duration", e)
            0
        }
    }
    
    /**
     * 播放音频消息
     */
    fun playAudioMessage(messageId: String, downloadUrl: String) {
        viewModelScope.launch {
            try {
                Log.d(TAG, "Playing audio message: $messageId")
                Log.d(TAG, "Download URL: $downloadUrl")
                
                if (downloadUrl.isBlank()) {
                    Log.e(TAG, "Download URL is empty")
                    _uiState.update { 
                        it.copy(error = "Audio URL is missing") 
                    }
                    return@launch
                }
                
                // 停止之前的播放
                if (_uiState.value.playingMessageId != null) {
                    Log.d(TAG, "Stopping previous playback")
                    audioPlayer.stop()
                }
                
                _uiState.update { it.copy(playingMessageId = messageId) }
                audioPlayer.playUrl(downloadUrl)
                
            } catch (e: Exception) {
                Log.e(TAG, "Failed to play audio", e)
                _uiState.update { 
                    it.copy(
                        playingMessageId = null,
                        error = "Failed to play audio: ${e.message}"
                    ) 
                }
            }
        }
    }
    
    /**
     * 停止音频播放
     */
    fun stopAudioPlayback() {
        Log.d(TAG, "Stopping audio playback")
        audioPlayer.stop()
        _uiState.update { it.copy(playingMessageId = null) }
    }
    
    override fun onCleared() {
        super.onCleared()
        amplitudeJob?.cancel()
        audioRecorderManager.destroy()
        audioRecorder.destroy()
        audioPlayer.destroy()
    }
}
