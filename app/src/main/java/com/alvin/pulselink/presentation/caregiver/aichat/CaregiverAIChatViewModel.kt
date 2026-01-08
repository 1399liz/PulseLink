package com.alvin.pulselink.presentation.caregiver.aichat

import android.util.Log
import android.util.Base64
import androidx.lifecycle.viewModelScope
import com.alvin.pulselink.data.speech.AudioRecorderManager
import com.alvin.pulselink.domain.model.ChatMessage
import com.alvin.pulselink.domain.model.MessageType
import com.alvin.pulselink.domain.repository.ChatRepository
import com.alvin.pulselink.domain.usecase.ChatWithAIUseCase
import com.alvin.pulselink.domain.usecase.VoiceToTextUseCase
import com.alvin.pulselink.domain.repository.SeniorProfileRepository
import com.alvin.pulselink.domain.repository.AuthRepository
import com.alvin.pulselink.presentation.common.base.BaseViewModel
import com.alvin.pulselink.util.AvatarHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import android.content.Context
import java.io.File
import java.util.UUID
import javax.inject.Inject

/**
 * Caregiver AI Chat ViewModel
 * 用于 caregiver 咨询关于老人的信息
 */
@HiltViewModel
class CaregiverAIChatViewModel @Inject constructor(
    private val chatWithAIUseCase: ChatWithAIUseCase,
    private val chatRepository: ChatRepository,
    private val seniorProfileRepository: SeniorProfileRepository,
    private val authRepository: AuthRepository,
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val auth: FirebaseAuth,
    private val voiceToTextUseCase: VoiceToTextUseCase,
    private val audioRecorderManager: AudioRecorderManager,
    @ApplicationContext private val context: Context
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(CaregiverAIChatUiState())
    val uiState: StateFlow<CaregiverAIChatUiState> = _uiState.asStateFlow()

    private var aiResponseJob: Job? = null

    // private val audioRecorder = AudioRecorder(context) // Removed in favor of AudioRecorderManager
    // But AudioRecorderManager doesn't expose getMaxAmplitude directly in the interface I saw?
    // Wait, I need to check AudioRecorderManager again.
    // It has startRecording, stopRecording. It does NOT have getMaxAmplitude.
    // So I might need to keep AudioRecorder for amplitude or update AudioRecorderManager.
    // However, AssistantViewModel uses AudioRecorder (not Manager) for amplitude?
    // Let's check AssistantViewModel again.
    // private val audioRecorder = com.alvin.pulselink.data.speech.AudioRecorder(context)
    // It uses AudioRecorder directly!
    
    // So I should stick with AudioRecorder for now to avoid breaking changes, 
    // but I will implement the upload logic.
    
    private val audioRecorder = com.alvin.pulselink.data.speech.AudioRecorder(context)
    private val audioPlayer = com.alvin.pulselink.data.speech.AudioPlayer(context)
    private var amplitudeJob: Job? = null
    private var recordingStartTime = 0L

    init {
        observeAudioPlayback()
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

    companion object {
        private const val TAG = "CaregiverAIChatVM"
        private const val COLLECTION_CHAT_HISTORY = "chat_history"
        private const val COLLECTION_SENIOR_PROFILES = "senior_profiles"
    }

    /**
     * 初始化：加载 caregiver 咨询历史
     * @param seniorProfileId 老人档案 ID (SNR-xxx 格式)
     */
    fun initialize(seniorProfileId: String) {
        viewModelScope.launch {
            try {
                val caregiverId = auth.currentUser?.uid
                if (caregiverId == null) {
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = "Not authenticated"
                        ) 
                    }
                    return@launch
                }
                
                val consultationId = "${caregiverId}_${seniorProfileId}"
                _uiState.update { 
                    it.copy(
                        seniorProfileId = seniorProfileId,
                        consultationId = consultationId,
                        isLoading = true
                    ) 
                }
                
                Log.d(TAG, "Initializing consultation: $consultationId")
                
                // 加载老人的头像信息
                loadSeniorAvatar(seniorProfileId)
                
                // 加载Caregiver自己的头像
                loadCaregiverAvatar()
                
                // 加载咨询历史
                getConsultationHistory(consultationId).collect { messages ->
                    _uiState.update { 
                        it.copy(
                            messages = messages,
                            isLoading = false
                        ) 
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error initializing consultation", e)
                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        error = e.message ?: "Failed to load consultation history"
                    ) 
                }
            }
        }
    }

    /**
     * 加载老人头像
     */
    private suspend fun loadSeniorAvatar(seniorProfileId: String) {
        try {
            val profileResult = seniorProfileRepository.getProfileById(seniorProfileId)
            profileResult.onSuccess { profile ->
                val avatarEmoji = if (profile.avatarType.isNotBlank()) {
                    AvatarHelper.getAvatarEmoji(profile.avatarType)
                } else {
                    AvatarHelper.getAvatarEmojiByAgeGender(profile.age, profile.gender)
                }
                _uiState.update {
                    it.copy(
                        seniorAvatarUrl = profile.customAvatarUrl,
                        seniorAvatarEmoji = avatarEmoji
                    )
                }
                Log.d(TAG, "Loaded senior avatar - emoji: $avatarEmoji, url: ${profile.customAvatarUrl}")
            }.onFailure { e ->
                Log.w(TAG, "Failed to load senior avatar: ${e.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading senior avatar", e)
        }
    }

    /**
     * 加载Caregiver自己的头像
     */
    private suspend fun loadCaregiverAvatar() {
        try {
            val currentUser = authRepository.getCurrentUser()
            currentUser?.let { user ->
                _uiState.update {
                    it.copy(caregiverAvatarUrl = user.customAvatarUrl)
                }
                Log.d(TAG, "Loaded caregiver avatar: ${user.customAvatarUrl}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading caregiver avatar", e)
        }
    }

    /**
     * 获取咨询历史
     */
    private fun getConsultationHistory(consultationId: String) = callbackFlow {
        val listener = firestore
            .collection(COLLECTION_CHAT_HISTORY)
            .document("caregiver")
            .collection(consultationId)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error listening to chat history", error)
                    close(error)
                    return@addSnapshotListener
                }
                
                val allMessages = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        // 解析timestamp
                        val timestamp = try {
                            doc.getLong("timestamp") ?: System.currentTimeMillis()
                        } catch (e: Exception) {
                            doc.getTimestamp("timestamp")?.toDate()?.time ?: System.currentTimeMillis()
                        }
                        
                        // 解析消息状态
                        val statusString = doc.getString("status") ?: "normal"
                        val messageStatus = when (statusString) {
                            "blocked" -> com.alvin.pulselink.domain.model.MessageStatus.BLOCKED
                            "interrupted" -> com.alvin.pulselink.domain.model.MessageStatus.INTERRUPTED
                            else -> com.alvin.pulselink.domain.model.MessageStatus.NORMAL
                        }
                        
                        // 解析消息类型
                        val typeString = doc.getString("type") ?: "text"
                        val messageType = when (typeString) {
                            "audio" -> MessageType.AUDIO
                            else -> MessageType.TEXT
                        }

                        ChatMessage(
                            id = doc.id,
                            text = doc.getString("text") ?: "",
                            fromAssistant = doc.getBoolean("fromAssistant") ?: false,
                            timestamp = timestamp,
                            status = messageStatus,
                            type = messageType,
                            audioGcsUri = doc.getString("audioGcsUri"),
                            audioDownloadUrl = doc.getString("audioDownloadUrl"),
                            duration = (doc.getLong("duration") ?: 0L).toInt(),
                            userId = "" // consultationId 作为集合路径，不需要 userId
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing message", e)
                        null
                    }
                } ?: emptyList()
                
                Log.d(TAG, "========== Caregiver Chat History Update ==========")
                Log.d(TAG, "Received ${allMessages.size} messages from Firestore")
                
                // 过滤掉 BLOCKED 状态和临时消息
                val messages = allMessages.filter { msg ->
                    if (msg.status == com.alvin.pulselink.domain.model.MessageStatus.BLOCKED) {
                        Log.d(TAG, "Filtering out BLOCKED message: ${msg.id}")
                        false
                    } else if (msg.id.startsWith("temp_")) {
                        Log.d(TAG, "Filtering out temporary message: ${msg.id}")
                        false
                    } else {
                        true
                    }
                }
                
                Log.d(TAG, "After filtering: ${messages.size} NORMAL messages")
                
                // 检查是否有新的 AI 回复
                val newAiMessage = messages.lastOrNull()
                val shouldStopSending = if (newAiMessage?.fromAssistant == true && _uiState.value.sending) {
                    Log.d(TAG, "✅ AI reply received (ID: ${newAiMessage.id}), clearing sending state")
                    true
                } else {
                    false
                }
                
                Log.d(TAG, "📥 Updating UI with ${messages.size} messages, sending=$shouldStopSending")
                
                trySend(messages)
                
                // 如果收到 AI 回复，关闭 sending 状态
                if (shouldStopSending) {
                    _uiState.update { it.copy(sending = false) }
                }
                
                Log.d(TAG, "====================================================")
            }
        
        awaitClose { listener.remove() }
    }

    /**
     * 发送预设问题
     */
    fun sendQuickQuestion(question: String) {
        sendTextMessage(question)
    }

    fun onMicPressed() {
        if (_uiState.value.sending) return

        Log.d(TAG, "Starting caregiver voice recording...")
        try {
            audioRecorder.startRecording()
            recordingStartTime = System.currentTimeMillis()

            _uiState.update {
                it.copy(
                    isRecording = true,
                    recordingAmplitude = 0f,
                    error = null
                )
            }

            amplitudeJob?.cancel()
            amplitudeJob = viewModelScope.launch {
                while (isActive) {
                    val maxAmp = audioRecorder.getMaxAmplitude()
                    val normalized = (maxAmp / 32767f).coerceIn(0f, 1f)
                    _uiState.update { it.copy(recordingAmplitude = normalized) }
                    delay(100)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start caregiver recording", e)
            _uiState.update {
                it.copy(
                    isRecording = false,
                    recordingAmplitude = 0f,
                    error = e.message ?: "Failed to start recording"
                )
            }
        }
    }

    fun onMicCancelled() {
        if (!_uiState.value.isRecording) return
        Log.d(TAG, "Caregiver recording cancelled")

        amplitudeJob?.cancel()
        amplitudeJob = null
        audioRecorder.cancelRecording()

        _uiState.update {
            it.copy(
                isRecording = false,
                recordingAmplitude = 0f
            )
        }
    }

    fun onMicReleased() {
        if (!_uiState.value.isRecording) return
        Log.d(TAG, "Caregiver recording released, processing...")

        val duration = System.currentTimeMillis() - recordingStartTime
        if (duration < 1200) {
            Log.d(TAG, "Recording too short (${duration}ms), cancelling")
            onMicCancelled()
            _uiState.update { it.copy(error = "Speaking time is too short, please hold and speak longer") }
            return
        }

        amplitudeJob?.cancel()
        amplitudeJob = null

        val audioFile = audioRecorder.stopRecording()
        if (audioFile == null) {
            _uiState.update {
                it.copy(
                    isRecording = false,
                    recordingAmplitude = 0f,
                    error = "Recording failed"
                )
            }
            return
        }

        // 立即更新UI状态
        _uiState.update { 
            it.copy(
                isRecording = false,
                recordingAmplitude = 0f
            ) 
        }
        
        // 1. 计算音频时长
        val audioDuration = getAudioDuration(audioFile)
        Log.d(TAG, "Audio duration: ${audioDuration}s")
        
        // 2. 乐观更新：立即在 UI 显示临时音频消息 + thinking 状态
        val tempAudioMessage = ChatMessage(
            id = "temp_audio_${System.currentTimeMillis()}",
            text = "",
            fromAssistant = false,
            type = MessageType.AUDIO,
            audioGcsUri = null,
            audioDownloadUrl = audioFile.absolutePath, // 临时使用本地路径
            duration = audioDuration,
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
        aiResponseJob?.cancel()
        aiResponseJob = viewModelScope.launch {
            try {
                // Upload and send voice message
                sendVoiceMessage(audioFile, audioDuration)
                audioFile.delete()
                Log.d(TAG, "Voice upload completed, keeping thinking state")
                // 不删除临时消息，让Firestore监听自然替换它
            } catch (e: CancellationException) {
                _uiState.update { it.copy(sending = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice message error", e)
                try { audioFile.delete() } catch (_: Exception) {}
                // 删除临时消息
                val updatedMessages = _uiState.value.messages.toMutableList().apply {
                    removeAll { it.id == tempAudioMessage.id }
                }
                _uiState.update { 
                    it.copy(
                        messages = updatedMessages,
                        sending = false, 
                        error = e.message ?: "Failed to send voice message"
                    ) 
                }
            }
        }
    }

    private suspend fun sendVoiceMessage(audioFile: File, duration: Int) {
        val consultationId = _uiState.value.consultationId
        if (consultationId.isEmpty()) return

        val fileName = "${UUID.randomUUID()}.m4a"
        val storageRef = storage.reference
            .child("voice_messages")
            .child("caregiver")
            .child(consultationId)
            .child(fileName)

        Log.d(TAG, "Uploading voice message to: ${storageRef.path}")
        
        // Upload
        storageRef.putFile(android.net.Uri.fromFile(audioFile)).await()
        val downloadUrl = storageRef.downloadUrl.await().toString()
        // 去掉路径前导斜杠，避免双斜杠
        val path = storageRef.path.trimStart('/')
        val gcsUri = "gs://${storageRef.bucket}/$path"

        Log.d(TAG, "Upload complete. GCS: $gcsUri")
        Log.d(TAG, "Download URL: $downloadUrl")

        // Save to Firestore
        val message = ChatMessage(
            id = "",
            text = "",
            fromAssistant = false,
            type = MessageType.AUDIO,
            audioGcsUri = gcsUri,
            audioDownloadUrl = downloadUrl,
            duration = duration,
            timestamp = System.currentTimeMillis()
        )
        
        saveConsultationMessage(consultationId, message)
    }

    /**
     * 发送文本消息
     */
    fun sendTextMessage(text: String) {
        if (text.isBlank()) return
        
        val consultationId = _uiState.value.consultationId
        val seniorProfileId = _uiState.value.seniorProfileId
        
        if (consultationId.isEmpty() || seniorProfileId.isEmpty()) {
            showError("Consultation not initialized")
            return
        }

        // 取消之前的 AI 请求
        aiResponseJob?.cancel()

        // 乐观更新：立即显示用户消息
        val tempUserMessage = ChatMessage(
            id = "temp_${System.currentTimeMillis()}",
            text = text,
            fromAssistant = false,
            timestamp = System.currentTimeMillis()
        )

        val currentMessages = _uiState.value.messages.toMutableList()
        currentMessages.add(tempUserMessage)
        _uiState.update {
            it.copy(
                messages = currentMessages,
                inputText = "",
                sending = true,
                error = null
            )
        }

        aiResponseJob = viewModelScope.launch {
            try {
                // 保存用户消息到 Firestore（使用 consultation 路径）
                saveConsultationMessage(consultationId, tempUserMessage.copy(id = ""))

                Log.d(TAG, "User message saved to consultation: $consultationId")

                // 等待一小段时间确保写入完成
                kotlinx.coroutines.delay(300)

                // 调用 AI，传递 seniorProfileId 让 Cloud Function 访问老人的健康数据
                Log.d(TAG, "Calling AI for senior profile: $seniorProfileId")
                val aiResult = chatWithAIUseCase(
                    message = text,
                    healthData = null,
                    consultationId = consultationId,
                    seniorProfileId = seniorProfileId
                )

                if (aiResult.isSuccess) {
                    val reply = aiResult.getOrNull() ?: "Sorry, I couldn't process that."
                    Log.d(TAG, "AI reply received: ${reply.take(50)}...")

                    // ✅ Cloud Function 已经保存了 AI 回复，这里不需要再保存
                    // Firestore 监听器会自动更新 UI
                    _uiState.update { it.copy(sending = false) }
                } else {
                    val error = aiResult.exceptionOrNull()
                    Log.e(TAG, "AI call failed", error)
                    _uiState.update {
                        it.copy(
                            sending = false,
                            error = error?.message ?: "Failed to get AI response"
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sending message", e)
                _uiState.update {
                    val updated = it.messages.toMutableList().apply {
                        removeAll { msg -> msg.id == tempUserMessage.id }
                    }
                    it.copy(
                        messages = updated,
                        sending = false,
                        error = e.message ?: "Failed to send message"
                    )
                }
            }
        }
    }

    /**
     * 保存消息到咨询集合
     */
    private suspend fun saveConsultationMessage(consultationId: String, message: ChatMessage) {
        val data = hashMapOf<String, Any>(
            "text" to message.text,
            "fromAssistant" to message.fromAssistant,
            "timestamp" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
            "status" to "normal",
            "type" to (if (message.type == MessageType.AUDIO) "audio" else "text")
        )
        
        if (message.type == MessageType.AUDIO) {
            data["audioGcsUri"] = message.audioGcsUri ?: ""
            data["audioDownloadUrl"] = message.audioDownloadUrl ?: ""
            data["duration"] = message.duration
        }

        val docRef = firestore
            .collection(COLLECTION_CHAT_HISTORY)
            .document("caregiver")
            .collection(consultationId)
            .add(data)
            .await()
        
        Log.d(TAG, "Message saved with ID: ${docRef.id}, GCS: ${message.audioGcsUri}")
    }

    /**
     * 更新输入框文本
     */
    fun updateInputText(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    /**
     * 清除错误
     */
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun playAudioMessage(messageId: String, downloadUrl: String) {
        viewModelScope.launch {
            try {
                if (downloadUrl.isBlank()) return@launch
                
                if (_uiState.value.playingMessageId != null) {
                    audioPlayer.stop()
                    _uiState.update { it.copy(playingMessageId = null) }
                    delay(50) // 等待 observeAudioPlayback 处理完毕
                }
                
                _uiState.update { it.copy(playingMessageId = messageId) }
                audioPlayer.playUrl(downloadUrl)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to play audio", e)
                _uiState.update { it.copy(playingMessageId = null, error = "Failed to play audio") }
            }
        }
    }

    fun stopAudioPlayback() {
        audioPlayer.stop()
        _uiState.update { it.copy(playingMessageId = null) }
    }

    private fun getAudioDuration(file: File): Int {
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

    override fun onCleared() {
        super.onCleared()
        aiResponseJob?.cancel()
        amplitudeJob?.cancel()
        audioRecorder.destroy()
        audioPlayer.destroy()
    }
}

/**
 * UI State
 */
data class CaregiverAIChatUiState(
    val seniorProfileId: String = "",      // SNR-xxx 格式
    val consultationId: String = "",       // {caregiverId}_{seniorProfileId}
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val sending: Boolean = false,
    val isRecording: Boolean = false,
    val recordingAmplitude: Float = 0f,
    val isLoading: Boolean = false,
    val error: String? = null,
    val playingMessageId: String? = null,
    val seniorAvatarUrl: String? = null,   // 老人自定义头像
    val seniorAvatarEmoji: String = "👵",  // 老人emoji头像
    val caregiverAvatarUrl: String? = null // Caregiver自定义头像
)
