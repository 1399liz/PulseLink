package com.alvin.pulselink.domain.usecase

import android.util.Log
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * 调用 Firebase Cloud Functions 实现 AI 对话
 */
class ChatWithAIUseCase @Inject constructor(
    private val functions: FirebaseFunctions
) {
    
    companion object {
        private const val TAG = "ChatWithAIUseCase"
    }
    
    /**
     * 发送消息给 AI 并获取回复
     * 
     * @param message 用户消息
     * @param healthData 健康数据（可选），用于给 AI 提供上下文
     * @param consultationId 咨询 ID（可选），caregiver 咨询时使用
     * @param seniorProfileId 老人档案 ID（可选），用于 AI 访问老人的健康数据
     * @return AI 的回复文本
     */
    suspend operator fun invoke(
        message: String,
        healthData: String? = null,
        consultationId: String? = null,
        seniorProfileId: String? = null
    ): Result<String> {
        return try {
            Log.d(TAG, "=== ChatWithAI Start ===")
            Log.d(TAG, "Message: $message")
            Log.d(TAG, "Health Data: $healthData")
            
            // 构造请求数据
            val data = hashMapOf(
                "text" to message,
                "healthData" to (healthData ?: "No recent data")
            )
            
            // 如果是 caregiver 咨询，添加相关参数
            if (consultationId != null && seniorProfileId != null) {
                data["consultationId"] = consultationId
                data["seniorProfileId"] = seniorProfileId
                Log.d(TAG, "Caregiver consultation: $consultationId for senior: $seniorProfileId")
            }
            
            Log.d(TAG, "Request data: $data")
            
            // 调用云函数
            Log.d(TAG, "Calling cloud function: chatWithAI")
            val result = functions
                .getHttpsCallable("chatWithAI")
                .call(data)
                .await()
            
            Log.d(TAG, "Cloud function returned")
            
            // 解析响应
            val response = result.data as? Map<*, *>
            Log.d(TAG, "Response: $response")
            
            val success = response?.get("success") as? Boolean ?: false
            val reply = response?.get("reply") as? String
            
            Log.d(TAG, "Success: $success, Reply: $reply")
            
            if (success && reply != null) {
                Log.d(TAG, "=== ChatWithAI Success ===")
                Result.success(reply)
            } else {
                Log.e(TAG, "Invalid response - success: $success, reply: $reply")
                Result.failure(Exception("Invalid response from AI - success: $success, reply is null: ${reply == null}"))
            }
            
        } catch (e: CancellationException) {
            // Important: don't convert cancellation into a failure result.
            // Let callers treat user interruption as a normal flow.
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "=== ChatWithAI Failed ===", e)
            Log.e(TAG, "Exception type: ${e.javaClass.name}")
            Log.e(TAG, "Exception message: ${e.message}")
            Log.e(TAG, "Exception cause: ${e.cause}")
            Result.failure(e)
        }
    }
}
