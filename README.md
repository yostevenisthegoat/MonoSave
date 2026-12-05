# MonoSave (`Mono`)

**Save. Organize. Access later.**

A fast, clean Android video, audio, and media downloader with built-in stream inspection and local organization, styled in a high-contrast OLED monochrome interface.

---

## 📖 About The App

**MonoSave** (installed as **Mono** on your home screen) connects directly to live online extraction resolvers so you can save videos, audio tracks, photos, and files from your favorite platforms into a clean, distraction-free Android library—with **zero accounts**, **zero ads**, and **zero tracking**.

All saved videos, audio tracks, and images remain accessible on your device with built-in playback, favorites pinning, batch management, and one-tap export to your device's Gallery or Downloads folder.

---

## ✨ Core Features

- **OLED Monochrome Experience**: Pure black `#000000` canvas, matte charcoal cards, crisp geometric typography (`Plus Jakarta Sans` & `Inter`), and optional grayscale preview thumbnails.
- **Online Multi-Platform Extraction**:
  - Resolves and downloads watermark-free TikTok videos & slides, YouTube HD MP4 & audio streams, X/Twitter videos & photos, Reddit videos & galleries, Vimeo MP4s, Bilibili streams, SoundCloud tracks, Spotify previews, Instagram/Threads/Facebook/Pinterest media, and direct media links.
  - Supports **Best Quality (MP4)**, **1080p HD**, **720p**, and **Audio Only (M4A / MP3)** quality presets, plus an optional per-link stream picker and an optional custom remote extractor endpoint in **Settings**.
  - Registers as an Android **Share Target** (`ACTION_SEND`) so you can share links directly from other apps into MonoSave.
- **16+ Supported Platform Profiles**: Official monochrome brand icons and quick URL templates for **TikTok, YouTube, Instagram, X, Spotify, SoundCloud, Reddit, Facebook, Pinterest, Vimeo, Twitch, Weibo, Bilibili, Threads, Tumblr**, and **Direct Media / Shortlinks**.
- **Link & Stream Tools**:
  - **Extract Audio**: Quickly save the audio stream from supported video or music URLs.
  - **URL & Stream Inspector**: Traces HTTP redirects, unwraps embedded links, inspects metadata, and lists every discovered video/audio/photo stream.
  - **Link & Snippet Scanner**: Extracts clean URLs from pasted messages or text blocks.
  - **Diagnostics**: Verifies online connectivity, remote endpoint configuration, and local cache usage.
- **Library, Favorites & In-App Previewer**:
  - Filter by **All, Video, Audio, Images, or PDFs**, multi-select batch Favorite/Delete, search across titles & platforms, and play videos or audio tracks right inside the app.

---

## 📥 Quick Download & Installation

1. Open the **Releases** page in this GitHub repository and select the **Latest** release.
2. Under **Assets**, download the latest APK file (for example, `MonoSave-v1.0.apk`).
3. On your Android device, tap the downloaded `.apk` file from your notification shade or **Files** app.
4. If prompted, enable **Install Unknown Apps**:
   - Open **Settings → Apps → Special app access → Install unknown apps** (or tap **Settings** directly on the prompt).
   - Select your browser or file manager and toggle **Allow from this source** on.
5. Tap **Install** and launch **Mono** from your app drawer.

---

## 🛠️ Tech Stack & Requirements

- **Minimum Android Version**: Android 7.0 (API 24)
- **Target Android SDK**: Android 16 (API 36)
- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, Edge-to-Edge WindowInsets
- **Storage & Sharing**: Room (`KSP`), Preferences DataStore, Android `MediaStore` & `FileProvider`
- **Networking & Media**: OkHttp, Coil, Android `MediaExtractor` / `MediaMuxer`, `MediaMetadataRetriever`, `VideoView` / `MediaPlayer`
- **Build Toolchain**: Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, Temurin JDK `17`

---

## 📄 License

[![License: MIT](https://img.shields.io/badge/License-MIT-white.svg)](https://opensource.org/licenses/MIT)

Distributed under the **MIT License**. Free to inspect, build, and fork.
