# FoxPlay for Android TV

A native Android TV launcher app for FoxPlay.

## Features
- Appears in the Android TV / Google TV app launcher.
- Landscape, immersive full-screen experience.
- Loads the live FoxPlay service over HTTPS.
- TV remote D-pad, OK/Enter and Back navigation through WebView.
- Keeps the existing website, game backend and phone-controller pairing.

## Build
From this directory, with Android SDK and Gradle 8.7 installed:

```bash
gradle --no-daemon assembleDebug
```

APK output: app/build/outputs/apk/debug/app-debug.apk

GitHub Actions builds the APK when android-tv/** changes. Download the FoxPlay-Android-TV-APK artifact from the successful workflow run.

This is a debug build for testing and sideloading, not a Play Store release.
