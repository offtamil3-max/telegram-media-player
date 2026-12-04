# Telegram TDLib Android integration

## 1. Keep API configuration out of Git

Copy `secrets.properties.example` to `secrets.properties` in the project root and replace the sample values with your own Telegram API ID and API hash.

The root `.gitignore` excludes `secrets.properties`. Do not paste credentials into Kotlin files, README files, screenshots, issues, or chat messages. For CI builds, set repository Actions secrets named `TELEGRAM_API_ID` and `TELEGRAM_API_HASH`; the APK workflow reads those environment variables. In GitHub, open the repository **Settings → Secrets and variables → Actions → New repository secret** and add each value there. Do not create a normal repository variable for credentials.

Important: Telegram API ID/hash identify your Telegram application. They are not the same as a user's OTP or 2-step-verification password. Values compiled into an Android APK can be extracted by someone inspecting the APK, so never treat a client API hash as a password. Never embed a user's login code, 2FA password, or TDLib database encryption key in the app binary or repository.

## 2. TDLib Android runtime (prebuilt)

To avoid compiling TDLib's large C++ source tree on every app build, the app resolves a prebuilt AAR from JitPack:

`com.github.capullo-tech:lib-tdlib-android:11850efeb5791d4fd386c0eeec1ebce4c5080435`

The pinned mirror packages the generated `org.drinkless.tdlib.Client` / `TdApi` Java API together with matching `libtdjni.so`, `libsslx.so`, and `libcryptox.so` libraries for four Android ABIs. Its NOTICE records the upstream TGX-Android/tdlib source commit and the relevant licenses. This is a third-party prebuilt redistribution, not a direct binary release from Telegram; keep the dependency pinned and review its provenance before changing it.

The GitHub Actions APK workflow now downloads this dependency through Gradle and builds only the Android app. It no longer checks out TDLib source or runs the multi-hour OpenSSL/TDLib native compilation scripts. The first run can still take longer while dependencies download; later runs benefit from Gradle caching. No fixed ten-minute completion time can be promised.

`settings.gradle.kts` includes JitPack and `app/build.gradle.kts` declares the pinned AAR. Do not manually copy Java or JNI files into the repository.

## 3. Authentication lifecycle

The app must create a TDLib client and process authorization updates. The UI should respond to TDLib authorization states:
- `authorizationStateWaitTdlibParameters`: set database/files directories, API ID/hash, language, device and application metadata, and database options.
- `authorizationStateWaitPhoneNumber`: ask the user for their phone number and call `SetAuthenticationPhoneNumber`.
- `authorizationStateWaitCode`: ask for the login code and call `CheckAuthenticationCode`.
- `authorizationStateWaitPassword`: ask for the 2-step verification password and call `CheckAuthenticationPassword`.
- `authorizationStateReady`: mark the account connected.
- `authorizationStateLoggingOut` / `authorizationStateClosing` / `authorizationStateClosed`: update connection state and release resources appropriately.

Do not assume every login uses SMS: Telegram chooses the supported code delivery method and TDLib exposes the current authorization state. Never log codes or passwords.

## 4. Session protection

TDLib encrypts its local database using the database encryption key supplied in TDLib parameters. Generate a random key on-device and store it only in Android Keystore-backed encrypted storage. Do not store it in SharedPreferences as plaintext, source code, logs, cloud sync, or GitHub. On logout, close TDLib cleanly and clear the app's local session data according to the user's choice.

## 5. Current repository status

The Gradle project now supports local/CI API configuration through BuildConfig. This is configuration groundwork only: it does not mean the TDLib native library has been built or that Telegram login is already functional. The actual Java/JNI artifacts and the client/authentication adapter must be added and tested before enabling a real login button.
