# Kaiboard

Cross-platform (Android & iOS) system keyboard built with **Kotlin Multiplatform (KMP)** that randomizes letters, numbers, and symbols on every keyboard open while keeping control keys anchored in fixed positions.

## Architecture

- **`shared/`**: Pure Kotlin Multiplatform module (zero heavy runtime dependencies) containing:
  - `FisherYatesKeyShuffler` — unbiased, injectable Fisher-Yates shuffle.
  - `RandomKeyboardEngine` — layout generator and state machine for `LETTERS`, `NUMBERS_SYMBOLS`, `EXTRA_SYMBOLS`, and `ShiftState` (`OFF` -> `ONCE` -> `CAPS_LOCK`).
  - `commonTest` — deterministic unit tests verifying shuffling, fixed control keys, and shift transitions.
- **`androidApp/`**: Native Android `InputMethodService` (`RandomKeyInputMethodService`) that triggers `engine.onKeyboardOpened()` in `onStartInputView(...)`, plus a setup `MainActivity`.
- **`iosApp/`**: Native SwiftUI host app (`RandomKeyHost`) + lightweight UIKit Keyboard Extension (`RandomKeyKeyboard`) that triggers `engine.onKeyboardOpened()` in `viewWillAppear(_:)`.

## Build & Test

### Shared Unit Tests
```bash
./gradlew :shared:jvmTest
```

### Android APK
```bash
./gradlew :androidApp:assembleDebug
```
Install `androidApp/build/outputs/apk/debug/androidApp-debug.apk` on a device or emulator, open **Kaiboard**, enable it in Android Settings, and select it as your active keyboard.

### iOS (macOS + Xcode required)
```bash
./gradlew :shared:assembleRandomKeySharedDebugXCFramework
cd iosApp
xcodegen generate
open RandomKey.xcodeproj
```
Run `RandomKeyHost` on a simulator or device, then enable **Kaiboard** in **Settings > General > Keyboard > Keyboards**.
