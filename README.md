# Telegram Media Player

A native Android Telegram media browser, player, downloader and offline smart gallery.

## Current implementation status

The project now includes Telegram TDLib authentication, a first cloud-drive folder UI (Channels, Groups, Private Chats, Saved Messages), and paged chat-history media metadata retrieval. Full-history synchronization, all-format viewers, multi-audio/subtitle playback, durable sync state, downloads and gallery integration remain in progress and require implementation and testing.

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

## Build the APK from GitHub Actions (mobile-friendly)

The app uses a pinned prebuilt Android TDLib JNI package, so GitHub Actions no longer compiles the large TDLib C++ codebase on every APK build.

1. Add repository Actions secrets `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` under **Settings → Secrets and variables → Actions**.
2. Open **Actions → Build Telegram Media Player APK (prebuilt TDLib)**.
3. Select **Run workflow**.
4. When the run succeeds, download the `telegram-media-player-debug-apk` artifact.

The first run still downloads Gradle and Android dependencies, so its duration depends on GitHub/JitPack availability and cache state. Later runs should be faster because Gradle dependencies are cached. A ten-minute completion cannot be guaranteed.

The prebuilt TDLib package is pinned to commit `11850efeb5791d4fd386c0eeec1ebce4c5080435` of the `capullo-tech/lib-tdlib-android` mirror. Its README and NOTICE identify the bundled Java API and JNI binaries as a verbatim redistribution from TGX-Android/tdlib; this is not a fresh native build from Telegram's upstream repository.

See `TDLIB_ANDROID_SETUP.md` for provenance and credential handling.

## Open and build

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
- [x] Initial cloud-drive folders for Channels, Groups, Private Chats and Saved Messages, with paged chat-history media metadata retrieval (device verification pending)
- [ ] Complete chat-list pagination and guaranteed Saved Messages discovery
- [ ] Chats and media browsing
- [ ] Built-in image viewer, document/PDF reader and audio player
- [ ] Full-screen Media3 video player with embedded/external subtitle and audio-track selection
- [ ] WorkManager download queue and retry handling
- [ ] MediaStore public Pictures/Movies publishing
- [ ] Offline gallery, favorites and search
- [ ] Instrumented tests and release validation

## License

MIT
