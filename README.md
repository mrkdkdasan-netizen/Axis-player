# Axis Player – GitHub Android build project

This repository is a **native Android/Kotlin starter project** for Axis Player. It is designed to build a debug APK using GitHub Actions.

## Included now

- Separate Music and Video sections in one Android app.
- Local phone audio playback using AndroidX Media3 ExoPlayer.
- MediaSessionService for Android background audio, media notification and lock-screen transport controls.
- YouTube video URL entry using the YouTube embedded player in a WebView.
- Video is stopped when the app leaves the foreground.
- Manual global sleep timer with hours, minutes and seconds.
- GitHub Actions workflow that builds and uploads the debug APK.

## Important implementation status and limitations

This is a starter build, **not a completed Spotify + YouTube streaming client**.

1. **Spotify:** Spotify playback is not wired into this project. Spotify's official SDK/App Remote has eligibility, account, app registration and policy requirements. Do not use unofficial stream extraction. Add the official Spotify integration only after registering an app and reviewing current Spotify developer terms.
2. **YouTube:** This project embeds YouTube video playback. YouTube controls the player experience and its restrictions. The video is stopped when the app goes to the background; this app does not extract YouTube audio or provide background YouTube audio.
3. **Sleep timer:** The countdown is restored from a saved deadline when the app is reopened, but this starter's timer is activity-owned and is **not guaranteed to fire while Android kills the app/process**. A production release should move the deadline/expiry action into a persistent native service or exact-alarm design, tested against current Android background execution rules.
4. **Background music:** Local audio uses Media3 `MediaSessionService`. Test on a physical device. Android battery management and user force-stop can stop background work.
5. **Build target:** Debug APK is unsigned for Play Store release. A release build needs a signing key stored securely as GitHub Actions secrets.

## Build APK with GitHub

1. Download and unzip this project.
2. Create a new GitHub repository, for example `axis-player`.
3. Upload the **contents** of this folder to the repository root (so `app/`, `.github/`, `build.gradle.kts` and `settings.gradle.kts` are at the top level).
4. Open the repository's **Actions** tab.
5. Select **Build Axis Player APK** and press **Run workflow**. A push to `main` also triggers it.
6. Wait for the workflow to finish successfully.
7. Open the completed workflow run and download the `AxisPlayer-debug-apk` artifact.
8. Extract the artifact ZIP; install `app-debug.apk` on your Android phone. You may need to allow installation from your browser/file manager.

## Build locally

Install JDK 17 and Gradle 8.9 or a compatible Gradle 8.x release, then run:

```bash
gradle assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Project structure

```text
AxisPlayer/
├── .github/workflows/build-apk.yml
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/axisplayer/
│       │   ├── MainActivity.kt
│       │   └── PlaybackService.kt
│       └── res/values/styles.xml
├── build.gradle.kts
├── gradle.properties
└── settings.gradle.kts
```

## Before publishing

- Implement and test the persistent timer service.
- Add Spotify only through official approved integration.
- Review YouTube embedded-player requirements and branding requirements.
- Add app icon, privacy policy, data-safety disclosures and crash testing.
- Create a signed release APK/AAB using a protected signing key.


## Startup-crash investigation (December 2026)

The supplied Samsung bug report records a launch/wake-lock event for `com.axisplayer` on 2026-12-19 at 23:50:43, but it does **not** contain a matching `FATAL EXCEPTION` stack trace for `com.axisplayer`. The visible fatal-exception entries in the report belong to `money.super.payments` (Sentry provider), so they cannot safely be attributed to Axis Player. This revision adds guarded startup initialization and diagnostic log messages around the Media3 and WebView setup; it is a defensive correction, not a proven root-cause fix.

## Build

Push this folder's contents to the root of a GitHub repository. Open **Actions → Build Axis Player APK → Run workflow**. Download the `AxisPlayer-debug-apk` artifact from the completed run. The APK has not been compiled or tested on a physical device in this environment.


## Build configuration fix (v1.0.2 source package)

The Android Gradle Plugin and Kotlin Android plugin versions are pinned directly in `app/build.gradle.kts`. This avoids the `Plugin [id: 'com.android.application'] was not found` error caused when the root plugin declaration is missing or the project files are uploaded into the wrong level. Keep `settings.gradle.kts` at the repository root so its `pluginManagement` repositories are applied.
