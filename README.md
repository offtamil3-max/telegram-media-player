# Telegram Media Player

A native Android Telegram media browser, player, downloader and offline smart gallery.

## Current implementation status

This repository is being built incrementally. The initial commit establishes the Android project, Compose navigation shell and module architecture. Telegram login, TDLib media sync, downloads, MediaStore integration and playback must be implemented and tested in subsequent milestones; the starter UI does not pretend those services are already connected.

## Stack

- Kotlin, Android Gradle Plugin and Jetpack Compose (Material 3)
- AndroidX Navigation Compose
- AndroidX Media3 ExoPlayer
- Room, WorkManager and Android MediaStore
- AndroidX Security Crypto for encrypted local secrets where applicable
- Telegram TDLib (official client library; integration milestone pending)

## Requirements

- Android Studio Ladybug or newer
- JDK 17
- Android SDK 35
- Android device/emulator with Android 8.0 (API 26) or newer

## Build the TDLib-enabled APK from GitHub Actions (mobile-friendly)\n\n1. Add repository Actions secrets `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` under **Settings → Secrets and variables → Actions**.\n2. Open **Actions → Build Telegram Media Player APK with official TDLib**.\n3. Select **Run workflow** and wait for the native TDLib build and Android APK build to finish.\n4. Download the `telegram-media-player-debug-apk` artifact from the completed run.\n\nSee `TDLIB_ANDROID_SETUP.md` for credential handling and native runtime details. The workflow may take a while because TDLib and its Android native libraries are compiled from source.\n\n## Open and build

1. Clone this repository.
2. Open the project root in Android Studio.
3. Allow Gradle sync and install the Android SDK 35 platform if prompted.
4. Run the `app` configuration on a device/emulator.

Command line build (with Android SDK configured):

```bash
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Telegram API setup

Create an application at https://my.telegram.org and obtain your own API ID and API hash. Never commit credentials. The eventual TDLib adapter will read configuration from a local, ignored properties file or secure build configuration. A public repository must not contain real credentials, user sessions, OTPs or 2FA passwords.

TDLib requires a correctly built Android native library for the target ABIs. Follow the official TDLib Android build instructions: https://github.com/tdlib/td
Do not replace official authentication with website scraping or unofficial login endpoints.

## Privacy

- Only content accessible to the signed-in Telegram account may be displayed.
- No private-channel restriction bypassing or Telegram website scraping.
- Downloaded media is intended to remain on-device and be published to shared storage through MediaStore.
- Never upload personal media or authentication sessions to this repository or third-party servers.

## Roadmap

- [x] Initial Android project and Compose navigation shell
- [x] TDLib authentication flow, encrypted database-key storage, and login UI integration (runtime build and device verification pending)
- [ ] Chats and media browsing
- [ ] Photo viewer
- [ ] Media3 video player
- [ ] WorkManager download queue and retry handling
- [ ] MediaStore public Pictures/Movies publishing
- [ ] Offline gallery, favorites and search
- [ ] Instrumented tests and release validation

## License

MIT
