# MLauncher

A minimalist custom Android launcher built with **Kotlin** and **Jetpack Compose**, inspired by modern Android setups and KLWP layouts. It combines clean rounded widgets, customizable themes, and gesture-first navigation without requiring root.

## Screenshots

| | | |
| :---: | :---: | :---: |
| ![Demo 1](demo/demo1.jpg) | ![Demo 2](demo/demo2.jpg) | ![Demo 3](demo/demo3.jpg) |
| ![Demo 4](demo/demo4.jpg) | ![Demo 5](demo/demo5.jpg) | ![Demo 6](demo/demo6.jpg) |

## Gestures

- **Swipe Up (Home):** Open the in-window app drawer (preserves system bottom-edge navigation).
- **Swipe Down / Back / Tap Scrim (App Drawer):** Close the drawer (Back dismisses the keyboard first if open).
- **Long-Press Empty Home Space:** Open Home Settings (themes, blur sliders, and widget toggles).
- **Widget Interactions:**
  - **Artwork Card:** Tap to switch between Day/Date and Digital Clock; long-press to choose artwork.
  - **Shortcut List & Petal Grid:** Tap to launch an app; long-press a slot to reassign it.
  - **Greeting Card:** Tap to toggle Greeting / Stats; long-press to rename.
  - **Screen Time & Battery Capsule:** Tap to open Digital Wellbeing (or Usage Access) and Battery Usage.
  - **App Drawer Apps:** Tap to launch; long-press for **App Info**.

## Features

- **Artwork & Clock Card:** Displays the day and date over a minimalist dusk backdrop or curated artwork (tap to toggle a live digital clock, long-press to pick artwork, rotates hourly).
- **Screen Time Card:** Shows today's total screen time locally using `UsageStatsManager`, with a tap shortcut to Digital Wellbeing or Usage Access settings.
- **Minimalist Bento Home Screen:**
  - **Text Shortcut Column:** 5 customizable lowercase app links.
  - **Greeting / Stats Card:** Tap to toggle between a greeting and battery/app stats; long-press to edit your name.
  - **Battery Capsule Widget:** Vertical battery indicator linking to system battery usage.
  - **Petal Quick Grid:** 2x2 rounded shortcut tiles; long-press any tile or text slot to reassign its app.
- **Home Settings (Long-Press Empty Space):**
  - **6 Themes:** Base Dark, Base Light, Dark Coffee, Monochrome, Dynamic Dark, and Dynamic Light (extracted from the device wallpaper).
  - **Personalization:** Independent Wallpaper Blur and Artwork Blur sliders.
  - **Widgets:** Show or hide individual Home Screen widgets.
- **In-Window App Drawer:** Swipe up from the Home screen (preserving system bottom-edge gestures) for a finger-tracked app list with sticky search, deterministic monogram tiles, and long-press **App Info**.
- **Native Launcher Integration:** Configured with `MAIN` / `HOME` / `DEFAULT` intent filters and backed by **Jetpack DataStore**.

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

