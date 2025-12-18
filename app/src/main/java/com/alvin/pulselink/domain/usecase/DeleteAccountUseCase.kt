package com.alvin.pulselink.domain.usecase

import android.util.Log
import com.alvin.pulselink.domain.repository.AuthRepository
import javax.inject.Inject

/**
 * 删除账户用例
 */
class DeleteAccountUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    companion object {
        private const val TAG = "DeleteAccountUseCase"
    }
    
    suspend operator fun invoke(): Result<Unit> {
        Log.d(TAG, "DeleteAccountUseCase invoked")
        return authRepository.deleteAccount()
    }
}
