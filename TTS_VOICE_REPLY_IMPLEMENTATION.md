# TTS Voice Reply Implementation Guide

## Overview
Implemented Text-to-Speech (TTS) functionality for AI replies in the Senior voice assistant interface. When enabled, AI text responses are automatically read aloud to the user.

## Implementation Details

### 1. TextToSpeechManager (`data/speech/TextToSpeechManager.kt`)
- **Purpose**: Wrapper for Android TextToSpeech API
- **Features**:
  - Automatic language detection (Chinese/English)
  - Speech rate optimized for elderly users (0.9x)
  - State tracking via `isSpeaking: StateFlow<Boolean>`
  - Utterance progress listener for real-time state updates
- **Key Methods**:
  - `speak(text: String): Boolean` - Speak the given text
  - `stop()` - Stop current speech
  - `isReady(): Boolean` - Check initialization status
  - `shutdown()` - Release resources

### 2. LocalDataSource Updates (`data/local/LocalDataSource.kt`)
- Added TTS preference storage using DataStore
- **New Methods**:
  - `setTTSEnabled(enabled: Boolean)` - Save TTS state
  - `getTTSEnabled(): Boolean` - Load TTS state (default: false)

### 3. AssistantUiState (`presentation/senior/voice/AssistantUiState.kt`)
- Added `ttsEnabled: Boolean` field to track TTS toggle state

### 4. AssistantViewModel (`presentation/senior/voice/AssistantViewModel.kt`)
- **Initialization**:
  - Created `ttsManager` instance
  - Added `loadTTSPreference()` in init block
  - Added `lastProcessedAiMessageId` to prevent duplicate TTS
- **TTS Integration**:
  - Modified `loadChatHistory()` to trigger TTS when new AI messages arrive
  - Only speaks TEXT messages (not AUDIO messages)
  - Checks `ttsEnabled` state before speaking
  - Tracks message IDs to avoid re-speaking old messages
- **New Methods**:
  - `toggleTTS()` - Toggle TTS on/off and persist state
  - `loadTTSPreference()` - Load saved TTS preference
- **Cleanup**: Added `ttsManager.shutdown()` in `onCleared()`

### 5. VoiceAssistantScreen (`presentation/senior/voice/VoiceAssistantScreen.kt`)
- **UI Changes**:
  - Added TTS toggle IconButton in TopAppBar actions (top-right corner)
  - Shows VolumeUp icon when enabled, VolumeOff when disabled
  - White icon color matching the theme
- **Imports**: Added `Icons.Default.VolumeUp` and `Icons.Default.VolumeOff`

## User Experience

### How It Works
1. User sends a message (text or voice)
2. AI processes and replies with text
3. If TTS is enabled:
   - Text is automatically spoken using Android TTS
   - Language is auto-detected (Chinese/English)
   - Speech rate is slower for better comprehension
4. User can toggle TTS on/off via the speaker icon in top-right corner

### UI Elements
- **Speaker Icon (Top-Right)**:
  - 🔊 VolumeUp: TTS enabled (white)
  - 🔇 VolumeOff: TTS disabled (white)
  - Tap to toggle

### State Persistence
- TTS preference is saved to DataStore
- Persists across app restarts
- Default state: disabled (false)

## Technical Notes

### Language Support
- Primary: Simplified Chinese (Locale.SIMPLIFIED_CHINESE)
- Fallback: English (Locale.US)
- Auto-detection based on character set

### Performance Considerations
- TTS initialization is asynchronous (handled in TextToSpeechManager)
- Only TEXT messages are spoken (not AUDIO messages)
- Duplicate message detection prevents re-speaking
- State tracking via StateFlow for reactive UI

### Audio Focus
- TTS does not explicitly request audio focus (handled by Android TTS)
- Compatible with existing AudioPlayer (voice message playback)
- User can stop TTS by toggling it off

### Accessibility
- TTS designed for elderly users (slower speech rate: 0.9x)
- Clear visual indicators (speaker icons)
- Simple toggle interaction

## Testing Checklist
- [ ] TTS speaks AI text replies when enabled
- [ ] TTS icon reflects current state (on/off)
- [ ] Toggle persists across app restarts
- [ ] Chinese text is spoken correctly
- [ ] English text is spoken correctly
- [ ] TTS stops when toggled off mid-speech
- [ ] TTS does not speak audio messages
- [ ] TTS does not re-speak old messages on screen rotation
- [ ] Compatible with voice message playback
- [ ] Works on different Android versions

## Files Modified
1. `app/src/main/java/com/alvin/pulselink/data/speech/TextToSpeechManager.kt` (NEW)
2. `app/src/main/java/com/alvin/pulselink/data/local/LocalDataSource.kt`
3. `app/src/main/java/com/alvin/pulselink/presentation/senior/voice/AssistantUiState.kt`
4. `app/src/main/java/com/alvin/pulselink/presentation/senior/voice/AssistantViewModel.kt`
5. `app/src/main/java/com/alvin/pulselink/presentation/senior/voice/VoiceAssistantScreen.kt`

## Next Steps (Optional Enhancements)
1. Add TTS speed/pitch controls in settings
2. Add voice selection (male/female, different accents)
3. Add haptic feedback when toggling TTS
4. Add visual indicator when TTS is speaking (animated icon)
5. Add option to interrupt TTS by speaking/sending new message
6. Analytics tracking for TTS usage patterns
