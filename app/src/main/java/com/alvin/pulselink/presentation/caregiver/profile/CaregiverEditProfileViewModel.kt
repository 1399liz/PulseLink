package com.alvin.pulselink.presentation.caregiver.profile

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alvin.pulselink.data.local.LocalDataSource
import com.alvin.pulselink.domain.repository.AuthRepository
import com.google.firebase.storage.FirebaseStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class CaregiverEditProfileUiState(
    val userName: String = "",
    val customAvatarUri: Uri? = null,  // 本地选择的头像URI
    val customAvatarUrl: String = "",   // Firebase Storage上的头像URL
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val uploadProgress: Float = 0f,
    val error: String? = null
)

@HiltViewModel
class CaregiverEditProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val localDataSource: LocalDataSource,
    private val storage: FirebaseStorage
) : ViewModel() {
    
    companion object {
        private const val TAG = "CaregiverEditProfileVM"
    }
    
    private val _uiState = MutableStateFlow(CaregiverEditProfileUiState())
    val uiState: StateFlow<CaregiverEditProfileUiState> = _uiState.asStateFlow()
    
    fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            
            try {
                // Get current user from AuthRepository (includes avatar URL)
                val currentUser = authRepository.getCurrentUser()
                val userName = currentUser?.name ?: ""
                val avatarUrl = currentUser?.customAvatarUrl ?: ""
                
                Log.d(TAG, "Loaded user name: $userName, avatar URL: $avatarUrl")
                
                _uiState.update {
                    it.copy(
                        userName = userName,
                        customAvatarUrl = avatarUrl,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load profile", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Failed to load profile: ${e.message}"
                    )
                }
            }
        }
    }
    
    fun updateUserName(newName: String) {
        _uiState.update { it.copy(userName = newName) }
    }
    
    fun selectCustomAvatar(uri: Uri) {
        _uiState.update { it.copy(customAvatarUri = uri) }
    }
    
    /**
     * 上传自定义头像到 Firebase Storage
     */
    fun uploadCustomAvatar(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingAvatar = true, uploadProgress = 0f, error = null) }
            
            try {
                val currentUser = authRepository.getCurrentUser()
                    ?: throw Exception("No user logged in")
                
                val caregiverId = currentUser.id
                val fileName = "avatar_${caregiverId}_${System.currentTimeMillis()}.jpg"
                val storageRef = storage.reference
                    .child("avatars")
                    .child("caregiver")
                    .child(caregiverId)
                    .child(fileName)
                
                Log.d(TAG, "Uploading avatar to: avatars/caregiver/$caregiverId/$fileName")
                
                // Upload with progress tracking
                val uploadTask = storageRef.putFile(uri)
                
                uploadTask.addOnProgressListener { taskSnapshot ->
                    val progress = taskSnapshot.bytesTransferred.toFloat() / taskSnapshot.totalByteCount.toFloat()
                    _uiState.update { it.copy(uploadProgress = progress) }
                    Log.d(TAG, "Upload progress: ${(progress * 100).toInt()}%")
                }
                
                // Wait for upload completion
                uploadTask.await()
                
                // Get download URL
                val downloadUrl = storageRef.downloadUrl.await().toString()
                Log.d(TAG, "Avatar uploaded successfully: $downloadUrl")
                
                _uiState.update {
                    it.copy(
                        customAvatarUrl = downloadUrl,
                        isUploadingAvatar = false,
                        uploadProgress = 1f
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to upload avatar", e)
                _uiState.update {
                    it.copy(
                        isUploadingAvatar = false,
                        uploadProgress = 0f,
                        error = "Failed to upload avatar: ${e.message}"
                    )
                }
            }
        }
    }
    
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
    
    fun saveProfile(onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            
            try {
                val currentState = _uiState.value
                
                // Check if avatar needs uploading first
                if (currentState.customAvatarUri != null && currentState.customAvatarUrl.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            error = "Please wait for avatar upload to complete"
                        )
                    }
                    return@launch
                }
                
                // Update name
                val nameResult = authRepository.updateUserName(currentState.userName)
                nameResult.onFailure { error ->
                    throw error
                }
                
                // Update avatar URL if changed
                if (currentState.customAvatarUrl.isNotEmpty()) {
                    val avatarResult = authRepository.updateAvatarUrl(currentState.customAvatarUrl)
                    avatarResult.onFailure { error ->
                        throw error
                    }
                }
                
                Log.d(TAG, "Profile saved successfully")
                _uiState.update { it.copy(isSaving = false) }
                onSuccess()
            } catch (e: Exception) {
                Log.e(TAG, "Error saving profile", e)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = "Error: ${e.message}"
                    )
                }
            }
        }
    }
}
