package com.alvin.pulselink.presentation.senior.profile

import android.net.Uri

data class EditProfileUiState(
    val userName: String = "",
    val age: Int = 0,
    val gender: String = "",
    val avatarType: String = "",
    val avatarEmoji: String = "🧓",
    val customAvatarUri: Uri? = null,  // 自定义头像 URI（本地选择）
    val customAvatarUrl: String = "",  // 自定义头像 URL（已上传到 Firebase）
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val uploadProgress: Float = 0f,
    val error: String? = null,
    val showAvatarPicker: Boolean = false
)
