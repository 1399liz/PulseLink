package com.alvin.pulselink.domain.model

data class ChatMessage(
    val id: String = "",
    val userId: String = "",
    val text: String = "",
    val fromAssistant: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    // 音频消息相关字段
    val type: MessageType = MessageType.TEXT,
    val audioGcsUri: String? = null,      // GCS URI for backend AI (gs://...)
    val audioDownloadUrl: String? = null,  // HTTPS URL for playback
    val duration: Int = 0,                  // Audio duration in seconds
    // 消息状态：用于阻断功能
    val status: MessageStatus = MessageStatus.NORMAL
)

enum class MessageType {
    TEXT,
    AUDIO
}

enum class MessageStatus {
    NORMAL,    // 正常消息
    BLOCKED,   // 已被用户阻断（不显示）
    INTERRUPTED // 用户主动中断（显示为占位提示）
}
