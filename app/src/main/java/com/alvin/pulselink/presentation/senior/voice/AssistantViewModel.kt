package com.alvin.pulselink.presentation.senior.voice

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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
    private val localDataSource: LocalDataSource,
    @ApplicationContext private val context: Context
): ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()
    
    private val     audioRecorder = com.alvin.pulselink.data.speech.AudioRecorder(context)
    private val audioPlayer = com.alvin.pulselink.data.speech.AudioPlayer(context)
    private val ttsManager = com.alvin.pulselink.data.speech.TextToSpeechManager(context)
    private var amplitudeJob: kotlinx.coroutines.Job? = null
    private var aiResponseJob: Job? = null // 用于取消 AI 回复任务
    private var pendingAiMessageId: String? = null // 预分配的 AI 消息 ID，用于阻断时写入
    private var pendingUserMessageId: String? = null // 用户消息 ID，用于标记停止请求
    
    // Track last processed AI message ID to avoid duplicate TTS
    private var lastProcessedAiMessageId: String? = null

    // Tracks AI message IDs that the user explicitly interrupted.
    // Used to prevent voice uploads finishing later from re-enabling thinking / AI writes.
    private val interruptedAiMessageIds = linkedSetOf<String>()

    private fun rememberInterruptedAiMessageId(id: String) {
        interruptedAiMessageIds.add(id)
        // cap size to avoid unbounded growth
        if (interruptedAiMessageIds.size > 50) {
            val iterator = interruptedAiMessageIds.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
    }
    
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    
    companion object {
        private const val TAG = "AssistantViewModel"
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = cm.activeNetwork ?: return false
                val capabilities = cm.getNetworkCapabilities(network) ?: return false
                val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val hasTransport = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                hasInternet && hasTransport
            } else {
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.isConnected == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Network check failed", e)
            false
        }
    }
    
    init {
        loadChatHistory()
        observeRecordingState()
        loadUserAvatar()
        observeAudioPlayback()
        loadTTSPreference()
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
    
    private fun loadTTSPreference() {
        viewModelScope.launch {
            try {
                val ttsEnabled = localDataSource.getTTSEnabled()
                _uiState.update { it.copy(ttsEnabled = ttsEnabled) }
                Log.d(TAG, "TTS preference loaded: $ttsEnabled")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load TTS preference", e)
                _uiState.update { it.copy(ttsEnabled = false) }
            }
        }
    }
    
    /**
     * Toggle TTS on/off
     */
    fun toggleTTS() {
        viewModelScope.launch {
            val newValue = !_uiState.value.ttsEnabled
            try {
                localDataSource.setTTSEnabled(newValue)
                _uiState.update { it.copy(ttsEnabled = newValue) }
                Log.d(TAG, "TTS toggled: $newValue")
                
                // Stop current TTS if disabling
                if (!newValue) {
                    ttsManager.stop()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to toggle TTS", e)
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
                    // 同时过滤掉以temp_开头的临时消息（它们会被Firestore的真实消息替换）
                    val messages = allMessages.filter { msg ->
                        if (msg.status == com.alvin.pulselink.domain.model.MessageStatus.BLOCKED) {
                            Log.d(TAG, "Filtering out BLOCKED message: ${msg.id} - ${msg.text.take(30)}")
                            false
                        } else if (msg.id.startsWith("temp_")) {
                            Log.d(TAG, "Filtering out temporary message: ${msg.id}")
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
                    
                    // 检查是否有新的 AI 回复（且匹配预分配的ID）
                    val newAiMessage = messages.lastOrNull()
                    val isExpectedAiReply = newAiMessage?.fromAssistant == true && 
                                           newAiMessage.id == pendingAiMessageId
                    
                    // 如果收到预期的 AI 回复，清理 pending IDs 并关闭 sending
                    val shouldStopSending = if (isExpectedAiReply) {
                        Log.d(TAG, "✅ Expected AI reply received (ID: ${newAiMessage?.id}), clearing pending IDs")
                        pendingAiMessageId = null
                        pendingUserMessageId = null
                        
                        // Trigger TTS if enabled and this is a new AI message
                        if (_uiState.value.ttsEnabled && newAiMessage != null && 
                            newAiMessage.id != lastProcessedAiMessageId) {
                            lastProcessedAiMessageId = newAiMessage.id
                            if (newAiMessage.type == com.alvin.pulselink.domain.model.MessageType.TEXT) {
                                // Only speak text messages (not audio messages)
                                Log.d(TAG, "🔊 Triggering TTS for AI reply: ${newAiMessage.text.take(50)}...")
                                ttsManager.speak(newAiMessage.text)
                            }
                        }
                        
                        true
                    } else if (newAiMessage?.fromAssistant == true && _uiState.value.sending) {
                        // 兼容：如果收到任何AI回复且当前在sending状态，也关闭sending
                        Log.d(TAG, "⚠️ Unexpected AI reply (ID: ${newAiMessage.id}), but clearing sending state")
                        pendingAiMessageId = null
                        pendingUserMessageId = null
                        
                        // Also trigger TTS for unexpected AI replies if enabled
                        if (_uiState.value.ttsEnabled && newAiMessage.id != lastProcessedAiMessageId) {
                            lastProcessedAiMessageId = newAiMessage.id
                            if (newAiMessage.type == com.alvin.pulselink.domain.model.MessageType.TEXT) {
                                Log.d(TAG, "🔊 Triggering TTS for unexpected AI reply: ${newAiMessage.text.take(50)}...")
                                ttsManager.speak(newAiMessage.text)
                            }
                        }
                        
                        true
                    } else {
                        false
                    }
                    
                    // 总是更新UI状态（无论消息列表是否为空）
                    val sendingStatus = if (shouldStopSending) "false" else "keep current"
                    Log.d(TAG, "📥 Updating UI with ${messages.size} messages, sending=$sendingStatus")
                    Log.d(TAG, "📥 Before update: sending=${_uiState.value.sending}, pendingAiMessageId=$pendingAiMessageId")
                    
                    _uiState.update { 
                        it.copy(
                            messages = messages,
                            isLoadingHistory = false,
                            sending = if (shouldStopSending) false else it.sending
                        ) 
                    }
                    
                    Log.d(TAG, "📥 After update: sending=${_uiState.value.sending}, messages=${_uiState.value.messages.size}")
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
                // 获取当前用户的 Auth UID
                val authUid = firebaseAuth.currentUser?.uid
                
                if (authUid.isNullOrBlank()) {
                    Log.w(TAG, "No senior ID found, using default avatar")
                    _uiState.update { it.copy(userAvatarEmoji = "🧓") }
                    return@launch
                }
                
                // 获取 senior 数据（优先按 userId 查找，兼容 profileId != uid 的情况）
                val result = seniorProfileRepository.getProfileByUserId(authUid)
                    .mapCatching { it ?: throw Exception("Profile not found") }
                result.onSuccess { profile ->
                    val avatarEmoji = if (profile.avatarType.isNotBlank()) {
                        AvatarHelper.getAvatarEmoji(profile.avatarType)
                    } else {
                        AvatarHelper.getAvatarEmojiByAgeGender(profile.age, profile.gender)
                    }
                    Log.d(TAG, "User avatar loaded: $avatarEmoji (type: ${profile.avatarType}), customUrl: ${profile.customAvatarUrl}")
                    _uiState.update { 
                        it.copy(
                            userAvatarEmoji = avatarEmoji,
                            userAvatarUrl = profile.customAvatarUrl
                        ) 
                    }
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

        if (!isNetworkAvailable()) {
            _uiState.update { it.copy(error = "Network unavailable. Please check your connection and try again.") }
            return
        }
        
        Log.d(TAG, "========== Sending Text Message ==========")
        Log.d(TAG, "Message text: $text")
        
        // 取消之前的任务并等待取消完成
        aiResponseJob?.cancel()
        aiResponseJob = null
        
        // 乐观更新：立即显示用户消息 + thinking 状态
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
                inputText = TextFieldValue(""),
                sending = true,  // 立即显示 thinking 状态
                error = null
            ) 
        }
        
        Log.d(TAG, "Displayed temporary user message + thinking state in UI")
        
        aiResponseJob = viewModelScope.launch {
            var savedToFirestore = false
            try {
                // Save user message to Firestore
                Log.d(TAG, "Saving user message to Firestore...")
                Log.d(TAG, "Temp message ID: ${tempUserMessage.id}")
                
                val saveResult = withTimeoutOrNull(15_000) {
                    chatRepository.saveMessage(tempUserMessage.copy(id = ""))
                }
                
                if (saveResult == null) {
                    Log.e(TAG, "❌ saveMessage timed out after 15 seconds")
                    _uiState.update {
                        val updated = it.messages.toMutableList().apply {
                            removeAll { msg -> msg.id == tempUserMessage.id }
                        }
                        it.copy(
                            messages = updated,
                            sending = false,
                            error = "Network timeout while sending message. Please try again."
                        )
                    }
                    return@launch
                }

                if (saveResult.isFailure) {
                    val err = saveResult.exceptionOrNull()
                    Log.e(TAG, "❌ saveMessage failed", err)
                    _uiState.update {
                        val updated = it.messages.toMutableList().apply {
                            removeAll { msg -> msg.id == tempUserMessage.id }
                        }
                        it.copy(
                            messages = updated,
                            sending = false,
                            error = err?.message ?: "Failed to send message. Please try again."
                        )
                    }
                    return@launch
                }

                Log.d(TAG, "✅ saveMessage success")
                savedToFirestore = true
                
                // 等待一小段时间确保 Firestore 写入完成
                // 这样 Cloud Function 查询历史时能获取到刚发送的消息
                delay(300)
            } catch (e: Exception) {
                Log.e(TAG, "❌ Exception during saveMessage", e)
                _uiState.update {
                    val updated = it.messages.toMutableList().apply {
                        removeAll { msg -> msg.id == tempUserMessage.id }
                    }
                    it.copy(
                        messages = updated,
                        sending = false,
                        error = e.message ?: "Failed to send message."
                    )
                }
                return@launch
            }

            if (!savedToFirestore) {
                _uiState.update { it.copy(sending = false) }
                return@launch
            }

            if (!isNetworkAvailable()) {
                _uiState.update { it.copy(sending = false, error = "Network unavailable. Please try again.") }
                return@launch
            }
            
            // 预分配 AI 消息 ID（用于可能的阻断操作）
            val preAllocatedId = "ai_${System.currentTimeMillis()}_${(0..999).random()}"
            pendingAiMessageId = preAllocatedId
            Log.d(TAG, "Pre-allocated AI message ID: $preAllocatedId")
            
            // 不删除临时消息，让Firestore监听自然替换它
            // Firestore会先返回用户消息，然后临时消息会被过滤掉
            
            try {
                // Get latest health data to provide context (if allowed by privacy settings)
                val authUid = firebaseAuth.currentUser?.uid
                val allowAiPersonal = if (!authUid.isNullOrBlank()) {
                    (seniorProfileRepository.getProfileByUserId(authUid).getOrNull())
                        ?.allowAiReadPersonalData
                        ?: true
                } else {
                    true
                }

                val healthContext = if (allowAiPersonal) {
                    Log.d(TAG, "Fetching health data...")
                    val healthDataResult = getHealthDataUseCase()
                    healthDataResult.getOrNull()?.let { data ->
                        "Blood Pressure: ${data.systolic}/${data.diastolic} mmHg"
                    }
                } else {
                    Log.d(TAG, "Privacy setting: AI personal data access disabled; skipping personal context")
                    null
                }
                Log.d(TAG, "Health context: $healthContext")
                
                // Call AI Cloud Function
                Log.d(TAG, "🤖 Calling AI cloud function...")
                Log.d(TAG, "Current UI state before AI call: sending=${_uiState.value.sending}")
                val aiResult = chatWithAIUseCase(text, healthContext)
                Log.d(TAG, "🤖 AI call completed, result: ${if (aiResult.isSuccess) "SUCCESS" else "FAILED"}")
                
                if (aiResult.isSuccess) {
                    val reply = aiResult.getOrNull() ?: "Sorry, I couldn't process that."
                    Log.d(TAG, "✅ AI Reply received: ${reply.take(50)}...")
                    Log.d(TAG, "Current UI state after AI reply: sending=${_uiState.value.sending}, messages=${_uiState.value.messages.size}")
                    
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
                    Log.d(TAG, "💾 Saving AI reply to Firestore with ID: $preAllocatedId")
                    chatRepository.saveMessage(aiReply)
                    Log.d(TAG, "💾 AI reply saved successfully")
                    
                    pendingAiMessageId = null
                    _uiState.update { 
                        it.copy(sending = false) 
                    }
                    Log.d(TAG, "✅ Set sending = false after AI reply")
                } else {
                    val error = aiResult.exceptionOrNull()

                    // If the coroutine was cancelled (user interrupted), don't write an error message bubble.
                    if (error is CancellationException) {
                        Log.d(TAG, "AI call cancelled by user, skipping error message")
                        pendingAiMessageId = null
                        _uiState.update { it.copy(sending = false) }
                        return@launch
                    }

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
            } catch (e: CancellationException) {
                // 用户主动中断 / 协程取消：不要把它当成错误消息写入聊天
                Log.d(TAG, "sendTextMessage coroutine cancelled", e)
                _uiState.update { it.copy(sending = false) }
                return@launch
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

        // Remember this interruption so voice flow can finalize stopRequested if upload finishes later.
        rememberInterruptedAiMessageId(messageId)

        // 对于语音：pendingUserMessageId 用于写 stopRequested。
        // 对于文字：没有 userMessageId 也应该正常显示“已中止”，并且不显示错误信息。
        val userMessageId = pendingUserMessageId
        
        // 第一步：立即取消协程任务
        aiResponseJob?.cancel()
        aiResponseJob = null
        
        // 第二步：乐观更新 - 立即在 UI 显示阻断消息（标记为 NORMAL，正常显示）
        val interruptedMessage = ChatMessage(
            id = messageId,
            text = "⏸️ Response interrupted by user",
            fromAssistant = true,
            timestamp = System.currentTimeMillis(),
            status = com.alvin.pulselink.domain.model.MessageStatus.INTERRUPTED  // 显示并持久化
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

        // 第三点五：将“中断提示”写入 Firestore，确保下次进入还能看到是哪次对话被中断
        viewModelScope.launch {
            try {
                val result = chatRepository.saveMessage(interruptedMessage)
                if (result.isSuccess) {
                    Log.d(TAG, "✅ Interrupted message saved to Firestore")
                } else {
                    Log.e(TAG, "❌ Failed to save interrupted message: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception while saving interrupted message", e)
            }
        }

        // 立即清理状态，避免后续逻辑误判
        pendingAiMessageId = null
        pendingUserMessageId = null
        
        // 第四步：异步标记用户消息的 stopRequested = true
        if (userMessageId != null) {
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
                } catch (e: Exception) {
                    Log.e(TAG, "Exception while marking stop request", e)
                }
            }
        } else {
            Log.d(TAG, "No userMessageId available (text interruption); skipping Firestore stopRequested update")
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

        if (!isNetworkAvailable()) {
            Log.w(TAG, "Network unavailable, aborting voice send")
            audioFile.delete()
            _uiState.update {
                it.copy(
                    isRecording = false,
                    recordingAmplitude = 0f,
                    recordedAudioFile = null,
                    sending = false,
                    error = "Network unavailable. Please check your connection and try again."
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
        
        // 2. 乐观更新：立即在 UI 显示临时音频消息 + thinking 状态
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
        _uiState.update { 
            it.copy(
                messages = currentMessages,
                sending = true,  // 立即显示 thinking 状态
                error = null
            ) 
        }
        
        Log.d(TAG, "Displayed temporary audio message + thinking state in UI, uploading in background...")
        
        // 3. 后台异步上传和发送
        aiResponseJob?.cancel() // 取消之前的任务
        aiResponseJob = viewModelScope.launch {
            try {
                // 预分配 AI 消息 ID（用于可能的阻断操作）
                val preAllocatedId = "ai_audio_${System.currentTimeMillis()}_${(0..999).random()}"
                pendingAiMessageId = preAllocatedId
                Log.d(TAG, "Pre-allocated AI message ID for voice: $preAllocatedId")
                
                // 先上传，不要立即显示sending状态
                val result = chatRepository.sendVoiceMessage(audioFile, duration, preAllocatedId)
                
                result.onSuccess { userMessageId ->
                    Log.d(TAG, "Voice message uploaded successfully with ID: $userMessageId")
                    // 保存用户消息 ID，用于可能的停止标记
                    pendingUserMessageId = userMessageId

                    // If user already interrupted this turn, immediately mark stopRequested and skip thinking.
                    if (interruptedAiMessageIds.contains(preAllocatedId)) {
                        Log.d(TAG, "Voice was interrupted before upload finished; marking stopRequested and skipping thinking")
                        viewModelScope.launch {
                            try {
                                chatRepository.updateMessage(userMessageId, mapOf("stopRequested" to true))
                                Log.d(TAG, "✅ stopRequested marked for voice message after late upload")
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to mark stopRequested after late upload", e)
                            }
                        }

                        // Ensure UI isn't stuck in sending
                        _uiState.update { it.copy(sending = false) }
                        return@onSuccess
                    }
                    
                    // 删除本地临时文件
                    audioFile.delete()
                    
                    // 不删除临时消息，让Firestore监听自然替换它
                    Log.d(TAG, "Voice upload completed, keeping thinking state")
                    
                    // 注意：此时 pendingAiMessageId 和 pendingUserMessageId 仍然有效
                    // 如果用户点击停止，会标记用户消息的 stopRequested = true
                }.onFailure { e ->
                    // 上传失败，清理状态
                    pendingAiMessageId = null
                    pendingUserMessageId = null
                    _uiState.update {
                        val updated = it.messages.toMutableList().apply {
                            removeAll { msg -> msg.id == tempAudioMessage.id }
                        }
                        it.copy(
                            messages = updated,
                            sending = false,
                            error = e.message ?: "Failed to upload audio."
                        )
                    }
                    throw e
                }
                
            } catch (e: CancellationException) {
                // 用户主动中断 / 协程取消：不当作错误
                Log.d(TAG, "Voice processing coroutine cancelled", e)
                _uiState.update { it.copy(sending = false) }
                return@launch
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
                
                // 停止之前的播放，并立即清除状态避免竞态条件
                if (_uiState.value.playingMessageId != null) {
                    Log.d(TAG, "Stopping previous playback")
                    audioPlayer.stop()
                    _uiState.update { it.copy(playingMessageId = null) }
                    delay(50) // 等待 observeAudioPlayback 处理完毕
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
        ttsManager.shutdown()
    }
}
