# PulseLink 🏥

English | [简体中文](README_CN.md)

A comprehensive health monitoring and medication management application for senior care, built with Jetpack Compose and modern Android development practices.

## 📱 Overview

PulseLink is designed to help seniors and their caregivers manage health data, medication reminders, and monitor vital signs. The app provides an intuitive interface for tracking blood pressure, heart rate, and maintaining medication schedules.

## ✨ Features

### 👤 User Management
- **Dual Login System**: Separate login flows for seniors and caregivers
- **Role-based Access**: Tailored experiences based on user role
- **Profile Management**: Personalized user profiles with custom avatars and health summaries
- **Custom Avatars**: Upload and display custom profile pictures with emoji fallback
- **Profile Editing**: Update name, age, gender, and avatar for both seniors and caregivers
- **Auto Login**: Automatic login for returning users with secure session management
- **Login History**: Track and display user login history with timestamps
- **Account Deletion**: Self-service account deletion with confirmation dialog

### 🩺 Health Monitoring
- **Blood Pressure Tracking**: Record and monitor systolic/diastolic readings
- **Heart Rate Monitoring**: Track heart rate measurements
- **Health History**: View historical health records with color-coded status indicators
- **Data Visualization**: Easy-to-read health summary cards

### 💊 Medication Management
- **Smart Reminders**: Timely medication notifications
- **Reminder History**: View today's medication schedule with status tracking
- **Take/Miss Tracking**: Record medication adherence
- **Medication Details**: Dosage, timing, and medication name tracking

### 👥 Senior Account Management
- **Create Senior Account**: Creating a senior auto-links the creator; shows a success snackbar and returns to the caregiver home for viewing linked seniors
- **Manage Seniors (Created List)**: Displays only the seniors that you created (`creatorId`)
- **Link Senior Account**: Link an existing senior by ID; prevents duplicate links and stores multiple caregivers via `caregiverIds`
- **Copy Senior ID**: One-click copy button next to the ID in the created seniors list
- **Delete Senior**: Remove senior accounts with proper cleanup of related data

### 🤖 AI Voice Assistant
- **Conversational Interface**: Chat-based interaction for health queries and emotional support
- **Voice Input Support**: Speak to ask questions with real-time transcription
- **Voice Output (TTS)**: AI responses read aloud using Text-to-Speech
- **Audio Processing**: Support for audio-to-text and text-to-audio conversion
- **Health Guidance**: Get answers about health, medication, and daily care
- **Persistent Chat History**: View and continue previous conversations
- **Caregiver AI Chat**: Dedicated AI assistant for caregivers to get advice about senior care

### 📊 Dashboard
- **Health Data Overview**: Quick access to vital health metrics
- **Quick Actions**: Navigate to key features from home screen
- **Daily Summary**: View reminder counts and health status at a glance

## 🏗️ Architecture

PulseLink follows **Clean Architecture** principles with **MVVM** pattern:

```
app/
├── core/                      # Core utilities and base classes
├── data/                      # Data layer (repositories implementation)
├── domain/                    # Domain layer (models & repository interfaces)
├── presentation/              # Presentation layer (UI)
│   ├── auth/                 # Authentication & registration
│   ├── senior/               # Senior user screens
│   │   ├── health/           # Health data input
│   │   ├── history/          # Health history viewing
│   │   ├── home/             # Senior dashboard
│   │   ├── linkguard/        # Link guard feature
│   │   ├── medication/       # Medication management
│   │   ├── profile/          # Profile management
│   │   ├── reminder/         # Medication reminders
│   │   ├── settings/         # Settings & account deletion
│   │   └── voice/            # AI voice assistant
│   ├── caregiver/            # Caregiver screens
│   │   ├── aichat/           # AI chat assistant
│   │   ├── chat/             # Chat with seniors
│   │   ├── dashboard/        # Main dashboard
│   │   ├── linkguard/        # Link guard feature
│   │   ├── profile/          # Profile management
│   │   ├── senior/           # Senior management (create/link/manage)
│   │   ├── seniordetail/     # Senior detail view
│   │   └── settings/         # Settings
│   ├── common/               # Shared components & theme
│   │   ├── base/             # Base classes
│   │   ├── components/       # Reusable UI components
│   │   ├── state/            # Common state management
│   │   └── theme/            # App theme & styling
│   ├── nav/                  # Navigation configuration
│   └── test/                 # Test screens
├── di/                        # Dependency Injection (Hilt modules)
├── ui/                        # Legacy UI (being migrated to common/)
└── util/                      # Utility classes & helpers
```

## 🧩 Data Model

PulseLink uses a **modular data architecture** (Plan C) with separate collections for better scalability:

### SeniorProfile
**Collection**: `senior_profiles/{seniorId}`
- `id: String` – Unique virtual ID (e.g., `SNR-XXXXXXXX`)
- `userId: String?` – Firebase Auth UID (linked after senior self-registration)
- `name: String`, `age: Int`, `gender: String`
- `avatarType: String` – Emoji avatar identifier
- `customAvatarUrl: String?` – Custom avatar from Firebase Storage
- `creatorId: String` – Caregiver who created this senior account
- `registrationType: String` – "SELF_REGISTERED" | "CAREGIVER_CREATED"
- `shareHealthDataWithCaregiver: Boolean`
- `allowAiReadPersonalData: Boolean`

### CaregiverRelation
**Collection**: `caregiver_relations/{relationId}`
- `id: String` – Composite ID: `{caregiverId}_{seniorId}`
- `caregiverId: String` – Caregiver's Firebase Auth UID
- `seniorId: String` – Senior profile ID
- `relationship: String` – e.g., "Son", "Daughter"
- `nickname: String` – Caregiver's name for senior
- `status: String` – "pending" | "active" | "rejected"
- `canViewHealthData: Boolean`, `canEditHealthData: Boolean`
- `canViewReminders: Boolean`, `canEditReminders: Boolean`

### HealthRecord
**Collection**: `health_records/{recordId}`
- `id: String` – Auto-generated record ID
- `seniorId: String` – Senior profile ID (indexed)
- `type: String` – "BLOOD_PRESSURE" | "HEART_RATE" | "BLOOD_SUGAR" | "WEIGHT"
- `recordedAt: Long` – Timestamp
- `recordedBy: String` – UID of recorder (senior or caregiver)
- `systolic: Int?`, `diastolic: Int?` – Blood pressure values
- `heartRate: Int?` – Heart rate (bpm)
- `bloodSugar: Double?` – Blood sugar (mmol/L)
- `weight: Double?` – Weight (kg)
- `notes: String` – Additional notes

### User
**Collection**: `users/{userId}`
- `id: String` – Firebase Auth UID
- `email: String`, `name: String`, `username: String`
- `role: UserRole` – "SENIOR" | "CAREGIVER"
- `customAvatarUrl: String?` – Custom avatar URL

### ChatMessage
**Collection**: `chat_messages/{seniorId}/messages/{messageId}`
- `id: String` – Message ID
- `text: String` – Message content
- `fromAssistant: Boolean` – AI or user message
- `type: MessageType` – "TEXT" | "AUDIO"
- `audioDownloadUrl: String?` – Audio file URL
- `duration: Long` – Audio duration (ms)
- `status: MessageStatus` – Message status
- `timestamp: Long` – Creation time

## 🛠️ Tech Stack

### Core
- **Kotlin** - Primary programming language
- **Jetpack Compose** - Modern declarative UI toolkit
- **Material Design 3** - UI design system

### Architecture & Libraries
- **Hilt** - Dependency injection
- **Navigation Component** - In-app navigation
- **ViewModel** - UI state management
- **StateFlow** - Reactive state management
- **Kotlin Coroutines** - Asynchronous programming

### Backend & Cloud
- **Firebase Authentication** - User authentication and session management
- **Cloud Firestore** - Real-time NoSQL database
- **Firebase Storage** - Cloud storage for user-generated content (avatars, audio files)
- **Cloud Functions** - Serverless backend functions for AI integration
- **OpenAI API** - AI-powered chat and health guidance
- **Whisper API** - Speech-to-text transcription
- **TTS API** - Text-to-speech voice synthesis

### Media & Image Processing
- **Coil** - Image loading and caching library
- **MediaRecorder** - Audio recording for voice input
- **MediaPlayer** - Audio playback for TTS responses

### Build & Tools
- **Gradle Kotlin DSL** - Build configuration
- **Version Catalogs** - Dependency management
- **KSP** - Kotlin Symbol Processing for code generation
- **Android Studio** - IDE

## 📋 Prerequisites

- Android Studio Hedgehog or later
- JDK 17 or later
- Android SDK 24 (Nougat) or higher
- Gradle 8.13.1

## 🚀 Getting Started

### 1. Clone the Repository
```bash
git clone https://github.com/alvinluo-tech/PulseLink.git
cd PulseLink
```

### 2. Open in Android Studio
- Launch Android Studio
- Select "Open an Existing Project"
- Navigate to the cloned repository

### 3. Sync Dependencies
```bash
./gradlew build
```

### 4. Run the App
- Connect an Android device or start an emulator
- Click "Run" in Android Studio or use:
```bash
./gradlew installDebug
```

## 📱 App Screens

### Authentication Flow
- **Welcome Screen**: Choose between senior or caregiver login
- **Login Screen**: Email/password authentication with auto-login support
- **Register Screen**: New user registration with role selection
- **Auth Check Screen**: Automatic authentication verification
- **Email Verification**: Email verification for new accounts
- **Forgot Password**: Password reset functionality

### Senior User Features
- **Home Dashboard**: Health metrics overview with quick actions
- **Health Data Entry**: Input blood pressure, heart rate, and other vitals
- **Health History**: View past health records with color-coded status
- **Medication Reminders**: View, take, or miss medication reminders
- **Voice Assistant**: AI-powered chat with voice input/output (TTS)
- **Profile Management**: Edit profile, upload custom avatar
- **Settings**: Account management, preferences, and account deletion

### Caregiver Features
- **Dashboard**: Overview of all linked seniors with health summaries
- **Senior Management**: Create, link, manage, and view senior accounts
- **Senior Detail**: Detailed view of individual senior's health data
- **Chat**: Text communication with seniors
- **AI Chat Assistant**: Get care advice from AI
- **Profile Management**: Edit profile and upload avatar
- **Link Guard**: Security feature for relationship management

## 🎨 Design Highlights

- **Senior-Friendly UI**: Large text, high contrast, simple navigation
- **Color-Coded Status**: 
  - 🟢 Green: Normal/Taken
  - 🔵 Blue: Pending
  - 🔴 Red: High/Missed
  - 🟡 Yellow: Low
- **Bottom Navigation**: Easy access to key features
- **Floating Action Button**: Quick access to voice assistant
- **Card-Based Design**: Clear separation of information

## 🔐 Security & Privacy

- User authentication required
- Role-based access control
- Secure data handling
- Privacy-first design

## 📦 Project Structure

```
PulseLink/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/alvin/pulselink/
│   │   │   │   ├── core/              # Core utilities
│   │   │   │   ├── data/              # Data layer
│   │   │   │   │   └── repository/    # Repository implementations
│   │   │   │   ├── domain/            # Domain layer
│   │   │   │   │   ├── model/         # Data models
│   │   │   │   │   └── repository/    # Repository interfaces
│   │   │   │   ├── presentation/      # Presentation layer
│   │   │   │   │   ├── auth/          # Authentication screens
│   │   │   │   │   ├── senior/        # Senior user module
│   │   │   │   │   │   ├── health/    # Health data input
│   │   │   │   │   │   ├── history/   # Health history
│   │   │   │   │   │   ├── home/      # Senior dashboard
│   │   │   │   │   │   ├── linkguard/ # Link guard
│   │   │   │   │   │   ├── medication/# Medication management
│   │   │   │   │   │   ├── profile/   # Profile management
│   │   │   │   │   │   ├── reminder/  # Reminders
│   │   │   │   │   │   ├── settings/  # Settings
│   │   │   │   │   │   └── voice/     # Voice assistant
│   │   │   │   │   ├── caregiver/     # Caregiver module
│   │   │   │   │   │   ├── aichat/    # AI chat
│   │   │   │   │   │   ├── chat/      # Senior chat
│   │   │   │   │   │   ├── dashboard/ # Dashboard
│   │   │   │   │   │   ├── linkguard/ # Link guard
│   │   │   │   │   │   ├── profile/   # Profile
│   │   │   │   │   │   ├── senior/    # Senior management
│   │   │   │   │   │   ├── seniordetail/ # Senior details
│   │   │   │   │   │   └── settings/  # Settings
│   │   │   │   │   ├── common/        # Shared components
│   │   │   │   │   │   ├── base/      # Base classes
│   │   │   │   │   │   ├── components/# UI components
│   │   │   │   │   │   ├── state/     # State management
│   │   │   │   │   │   └── theme/     # Theme & styling
│   │   │   │   │   ├── nav/           # Navigation
│   │   │   │   │   └── test/          # Test screens
│   │   │   │   ├── di/                # Dependency injection
│   │   │   │   ├── ui/                # Legacy UI components
│   │   │   │   └── util/              # Utility classes
│   │   │   │   ├── MainActivity.kt    # Main activity
│   │   │   │   └── PulseLinkApplication.kt # Application class
│   │   │   ├── res/                   # Resources
│   │   │   └── AndroidManifest.xml
│   │   ├── androidTest/               # Instrumented tests
│   │   └── test/                      # Unit tests
│   └── build.gradle.kts
├── functions/                          # Firebase Cloud Functions
│   ├── src/
│   │   ├── index.ts                    # Main functions entry
│   │   ├── chatWithAudio.ts            # Audio chat handler
│   │   ├── transcribe.ts               # Speech-to-text
│   │   ├── deleteAccount.ts            # Account deletion
│   │   └── ai/                         # AI integration
│   ├── lib/                            # Compiled JavaScript
│   └── package.json
├── gradle/
│   ├── libs.versions.toml              # Dependency versions
│   └── wrapper/                        # Gradle wrapper
├── build.gradle.kts                    # Root build config
├── settings.gradle.kts                 # Project settings
├── firebase.json                       # Firebase config
├── firestore.rules                     # Firestore security rules
├── firestore.indexes.json              # Firestore indexes
├── storage.rules                       # Storage security rules
├── README.md                           # English documentation
└── README_CN.md                        # Chinese documentation
```

## 🧪 Testing

Run unit tests:
```bash
./gradlew test
```

Run instrumented tests:
```bash
./gradlew connectedAndroidTest
```

## 🤝 Contributing

Contributions are welcome! Please follow these steps:

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit your changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

## 📄 License

This project is licensed under the MIT License - see the LICENSE file for details.

## 👥 Authors

- **Alvin Luo** - *Initial work* - [alvinluo-tech](https://github.com/alvinluo-tech)

## 🙏 Acknowledgments

- Material Design 3 guidelines
- Jetpack Compose community
- Android development best practices

## 📞 Support

For support, please open an issue in the GitHub repository or contact the development team.

## 🗺️ Roadmap

### Completed ✅
- [x] AI Voice Assistant with TTS
- [x] Custom avatar upload and display
- [x] Auto-login functionality
- [x] Account deletion feature
- [x] Login history tracking
- [x] Cloud data synchronization (Firebase)
- [x] Caregiver AI chat assistant
- [x] Profile editing for both roles

### In Progress 🚧
- [ ] Integration with wearable devices
- [ ] Real-time health monitoring alerts
- [ ] Caregiver push notification system
- [ ] Multi-language support (English/Chinese)
- [ ] Emergency contact features
- [ ] Health report generation and export
- [ ] Integration with healthcare providers
- [ ] Video call support for caregivers
- [ ] Advanced health analytics and trends

## 📱 Screenshots

*(Add screenshots of your app here)*

## 🔧 Configuration

### Firebase Setup (Required)
This project uses Firebase services. To set it up:

1. **Create a Firebase Project**:
   - Go to [Firebase Console](https://console.firebase.google.com/)
   - Create a new project or use existing one
   - Enable Google Analytics (optional)

2. **Add Android App**:
   - Register your app with package name: `com.alvin.pulselink`
   - Download `google-services.json`
   - Place it in the `app/` directory

3. **Enable Firebase Services**:
   - **Authentication**: Enable Email/Password provider
   - **Firestore Database**: Create database in production mode
   - **Cloud Storage**: Enable storage for avatars and audio files
   - **Cloud Functions**: Deploy functions for AI integration

4. **Configure Security Rules**:
   ```bash
   # Deploy Firestore rules
   firebase deploy --only firestore:rules
   
   # Deploy Storage rules
   firebase deploy --only storage
   
   # Deploy Cloud Functions
   cd functions
   npm install
   firebase deploy --only functions
   ```

5. **Set Environment Variables** (for Cloud Functions):
   ```bash
   firebase functions:config:set openai.api_key="your-openai-api-key"
   ```

⚠️ **Important**: 
- Never commit `google-services.json` to version control
- Add it to `.gitignore`
- Use `app/google-services.json.example` as a template

### API Keys
Configure API keys in `local.properties`:
```properties
API_KEY=your_api_key_here
```

---

**Note**: This is an educational/demonstration project for senior health care management. Consult healthcare professionals for medical advice.

---

## 🛠️ Developer Notes

### Hilt Codegen: KAPT → KSP
- Kotlin `2.0.x` is used; Hilt code generation is configured via KSP:
  - Replace `kotlin-kapt` with `com.google.devtools.ksp` in Gradle plugins.
  - Use `ksp("com.google.dagger:hilt-compiler:<version>")` instead of `kapt`.
- After switching, run:
```bash
./gradlew clean assembleDebug
```

### Repository & Queries
- `SeniorRepository` adds `getSeniorsByCreator(creatorId)`.
- `getSeniorsByCaregiver(caregiverId)` uses `whereArrayContains("caregiverIds", caregiverId)`.

### Navigation Behavior
- After successful senior creation, the app navigates to `CaregiverHome` to show linked seniors.