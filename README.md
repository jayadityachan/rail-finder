# Rail Finder

Native Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **Haze 2.3.0** liquid glass effects.

- **Package:** `com.railfinder`
- **SDK:** `minSdk = 28`, `targetSdk = 35`, `compileSdk = 37.1`
- **Architecture:** Clean MVVM (`data`, `domain`, `ui`) — see [SPEC.md](SPEC.md)

## Features
- 3-station live tracking spotlight (**Previous**, **Current**, **Approaching**)
- Horizontally scrollable route corridor timeline
- **Live Track** / **Table View** segmented toggle
- **Day / Night** mode with authentic headlamp/window **Night Glow** accents
- Four Indian Railways liveries: **Vande Bharat**, **Tejas Rajdhani**, **Shatabdi**, and **Maharajas' Express**
- Automatic debug APK builds via GitHub Actions (`.github/workflows/build-apk.yml`)

## Build

```bash
./gradlew assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`
