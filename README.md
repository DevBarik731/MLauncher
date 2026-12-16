# MLauncher

A minimalist custom Android launcher built with **Kotlin** and **Jetpack Compose**, inspired by modern Android setups, and KLWP layouts. It pairs deep dark surfaces with muted pastel accents, rounded cards, and gesture-first navigation without requiring root.

## Features

- **Artwork & Clock Card:** Shows the day and ordinal date over a minimalist dusk backdrop or 5 selectable artwork presets (long-press to switch), and smoothly toggles to a live tabular digital clock on tap.
- **Minimalist Bento Home Screen:**
  - **Text Shortcut Column:** 5 customizable lowercase app shortcuts.
  - **Greeting / Stats Card:** Tap to toggle between a personal greeting and battery/app stats; long-press to customize your name.
  - **Battery Capsule Widget:** Animated vertical battery meter with a tap shortcut to system battery usage.
  - **Petal Quick Grid:** 2x2 rounded shortcut tiles; long-press any tile or text slot to reassign its app.
- **In-Window App Drawer:** Swipe up from the Home screen (while preserving system bottom-edge gestures) to open a finger-tracked, single-column app drawer with sticky search, deterministic pastel initial tiles, and long-press **App Info**.
- **Native Launcher Integration:** Configured with `MAIN` / `HOME` / `DEFAULT` intent filters and backed by **Jetpack DataStore** for persistent customization.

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
app/build/outputs/apk/debug/app-debug.apk
```

Install onto a connected device via ADB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Credits

- **Theme & Artwork:** Home screen visual aesthetic, color palette inspiration, and curated artwork presets are credited to [modkavartini/klwp](https://github.com/modkavartini/klwp).

