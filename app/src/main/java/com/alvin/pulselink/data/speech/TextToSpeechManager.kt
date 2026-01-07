package com.alvin.pulselink.data.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Text-to-Speech Manager for voice reply
 * 用于AI回复的语音播报
 */
class TextToSpeechManager(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    
    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()
    
    companion object {
        private const val TAG = "TextToSpeechManager"
        private const val UTTERANCE_ID = "pulselink_tts"
    }
    
    init {
        initializeTTS()
    }
    
    private fun initializeTTS() {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // Set audio attributes to use MEDIA stream (follows media volume)
                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
                
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                    tts?.setAudioAttributes(audioAttributes)
                }
                
                // Set language to Chinese (Simplified) first, fallback to English
                val chineseResult = tts?.setLanguage(Locale.SIMPLIFIED_CHINESE)
                
                if (chineseResult == TextToSpeech.LANG_MISSING_DATA || 
                    chineseResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    Log.w(TAG, "Chinese language not supported, trying English")
                    val englishResult = tts?.setLanguage(Locale.US)
                    
                    if (englishResult == TextToSpeech.LANG_MISSING_DATA || 
                        englishResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.e(TAG, "No supported language found for TTS")
                        isInitialized = false
                        return@TextToSpeech
                    }
                }
                
                // Set speech rate (slightly slower for elderly users)
                tts?.setSpeechRate(0.9f)
                
                // Set pitch (normal)
                tts?.setPitch(1.0f)
                
                // Set up utterance listener to track speaking state
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        Log.d(TAG, "TTS started")
                        _isSpeaking.value = true
                    }
                    
                    override fun onDone(utteranceId: String?) {
                        Log.d(TAG, "TTS completed")
                        _isSpeaking.value = false
                    }
                    
                    override fun onError(utteranceId: String?) {
                        Log.e(TAG, "TTS error occurred")
                        _isSpeaking.value = false
                    }
                })
                
                isInitialized = true
                Log.d(TAG, "TTS initialized successfully")
            } else {
                Log.e(TAG, "TTS initialization failed with status: $status")
                isInitialized = false
            }
        }
    }
    
    /**
     * Speak the given text
     * @param text Text to speak
     * @return true if speech started successfully, false otherwise
     */
    fun speak(text: String): Boolean {
        if (!isInitialized) {
            Log.w(TAG, "TTS not initialized, cannot speak")
            return false
        }
        
        if (text.isBlank()) {
            Log.w(TAG, "Empty text, skipping TTS")
            return false
        }
        
        try {
            // Stop current speech if any
            stop()
            
            // Detect language and set accordingly
            val hasChineseChars = text.any { it.toString().matches(Regex("[\\u4e00-\\u9fa5]")) }
            if (hasChineseChars) {
                tts?.language = Locale.SIMPLIFIED_CHINESE
            } else {
                tts?.language = Locale.US
            }
            
            Log.d(TAG, "Speaking text (${if (hasChineseChars) "Chinese" else "English"}): ${text.take(50)}...")
            
            val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
            return result == TextToSpeech.SUCCESS
        } catch (e: Exception) {
            Log.e(TAG, "Failed to speak", e)
            _isSpeaking.value = false
            return false
        }
    }
    
    /**
     * Stop current speech
     */
    fun stop() {
        try {
            if (_isSpeaking.value) {
                tts?.stop()
                _isSpeaking.value = false
                Log.d(TAG, "TTS stopped")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop TTS", e)
        }
    }
    
    /**
     * Check if TTS is initialized and ready
     */
    fun isReady(): Boolean = isInitialized
    
    /**
     * Release TTS resources
     */
    fun shutdown() {
        try {
            stop()
            tts?.shutdown()
            tts = null
            isInitialized = false
            Log.d(TAG, "TTS shutdown")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to shutdown TTS", e)
        }
    }
}
