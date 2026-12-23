# MAX — Ultimate Android AI Personal Assistant

A modular **Kotlin + Jetpack Compose** Android application (`com.max.assistant`) combining an intelligent Hindi/English/Hinglish AI personal assistant with a living anime companion architecture.

## Included Modules

1. **Voice Engine (`voice/MaxVoiceEngine.kt`)** — Android `SpeechRecognizer` + `TextToSpeech` with Hindi/English/Hinglish locales, interruption/cancellation, configurable speed & pitch, and normalized audio amplitude for live waveforms & lip-sync.
2. **Wake Word Detector (`voice/WakeWordDetector.kt`, `service/WakeWordForegroundService.kt`)** — Matches `"Bolo Max"` and Hindi/Hinglish variants with trailing command extraction.
3. **Gemini AI & Personality Engine (`ai/GeminiAiClient.kt`, `ai/PersonalityEngine.kt`)** — Supports Gemini Live WebSocket (`BidiGenerateContent`) and REST (`generateContent`) APIs using your encrypted API key, plus emotion-tag extraction (`[HAPPY]`, `[THINKING]`, `[CONFUSED]`, `[SURPRISED]`) and full offline fallback replies.
4. **WhatsApp Assistant (`whatsapp/WhatsAppAssistant.kt`, `service/MaxNotificationListenerService.kt`)** — Resolves contacts via `ContactsContract`, captures incoming notifications (with explicit Notification Access), and always confirms recipients & message text before launching official WhatsApp intents.
5. **Anti-Theft Siren Guard (`service/AntiTheftService.kt`)** — Foreground service monitoring accelerometer motion & charger disconnect with configurable sensitivity, alarm siren, and local Room event logs.
6. **Screen Vision & Smart OCR (`vision/ScreenVisionEngine.kt`, `service/MaxAccessibilityService.kt`, `service/ScreenCaptureService.kt`)** — Google ML Kit on-device OCR for images + user-authorized Accessibility Service for reading visible screen text, identifying buttons, and scrolling pages.
7. **Android Hardware Controller (`hardware/DeviceController.kt`)** — Flashlight (`CameraManager`), Wi-Fi & Bluetooth panels, media volume, screen brightness (`WRITE_SETTINGS`), alarms (`AlarmClock`), battery/charging status, and dynamic app launching.
8. **Live2D Cubism Animation Engine (`character/Live2DParameterState.kt`, `character/CubismSdkBridge.kt`, `character/Live2DModelValidator.kt`)** — Standard Live2D Cubism parameter state machine (breathing, randomized blinking, eye-gaze tracking, head rotation, hair sway physics, lip-sync) + `.model3.json` dependency validator.
9. **Character Upload & Library (`character/CharacterUploadManager.kt`)** — Gallery upload for PNG/JPG/JPEG/WebP/transparent PNG, Live2D `.model3.json` import, transform sliders (scale/offset), default switching, and deletion.
10. **Floating Home Screen Companion (`service/FloatingCompanionService.kt`)** — Draggable, resizable `SYSTEM_ALERT_WINDOW` anime overlay with tap-to-open and long-press minimize.
11. **Privacy & Security Manager (`security/PrivacyManager.kt`)** — Android Keystore-backed `EncryptedSharedPreferences` for the Gemini API key and emergency PIN hash, plus explicit cloud AI disclosures.
12. **Local Database & Preferences (`data/local/`, `data/preferences/`)** — Room database (`conversation_messages`, `character_assets`, `security_events`, `memory_notes`) and DataStore Preferences.
13. **10 Jetpack Compose Screens (`ui/screens/`)**: Home Dashboard, AI Conversation, Character Customization, Character Upload, Live2D Library, WhatsApp Assistant, Security Guard, Screen Vision, Device Controls, and Privacy Settings.

## Building & Running in Android Studio

1. Open `/home/antigravity/MaxAssistant` in **Android Studio** (Ladybug or newer) with JDK 17/21 and Android SDK 35.
2. Let Gradle sync download dependencies from Google Maven and Maven Central.
3. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
4. Build a debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Optional External Integrations

- **Gemini API Key (Cloud AI / Live Voice)**: Open **Privacy & AI Settings** inside the app and enter your Gemini API key. It is encrypted locally with Android Keystore. Without a key, MAX operates in offline mode for device controls, alarms, WhatsApp drafts, OCR, and built-in replies.
- **Live2D Cubism SDK for Android**: Due to Live2D Inc.'s proprietary licensing, `Live2DCubismCore.aar` is not bundled. Download the official SDK from [live2d.com](https://www.live2d.com/en/sdk/download/native/) and drop `Live2DCubismCore.aar` into `app/libs/`. `CubismSdkBridge.isCubismCoreAvailable()` detects it automatically.
