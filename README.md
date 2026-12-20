# Axis Player (v1.0.3)

Native Android (Kotlin) starter app, built to a debug APK with GitHub Actions.

## Features
- Separate Music and Video sections
- Local audio via AndroidX Media3 ExoPlayer, with background playback, notification and lock-screen controls
- YouTube video URLs via the embedded player (video stops when the app is backgrounded)
- Global sleep timer (hours / minutes / seconds)

## Build the APK on GitHub (no computer needed)
1. Create a new GitHub repository.
2. Upload the CONTENTS of the `AxisPlayer-GitHub` folder to the repository root, so `app/`, `.github/`, `build.gradle.kts` and `settings.gradle.kts` sit at the top level. Make sure the hidden `.github` folder is included.
3. Open the **Actions** tab, choose **Build Axis Player APK**, press **Run workflow** (a push to `main` also runs it).
4. When it finishes, download the `AxisPlayer-debug-apk` artifact, unzip it and install `app-debug.apk`.

## Local build
JDK 17 + Gradle 8.9: `gradle assembleDebug` -> `app/build/outputs/apk/debug/app-debug.apk`

## Changes in this version
- Plugin versions declared once in the root `build.gradle.kts`, applied in `app/`
- Java/Kotlin target set to 17 explicitly
- Added a launcher icon
- Version bumped to 1.0.3

## Known limitations
- Not compiled or tested on a device in the environment that produced this package.
- The startup crash is not confirmed fixed: the supplied bug report had no crash trace for `com.axisplayer`. The app shows an on-screen error message if startup fails; send that message or a logcat for a real fix.
- No Spotify integration; YouTube audio is not extracted (video only, stops in background).
- The sleep timer lives in the Activity and may not fire if Android kills the app.
- Debug APK only; a release build needs a signing key.
