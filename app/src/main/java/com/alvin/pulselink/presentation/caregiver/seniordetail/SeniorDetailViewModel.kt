package com.alvin.pulselink.presentation.caregiver.seniordetail

import androidx.lifecycle.viewModelScope
import com.alvin.pulselink.domain.repository.CaregiverRelationRepository
import com.alvin.pulselink.presentation.common.base.BaseViewModel
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Senior Detail ViewModel
 * 管理老人详情页面的总体状态和权限
 */
@HiltViewModel
class SeniorDetailViewModel @Inject constructor(
    private val caregiverRelationRepository: CaregiverRelationRepository,
    private val auth: FirebaseAuth
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(SeniorDetailUiState())
    val uiState: StateFlow<SeniorDetailUiState> = _uiState.asStateFlow()

    fun loadSeniorDetails(seniorId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(
                seniorId = seniorId,
                isLoading = true
            ) }
            
            // 加载权限信息
            val caregiverId = auth.currentUser?.uid ?: ""
            if (caregiverId.isNotEmpty()) {
                caregiverRelationRepository.getRelation(caregiverId, seniorId)
                    .onSuccess { relation ->
                        if (relation != null && relation.status == "active") {
                            _uiState.update { it.copy(
                                nickname = relation.nickname,  // 加载 nickname
                                permissions = SeniorDetailPermissions(
                                    canViewHealthData = relation.canViewHealthData,
                                    canViewReminders = relation.canViewReminders,
                                    canEditReminders = relation.canEditReminders
                                ),
                                isLoading = false
                            ) }
                        } else {
                            _uiState.update { it.copy(
                                permissions = SeniorDetailPermissions(
                                    canViewHealthData = false,
                                    canViewReminders = false,
                                    canEditReminders = false
                                ),
                                isLoading = false
                            ) }
                        }
                    }
                    .onFailure { error ->
                        _uiState.update { it.copy(
                            isLoading = false,
                            errorMessage = error.message
                        ) }
                    }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
}

/**
 * Senior Detail UI State
 */
data class SeniorDetailUiState(
    val seniorId: String = "",
    val nickname: String = "",  // 护理者对老人的称呼
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val permissions: SeniorDetailPermissions = SeniorDetailPermissions()
)

/**
 * 权限信息
 */
data class SeniorDetailPermissions(
    val canViewHealthData: Boolean = true,
    val canViewReminders: Boolean = true,
    val canEditReminders: Boolean = true
)
