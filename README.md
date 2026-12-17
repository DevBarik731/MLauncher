# MLauncher

A minimalist custom Android launcher built with **Kotlin** and **Jetpack Compose**, inspired by modern Android setups and KLWP layouts. It combines clean rounded widgets, customizable themes, and gesture-first navigation without requiring root.

## Screenshots

| | | |
| :---: | :---: | :---: |
| ![Demo 1](demo/demo1.jpg) | ![Demo 2](demo/demo2.jpg) | ![Demo 3](demo/demo3.jpg) |
| ![Demo 4](demo/demo4.jpg) | ![Demo 5](demo/demo5.jpg) | ![Demo 6](demo/demo6.jpg) |

## Gestures

- **Swipe Left / Right (Home):** Switch between the optional **Screen Time** page (left), primary Home screen, and **Music Player** page (right).
- **Swipe Up (Home):** Open the app drawer (preserves bottom-edge system navigation).
- **Swipe Down / Back / Tap Scrim (App Drawer):** Close the drawer (Back hides the keyboard first).
- **Long-Press Empty Space (Home):** Open Home Settings.
- **Tap / Long-Press:**
  - **Artwork Card:** Toggle Day/Date ↔ Clock · Pick artwork
  - **Shortcut List & Petal Grid:** Launch app · Reassign slot
  - **Greeting Card:** Toggle Greeting ↔ Stats · Edit name
  - **Screen Time & Battery:** Open Digital Wellbeing / Usage Access or Battery Usage
  - **Music Progress Bar:** Tap or drag to seek within the active track
  - **App Drawer Item:** Launch app · Open **App Info**

## Features

- **Home Screen Widgets:** Artwork & Clock card (scheduled dynamic artwork rotation), local Screen Time (`UsageStatsManager`), 5 text shortcuts, Greeting/Stats card, Battery capsule, and a 2x2 Petal quick grid.
- **Screen Time Page (Optional Left Page):** Local daily total vs. yesterday, hourly distribution, 7-day trend, and top 5 apps with monogram tiles.
- **Music Player Page (Right Page):** Live media-session integration with square album art, interactive seek bar, Previous / Play-Pause / Next controls, playback-synced Bongo Cat animation, and optional **Dynamic Artwork Colors** extracted from album art.
- **Home Settings:** 6 themes (*Base Dark*, *Base Light*, *Dark Coffee*, *Monochrome*, *Dynamic Dark*, *Dynamic Light*), Wallpaper & Artwork blur (`0–30 dp`), scheduled artwork rotation (`30 min–12 hr`), widget visibility switches, and Screen Time / Music Player toggles.
- **App Drawer:** Finger-tracked vertical list with sticky search and deterministic monogram tiles.
- **Native Integration:** Standard `MAIN` / `HOME` / `DEFAULT` launcher intent filters backed by **Jetpack DataStore**.

## Tech Stack

- **Language & UI:** Kotlin 2.1, Jetpack Compose, Material 3
- **Persistence & Async:** DataStore Preferences, Kotlin Coroutines & StateFlow
- **Android SDK:** `minSdk 26`, `compileSdk 35`, `targetSdk 35`
- **Build:** Gradle 8.11.1 (runs with JDK 21 via `org.gradle.java.home`)

## Building

```bash
./gradlew assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/MLauncher-debug.apk
```

Install onto a connected device via ADB:

```bash
adb install -r app/build/outputs/apk/debug/MLauncher-debug.apk
```

## Credits

- **Theme & Artwork:** Home screen visual aesthetic, color palette inspiration, and curated artwork presets are credited to [modkavartini/klwp](https://github.com/modkavartini/klwp).

