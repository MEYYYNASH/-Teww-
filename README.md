# Teww — Offline Native Android Music Player

Teww is a native Kotlin + Jetpack Compose music player designed for smooth 60fps animations, private offline library storage, and uninterrupted background playback powered by **Jetpack Media3 (`ExoPlayer` + `MediaSessionService`)**.

## Features

- **Offline-first Library (Room + Private App Storage):** Pick multiple MP3/M4A/WAV/FLAC/OGG files with the zero-permission Android Storage Access Framework picker. Files are copied into private app storage so tracks survive restarts.
- **ID3 Metadata & Cover Art:** Extracts title, artist, album, duration, and embedded cover art via `MediaMetadataRetriever`, deriving a harmonious accent hue for cover-color theming.
- **Swipe or Long-Press Removal:** Deleting a track removes both its database record and saved audio/artwork files.
- **Media3 Background Playback:** True `mediaPlayback` foreground service with media notification artwork, lock-screen controls, Bluetooth/headset media keys, and automatic audio focus handling (pauses on calls and headphone disconnect, ducks for navigation prompts).
- **Native Link Import & Lists:** Uses OkHttp natively (no browser CORS limits) for direct audio URL downloads with progress tracking and a **Save a copy** switch. Streaming links (YouTube, Spotify, Apple Music, Deezer, SoundCloud) strictly save track metadata to **Lists** and open YouTube search externally—no streaming audio extraction.
- **4 Signature Themes & Bundled Typography:** Locally bundled **Young Serif** and **Figtree** fonts across **Vinyl** (dark, light status bar icons), **Paper**, **Sage**, and **Cloud** (light, dark status bar icons).
- **Live GitHub Release Update Checker:** Displays `BuildConfig.VERSION_NAME` in Settings and compares against the latest GitHub Release for `AppConfig.GITHUB_REPO`.

## Local Setup

1. Install **JDK 21** and the Android SDK (API 36).
2. Clone the repository, decode the debug keystore (gitignored), and build the debug APK:
   ```bash
   base64 --decode debug.keystore.base64 > debug.keystore
   ./gradlew :app:assembleDebug
   ```
3. Run JVM unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Generating a Release Keystore

Create an upload keystore locally (never commit `.jks` or `.keystore` files):

```bash
keytool -genkey -v \
  -keystore teww-release.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Base64-encode the keystore for GitHub Actions:

```bash
# Linux
base64 -w 0 teww-release.jks

# macOS
base64 -i teww-release.jks | tr -d '\n'
```

## GitHub Repository Secrets

Add these four secrets under **Settings → Secrets and variables → Actions**:

| Secret | Description |
|---|---|
| `KEYSTORE_BASE64` | Base64-encoded contents of `teww-release.jks` |
| `KEYSTORE_PASSWORD` | Keystore password chosen in `keytool` |
| `KEY_ALIAS` | Key alias (`upload`) |
| `KEY_PASSWORD` | Key password chosen in `keytool` |

## Cutting a Release

Tag a semantic version and push the tag to trigger `.github/workflows/release.yml`:

```bash
git tag v1.0.0
git push --tags
```

The workflow decodes the keystore at runtime, builds a signed APK and AAB with `versionName` derived from the tag and `versionCode` from `github.run_number`, generates `SHA256SUMS.txt`, and publishes a GitHub Release with auto-generated notes.

## Installing the APK

1. Download the `.apk` from GitHub Actions artifacts (debug) or GitHub Releases (signed release).
2. Transfer it to your Android device (Android 7.0 / API 24+) and tap to install (enable *Install unknown apps* if prompted), or install via ADB:
   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

## Customizing App ID, Name, Repo & Icon

- **Package / Application ID:** Change the single `APP_ID` constant at the top of `app/build.gradle.kts` (e.g., `com.aurix.player`).
- **App Name:** Edit `<string name="app_name">` in `app/src/main/res/values/strings.xml` and `rootProject.name` in `settings.gradle.kts`.
- **Update Repository:** Edit `GITHUB_REPO` in `app/src/main/java/com/example/AppConfig.kt`.
- **App Icon:** Replace the foreground artwork in `app/src/main/res/drawable/` and adaptive icon layers in `app/src/main/res/mipmap-anydpi-v26/`.
