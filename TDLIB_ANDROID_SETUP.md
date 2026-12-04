# Telegram TDLib Android integration

## 1. Keep API configuration out of Git

Copy `secrets.properties.example` to `secrets.properties` in the project root and replace the sample values with your own Telegram API ID and API hash.

The root `.gitignore` excludes `secrets.properties`. Do not paste credentials into Kotlin files, README files, screenshots, issues, or chat messages. For CI builds, set repository Actions secrets named `TELEGRAM_API_ID` and `TELEGRAM_API_HASH`; the APK workflow reads those environment variables. In GitHub, open the repository **Settings → Secrets and variables → Actions → New repository secret** and add each value there. Do not create a normal repository variable for credentials.

Important: Telegram API ID/hash identify your Telegram application. They are not the same as a user's OTP or 2-step-verification password. Values compiled into an Android APK can be extracted by someone inspecting the APK, so never treat a client API hash as a password. Never embed a user's login code, 2FA password, or TDLib database encryption key in the app binary or repository.

## 2. Build the official TDLib Android Java/JNI library

This app uses Telegram's official TDLib Java/JNI interface. TDLib is not a normal pure-Kotlin Maven dependency: the Java API classes and matching native JNI libraries must be built together for the Android ABIs you intend to support.

Follow the upstream Android build guide:
https://github.com/tdlib/td/tree/master/example/android

The upstream process builds OpenSSL and TDLib, then produces:
- Java sources under the generated `tdlib/java` directory
- ABI-specific JNI libraries under the generated `tdlib/libs` directory

Use the same TDLib source revision for the Java sources and native libraries. Do not mix versions. Keep the upstream license notices with any redistributed binaries.

For this project, place the generated Java package under:
`app/src/main/java/org/drinkless/tdlib/`

Place the generated native libraries under:
`app/src/main/jniLibs/<abi>/`

At minimum, build for the device ABI you intend to test (most modern Android phones use `arm64-v8a`). Add other ABIs only when you have built and tested them.

## 2A. Build the runtime from GitHub Actions (mobile-only workflow)

This repository includes a manual workflow named **Build official TDLib Android runtime** at:
`.github/workflows/build-tdlib-android.yml`

1. Open the repository's **Actions** tab.
2. Select **Build official TDLib Android runtime**.
3. Choose **Run workflow** and wait for the job to finish. The upstream native build can take a long time.
4. Open the completed run and download the `tdlib-android-runtime` artifact.
5. Extract the archive. Copy the generated `java/org/drinkless/tdlib/` directory into `app/src/main/java/org/drinkless/tdlib/`.
6. Copy each generated ABI directory containing `libtdjni.so` into `app/src/main/jniLibs/<abi>/`.
7. Rebuild the Android app.

The workflow installs the Java API and JNI libraries into its temporary checkout, builds the app, and uploads a `telegram-media-player-debug-apk` artifact. Download that APK from the completed Actions run. It also uploads a separate `tdlib-android-runtime` artifact. The Java API and JNI libraries must come from the same TDLib build. Real login still needs to be tested on an Android device. If Actions secrets are not configured, the APK builds without Telegram API configuration and the app will show a configuration-required message.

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
