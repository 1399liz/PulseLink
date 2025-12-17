package com.alvin.pulselink.domain.repository

import com.alvin.pulselink.domain.model.ChatMessage
import kotlinx.coroutines.flow.Flow
import java.io.File

interface ChatRepository {
    /**
     * Get chat history for the current user
     */
    fun getChatHistory(): Flow<List<ChatMessage>>
    
    /**
     * Save a new chat message
     */
    suspend fun saveMessage(message: ChatMessage): Result<Unit>
    
    /**
     * Send a voice message: upload to Storage and write to Firestore
     * This will trigger the Cloud Function to process the audio
     * 
     * @param audioFile The audio file to upload
     * @param durationSeconds Duration of the audio in seconds
     * @param aiMessageId Pre-allocated AI message ID for interrupt handling
     * @n     * @return Result containing the user message ID
     */
    suspend fun sendVoiceMessage(audioFile: File, durationSeconds: Int, aiMessageId: String): Result<String>
    
    /**
     * Delete all chat history for the current user
     */
    suspend fun clearChatHistory(): Result<Unit>
    
    /**
     * Delete a specific message
     */
    suspend fun deleteMessage(messageId: String): Result<Unit>
    
    /**
     * Update an existing message
     */
    suspend fun updateMessage(messageId: String, updates: Map<String, Any>): Result<Unit>
}
