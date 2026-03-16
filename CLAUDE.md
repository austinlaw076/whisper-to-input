# CLAUDE.md — Whisper To Input

This file provides guidance for AI assistants working on this codebase.

## Project Overview

**Whisper To Input** (輕聲細語輸入法) is an Android keyboard (IME) app that performs speech-to-text transcription via OpenAI Whisper or compatible services. Users tap a microphone button, speak, and transcribed text is inserted at the cursor.

- **Language:** Kotlin
- **Platform:** Android (minSdk 24 / Android 7.0, compileSdk 34)
- **Build system:** Gradle 8.0 (Kotlin DSL)
- **License:** GPLv3

---

## Repository Structure

```
whisper-to-input/
├── README.md                        # User-facing documentation
├── CLAUDE.md                        # This file
├── LICENSE                          # GPLv3
└── android/                         # Android project root
    ├── build.gradle.kts             # Root Gradle config (plugin versions)
    ├── settings.gradle.kts          # Module definitions
    ├── gradle.properties            # JVM args, Kotlin style settings
    ├── gradle/wrapper/              # Gradle wrapper
    └── app/
        ├── build.gradle.kts         # App module config (deps, SDK versions)
        ├── proguard-rules.pro
        └── src/
            ├── main/
            │   ├── AndroidManifest.xml
            │   ├── java/com/example/whispertoinput/
            │   │   ├── MainActivity.kt          # Settings/configuration UI
            │   │   ├── WhisperInputService.kt   # IME service (entry point)
            │   │   ├── WhisperTranscriber.kt    # HTTP API client
            │   │   ├── keyboard/
            │   │   │   ├── WhisperKeyboard.kt   # Keyboard UI & state machine
            │   │   │   └── BackspaceButton.kt   # Long-press backspace
            │   │   └── recorder/
            │   │       └── RecorderManager.kt   # Audio recording
            │   └── res/
            │       ├── layout/                  # XML layouts
            │       ├── drawable/                # Vector drawables
            │       ├── values/                  # strings, colors, themes, constants
            │       ├── values-night/            # Dark theme overrides
            │       └── xml/                     # IME configuration
            ├── test/                            # Unit tests (JUnit 4)
            └── androidTest/                     # Instrumented tests (Espresso)
```

---

## Key Components

### WhisperInputService.kt
The main `InputMethodService` entry point. Orchestrates the full recording → transcription → text insertion flow. Initializes the Chinese conversion table on startup, manages IME lifecycle, and delegates to `WhisperKeyboard` and `RecorderManager`.

### WhisperKeyboard.kt
Manages keyboard UI state via a `KeyboardStatus` enum (`IDLE`, `RECORDING`, `TRANSCRIBING`). Renders ripple animations on the mic button to visualize audio amplitude. Accepts lambda callbacks injected by `WhisperInputService` for each user action (record, cancel, submit, backspace, etc.).

### WhisperTranscriber.kt
HTTP client using Ktor/OkHttp. Supports three backends:
- **OpenAI API** — requires `Authorization: Bearer <key>` header
- **Whisper ASR Webservice** — open-source self-hosted service
- **NVIDIA NIM** — TensorRT-LLM optimized Whisper

Handles audio format selection (M4A or OGG), response parsing, and post-processing (Chinese conversion, trailing whitespace).

### RecorderManager.kt
Wraps `MediaRecorder`. Handles API-level differences (constructor changed in API 31). Reports amplitude periodically for UI visualization. Records to a temp file in the app's cache directory.

### MainActivity.kt
Settings screen built with standard Android `Activity`. Uses `DataStore` (Jetpack) for preferences. Settings include: backend type (spinner), endpoint URL, API key, model name, language code, output format, and post-processing toggles.

---

## Architecture Patterns

- **State machine:** `KeyboardStatus` enum drives all UI transitions in `WhisperKeyboard`.
- **Callbacks:** `WhisperInputService` injects lambdas into `WhisperKeyboard` and `RecorderManager` rather than using direct references.
- **Coroutines:** All async work (recording amplitude polling, HTTP requests, DataStore reads/writes) uses `CoroutineScope` + `launch`/`withContext(Dispatchers.IO)`.
- **DataStore:** Preferences are read/written via `preferencesDataStore` delegate on `Context`. Keys are defined as `Preferences.Key<String>` constants at the top of `MainActivity.kt`.

---

## Code Conventions

### Kotlin Style
- Kotlin "official" code style (enforced via `gradle.properties`: `kotlin.code.style=official`)
- Java 8 source/target compatibility
- All new files must include the GPLv3 license header (see any existing source file for the template)

### Naming
| Element | Convention | Example |
|---|---|---|
| Classes | PascalCase | `RecorderManager` |
| Constants (companion) | UPPER_SNAKE_CASE | `AMPLITUDE_CLAMP_MIN` |
| Functions / variables | camelCase | `startRecording()` |
| XML resources | snake_case | `btn_mic`, `label_status` |
| Layout files | `activity_`/`keyboard_` prefix | `activity_main.xml` |

### Error Handling
- Use try-catch with specific exceptions; log to Logcat with `Log.e` / `Log.d`.
- Show user-facing errors via `Toast`.
- Provide graceful fallbacks for optional settings.

### Resource Organization
- Strings → `res/values/strings.xml`
- Colors → `res/values/colors.xml`
- App-wide constants → `res/values/constants.xml`
- Themes → `res/values/themes.xml` + `res/values-night/themes.xml`

---

## Build & Development

### Prerequisites
- Android Studio (Hedgehog or newer recommended)
- JDK 17+
- Android SDK with API 34

### Build Commands (from `android/` directory)
```bash
# Debug build
./gradlew assembleDebug

# Release build
./gradlew assembleRelease

# Run unit tests
./gradlew test

# Run instrumented tests (requires connected device/emulator)
./gradlew connectedAndroidTest

# Lint
./gradlew lint
```

### Debugging
```bash
# Stream logs from the keyboard service
adb logcat -s whisper-to-input
```

---

## Dependencies

| Library | Purpose |
|---|---|
| `io.ktor:ktor-client-okhttp:2.3.6` | HTTP client for transcription API calls |
| `androidx.datastore:datastore-preferences:1.0.0` | Settings persistence |
| `com.github.liuyueyi:quick-transfer-core:0.2.13` | Simplified ↔ Traditional Chinese conversion |
| `androidx.constraintlayout:constraintlayout:2.1.4` | Keyboard UI layout |
| `com.google.android.material:material:1.10.0` | Material Design components |

---

## Permissions

Declared in `AndroidManifest.xml`:
- `RECORD_AUDIO` — required for microphone access
- `INTERNET` — required for API calls
- `WRITE_EXTERNAL_STORAGE` — audio temp file (legacy)
- `POST_NOTIFICATIONS` — optional, for Android 13+ notification support

The manifest sets `android:usesCleartextTraffic="true"` to allow HTTP (not just HTTPS) endpoints for self-hosted services.

---

## Testing

Both test directories (`test/` and `androidTest/`) currently contain only the auto-generated example tests. When adding features, write unit tests in `test/` for pure Kotlin logic and instrumented tests in `androidTest/` for Android framework interactions.

---

## Adding a New Backend

1. Add a new value to the backend spinner options in `res/values/strings.xml`.
2. Update `WhisperTranscriber.kt`: add a branch in `makeTranscriptionRequest()` that constructs the appropriate `HttpRequestBuilder` (headers, multipart fields, URL structure).
3. If the backend requires a different audio format, update `RecorderManager.kt` and the format-selection logic in `WhisperTranscriber.kt`.
4. Update `README.md` with setup instructions for the new backend.

---

## Common Pitfalls

- **API 31 MediaRecorder change:** `MediaRecorder` constructor changed in API 31. `RecorderManager` already handles this with a version check — don't consolidate into a single constructor call.
- **Main thread restrictions:** Never perform network or disk I/O on the main thread. Use `withContext(Dispatchers.IO)` for all blocking operations.
- **IME lifecycle:** `WhisperInputService` may be destroyed and recreated; don't hold references to `View` objects across sessions.
- **DataStore vs SharedPreferences:** This project uses DataStore — do not add SharedPreferences calls.
