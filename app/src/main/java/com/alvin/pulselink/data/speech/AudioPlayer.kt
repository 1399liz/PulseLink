package com.alvin.pulselink.data.speech

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Audio Player for voice message playback
 * 用于回放语音消息
 */
class AudioPlayer(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    
    private val _currentPosition = MutableStateFlow(0)
    val currentPosition: StateFlow<Int> = _currentPosition.asStateFlow()
    
    companion object {
        private const val TAG = "AudioPlayer"
    }
    
    /**
     * 播放本地文件
     */
    fun playLocal(file: File) {
        try {
            stop()
            
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    _isPlaying.value = false
                    _currentPosition.value = 0
                }
                start()
            }
            
            _isPlaying.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play local file", e)
            _isPlaying.value = false
        }
    }
    
    /**
     * 播放网络URL
     */
    fun playUrl(url: String) {
        try {
            stop()
            
            // 请求音频焦点
            val focusGranted = requestAudioFocus()
            if (!focusGranted) {
                Log.e(TAG, "Failed to gain audio focus")
                _isPlaying.value = false
                return
            }
            
            // 避免被录音/语音识别留下的“通讯模式”影响
            try {
                audioManager.mode = AudioManager.MODE_NORMAL
            } catch (e: Exception) {
                Log.e(TAG, "Failed to set audio mode", e)
            }
            
            Log.d(TAG, "Preparing audio playback")
            
            mediaPlayer = MediaPlayer().apply {
                // 设置音频属性为媒体播放
                setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                
                setDataSource(url)
                
                setOnPreparedListener {
                    try {
                        setVolume(1.0f, 1.0f)
                        
                        start()
                        _isPlaying.value = true
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to start playback", e)
                        _isPlaying.value = false
                    }
                }
                setOnCompletionListener {
                    _isPlaying.value = false
                    _currentPosition.value = 0
                }
                setOnErrorListener { mp, what, extra ->
                    Log.e(TAG, "MediaPlayer error: what=$what, extra=$extra")
                    _isPlaying.value = false
                    true
                }

                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play URL", e)
            _isPlaying.value = false
        }
    }
    
    /**
     * 停止播放
     */
    fun stop() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            _isPlaying.value = false
            _currentPosition.value = 0
            
            // 释放音频焦点
            abandonAudioFocus()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop", e)
        } finally {
            mediaPlayer = null
        }
    }
    
    /**
     * 请求音频焦点
     */
    private fun requestAudioFocus(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        android.media.AudioAttributes.Builder()
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    .build()
                
                audioFocusRequest = focusRequest
                val result = audioManager.requestAudioFocus(focusRequest)
                result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                val result = audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
                result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to request audio focus", e)
            false
        }
    }
    
    /**
     * 释放音频焦点
     */
    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let {
                    audioManager.abandonAudioFocusRequest(it)
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to abandon audio focus", e)
        }
    }
    
    /**
     * 暂停播放
     */
    fun pause() {
        try {
            mediaPlayer?.pause()
            _isPlaying.value = false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to pause", e)
        }
    }
    
    /**
     * 继续播放
     */
    fun resume() {
        try {
            mediaPlayer?.start()
            _isPlaying.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume", e)
        }
    }
    
    /**
     * 获取音频时长（毫秒）
     */
    fun getDuration(): Int {
        return try {
            mediaPlayer?.duration ?: 0
        } catch (e: Exception) {
            0
        }
    }
    
    /**
     * 清理资源
     */
    fun destroy() {
        stop()
    }
}
