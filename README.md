<div align="center">

<img src="https://raw.githubusercontent.com/Tarikul-Islam-Anik/Animated-Fluent-Emojis/master/Emojis/Objects/Magnifying%20Glass%20Tilted%20Right.png" alt="Magnifying Glass" width="100" height="100" />

# AppLanguage Detector
**A Next-Gen Android Application to uncover the exact frameworks and languages powering the apps on your device.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF.svg?style=for-the-badge&logo=kotlin)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-36-3DDC84.svg?style=for-the-badge&logo=android)](https://developer.android.com/)
[![Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4.svg?style=for-the-badge&logo=jetpack-compose)](#)

<br/>

<img src="https://raw.githubusercontent.com/Tarikul-Islam-Anik/Animated-Fluent-Emojis/master/Emojis/Smilies/Robot.png" alt="Robot Emoji" width="50" height="50" /> **Detect Flutter, React Native, Unity, Xamarin, Godot, KMP, and more—instantly.**

</div>

---

## ✨ Features

- 🕵️ **Deep APK Inspection:** Reads source directory architectures on-the-fly to unearth `.so` libraries and hidden metadata.
- 🚀 **High Performance:** Utilizing Kotlin coroutines & Dispatchers.IO to search through hundreds of system and user apps in milliseconds without freezing the UI.
- 🎨 **Glassmorphic Dark Theme:** Built completely with **Jetpack Compose**, featuring vibrant cyan/purple gradients and modern typography.
- 🎯 **Confidence Scores:** Computes a confidence percentage and provides a checklist of the exact "Technical Markers" found during detection. 

---

## 🛠 Tech Stack

| Technology | Description |
|---|---|
| **Language** | Kotlin 2.2.10 |
| **Framework** | Android SDK 36 |
| **UI System** | Jetpack Compose (Material 3) |
| **Architecture** | Modern Android Development (MAD) |
| **Navigation** | `androidx.navigation:navigation-compose` |

---

## 🧠 Under The Hood

AppLanguage Detector operates by obtaining the specific `ApplicationInfo.sourceDir` (the APK address) of an installed app, enabled by the `QUERY_ALL_PACKAGES` permission. 

Through the `FrameworkDetector.kt` engine, it unzips the APK and scans the `lib/` and `assets/` directories against a curated dictionary of engine signatures:
- `libflutter.so` ➔ **Flutter** (Dart)
- `libreactnativejni.so` ➔ **React Native** (JS/TS)
- `libunity.so` ➔ **Unity 3D** (C#)
- `libmonodroid.so` ➔ **Xamarin** (.NET)
- `libgodot_android.so` ➔ **Godot** (GDScript/C++)

---

## 🚀 Getting Started

### Prerequisites
- **Android Studio** (Jellyfish or newer recommended).
- A physical Android device or Emulator running API 24 or higher.

### Installation
1. Clone or open the directory in Android Studio.
   ```bash
   cd app_language
   ```
2. Wait for **Gradle Sync** to finish downloading dependencies.
3. Select your device/emulator in the toolbar.
4. Click ▶️ **Run 'app'** (`Shift + F10`).
5. **Grant permissions** (if prompted by OS) to allow query listing of packages.

---

## 💡 Previews

<div align="center">
  <img src="https://raw.githubusercontent.com/Tarikul-Islam-Anik/Animated-Fluent-Emojis/master/Emojis/Objects/Mobile%20Phone%20with%20Arrow.png" alt="Mobile Run" width="40" height="40" /> 
  <br/>
  <i>(UI showcases a smooth, searchable layout of apps and interactive Detail Cards when tapped).</i>
</div>

---

<p align="center">
  Built with ❤️ using pure Kotlin and Jetpack Compose.
</p>
