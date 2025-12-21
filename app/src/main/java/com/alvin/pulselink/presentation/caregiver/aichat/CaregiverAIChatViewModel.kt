package com.alvin.pulselink.presentation.caregiver.aichat

import android.util.Log
import android.util.Base64
import androidx.lifecycle.viewModelScope
import com.alvin.pulselink.data.speech.AudioRecorder
import com.alvin.pulselink.domain.model.ChatMessage
import com.alvin.pulselink.domain.repository.ChatRepository
import com.alvin.pulselink.domain.usecase.ChatWithAIUseCase
import com.alvin.pulselink.domain.usecase.VoiceToTextUseCase
import com.alvin.pulselink.presentation.common.base.BaseViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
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
import javax.inject.Inject

/**
 * Caregiver AI Chat ViewModel
 * 用于 caregiver 咨询关于老人的信息
 */
@HiltViewModel
class CaregiverAIChatViewModel @Inject constructor(
    private val chatWithAIUseCase: ChatWithAIUseCase,
    private val chatRepository: ChatRepository,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val voiceToTextUseCase: VoiceToTextUseCase,
    @ApplicationContext private val context: Context
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(CaregiverAIChatUiState())
    val uiState: StateFlow<CaregiverAIChatUiState> = _uiState.asStateFlow()

    private var aiResponseJob: Job? = null

    private val audioRecorder = AudioRecorder(context)
    private var amplitudeJob: Job? = null
    private var recordingStartTime = 0L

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
                
                val messages = snapshot?.documents?.mapNotNull { doc ->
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
                        
                        // 只显示 NORMAL 状态的消息
                        if (messageStatus != com.alvin.pulselink.domain.model.MessageStatus.NORMAL) {
                            return@mapNotNull null
                        }
                        
                        ChatMessage(
                            id = doc.id,
                            text = doc.getString("text") ?: "",
                            fromAssistant = doc.getBoolean("fromAssistant") ?: false,
                            timestamp = timestamp,
                            status = messageStatus,
                            userId = "" // consultationId 作为集合路径，不需要 userId
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing message", e)
                        null
                    }
                } ?: emptyList()
                
                trySend(messages)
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
        Log.d(TAG, "Caregiver recording released, transcribing...")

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

        _uiState.update { it.copy(isRecording = false, recordingAmplitude = 0f, sending = true, error = null) }

        aiResponseJob?.cancel()
        aiResponseJob = viewModelScope.launch {
            try {
                val base64Audio = Base64.encodeToString(audioFile.readBytes(), Base64.NO_WRAP)
                val transcription = voiceToTextUseCase(base64Audio)
                audioFile.delete()

                if (transcription.isSuccess) {
                    val text = (transcription.getOrNull() ?: "").trim()
                    if (text.isBlank()) {
                        _uiState.update { it.copy(sending = false, error = "Could not recognize speech") }
                        return@launch
                    }

                    // Use the existing message flow (saves to consultation + calls AI)
                    sendTextMessage(text)
                } else {
                    val err = transcription.exceptionOrNull()
                    _uiState.update { it.copy(sending = false, error = err?.message ?: "Voice transcription failed") }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(sending = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice transcription error", e)
                try { audioFile.delete() } catch (_: Exception) {}
                _uiState.update { it.copy(sending = false, error = e.message ?: "Voice transcription failed") }
            }
        }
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
                    Log.d(TAG, "AI reply received")

                    // 保存 AI 回复到 consultation
                    val aiReply = ChatMessage(
                        id = "",
                        text = reply,
                        fromAssistant = true,
                        timestamp = System.currentTimeMillis()
                    )

                    saveConsultationMessage(consultationId, aiReply)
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
        firestore
            .collection(COLLECTION_CHAT_HISTORY)
            .document("caregiver")
            .collection(consultationId)
            .add(mapOf(
                "text" to message.text,
                "fromAssistant" to message.fromAssistant,
                "timestamp" to message.timestamp,
                "status" to "normal"
            ))
            .await()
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

    override fun onCleared() {
        super.onCleared()
        aiResponseJob?.cancel()
        amplitudeJob?.cancel()
        audioRecorder.destroy()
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
    val error: String? = null
)
