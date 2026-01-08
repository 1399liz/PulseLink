package com.alvin.pulselink.presentation.senior.profile

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alvin.pulselink.data.local.LocalDataSource
import com.alvin.pulselink.domain.repository.SeniorProfileRepository
import com.alvin.pulselink.util.AvatarHelper
import com.google.firebase.storage.FirebaseStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val seniorProfileRepository: SeniorProfileRepository,
    private val localDataSource: LocalDataSource,
    private val storage: FirebaseStorage
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()
    
    companion object {
        private const val TAG = "EditProfileViewModel"
        private const val AVATAR_STORAGE_PATH = "avatars"
    }
    
    init {
        loadProfile()
    }
    
    private fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            
            try {
                val cachedUser = localDataSource.getUser()
                val seniorId = cachedUser?.first
                
                if (seniorId.isNullOrBlank()) {
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = "User not logged in"
                        )
                    }
                    return@launch
                }
                
                val profileResult = seniorProfileRepository.getProfileById(seniorId)
                
                if (profileResult.isFailure) {
                    val error = profileResult.exceptionOrNull()
                    Log.e(TAG, "Failed to load profile", error)
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            error = "Failed to load profile: ${error?.message}"
                        )
                    }
                    return@launch
                }
                
                val profile = profileResult.getOrNull()!!
                val avatarEmoji = if (profile.avatarType.isNotBlank()) {
                    AvatarHelper.getAvatarEmoji(profile.avatarType)
                } else {
                    AvatarHelper.getAvatarEmojiByAgeGender(profile.age, profile.gender)
                }
                
                _uiState.update { 
                    it.copy(
                        userName = profile.name,
                        age = profile.age,
                        gender = profile.gender,
                        avatarType = profile.avatarType,
                        avatarEmoji = avatarEmoji,
                        customAvatarUrl = profile.customAvatarUrl ?: "",
                        isLoading = false
                    )
                }
                
                Log.d(TAG, "Profile loaded: ${profile.name}, age=${profile.age}, gender=${profile.gender}")
                
            } catch (e: Exception) {
                Log.e(TAG, "Error loading profile", e)
                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        error = "Error: ${e.message}"
                    )
                }
            }
        }
    }
    
    fun updateName(name: String) {
        _uiState.update { it.copy(userName = name) }
    }
    
    fun updateAge(age: Int) {
        _uiState.update { it.copy(age = age) }
    }
    
    fun updateGender(gender: String) {
        _uiState.update { it.copy(gender = gender) }
    }
    
    fun selectAvatarType(avatarType: String) {
        val emoji = AvatarHelper.getAvatarEmoji(avatarType)
        _uiState.update { 
            it.copy(
                avatarType = avatarType,
                avatarEmoji = emoji,
                customAvatarUri = null,  // Clear custom avatar when selecting emoji
                showAvatarPicker = false
            )
        }
    }
    
    fun selectCustomAvatar(uri: Uri) {
        _uiState.update { 
            it.copy(
                customAvatarUri = uri,
                avatarType = "",  // Clear emoji avatar when selecting custom
                showAvatarPicker = false
            )
        }
    }
    
    fun toggleAvatarPicker() {
        _uiState.update { it.copy(showAvatarPicker = !it.showAvatarPicker) }
    }
    
    fun uploadCustomAvatar(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingAvatar = true, uploadProgress = 0f, error = null) }
            
            try {
                val cachedUser = localDataSource.getUser()
                val seniorId = cachedUser?.first
                
                if (seniorId.isNullOrBlank()) {
                    _uiState.update { 
                        it.copy(
                            isUploadingAvatar = false,
                            error = "User not logged in"
                        )
                    }
                    return@launch
                }
                
                val fileName = "avatar_${seniorId}_${System.currentTimeMillis()}.jpg"
                val storageRef = storage.reference
                    .child(AVATAR_STORAGE_PATH)
                    .child("senior")
                    .child(seniorId)
                    .child(fileName)
                
                val uploadTask = storageRef.putFile(uri)
                
                // Monitor upload progress
                uploadTask.addOnProgressListener { taskSnapshot ->
                    val progress = (100.0 * taskSnapshot.bytesTransferred / taskSnapshot.totalByteCount).toFloat() / 100f
                    _uiState.update { it.copy(uploadProgress = progress) }
                    Log.d(TAG, "Upload progress: ${(progress * 100).toInt()}%")
                }
                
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
    
    fun saveProfile(onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            
            try {
                // First upload custom avatar if selected
                val currentState = _uiState.value
                if (currentState.customAvatarUri != null && currentState.customAvatarUrl.isEmpty()) {
                    uploadCustomAvatar(currentState.customAvatarUri)
                    // Wait for upload to complete
                    while (_uiState.value.isUploadingAvatar) {
                        kotlinx.coroutines.delay(100)
                    }
                }
                
                val cachedUser = localDataSource.getUser()
                val seniorId = cachedUser?.first
                
                if (seniorId.isNullOrBlank()) {
                    _uiState.update { 
                        it.copy(
                            isSaving = false,
                            error = "User not logged in"
                        )
                    }
                    return@launch
                }
                
                // Get current profile
                val profileResult = seniorProfileRepository.getProfileById(seniorId)
                if (profileResult.isFailure) {
                    throw profileResult.exceptionOrNull() ?: Exception("Failed to load profile")
                }
                
                val profile = profileResult.getOrNull()!!
                
                // Update profile with new values
                val updatedProfile = profile.copy(
                    name = _uiState.value.userName,
                    age = _uiState.value.age,
                    gender = _uiState.value.gender,
                    avatarType = _uiState.value.avatarType,
                    customAvatarUrl = _uiState.value.customAvatarUrl.ifEmpty { null }
                )
                
                val updateResult = seniorProfileRepository.updateProfile(updatedProfile)
                
                if (updateResult.isFailure) {
                    throw updateResult.exceptionOrNull() ?: Exception("Failed to update profile")
                }
                
                // Update local cache
                localDataSource.saveUser(
                    id = seniorId,
                    username = _uiState.value.userName,
                    role = "senior"
                )
                
                Log.d(TAG, "Profile updated successfully")
                
                _uiState.update { it.copy(isSaving = false) }
                onSuccess()
                
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save profile", e)
                _uiState.update { 
                    it.copy(
                        isSaving = false,
                        error = "Failed to save profile: ${e.message}"
                    )
                }
            }
        }
    }
    
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
