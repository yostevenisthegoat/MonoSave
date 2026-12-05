# MonoSave (`Mono`)

**Save. Organize. Access later.**

A privacy-first, strictly local Android media saver, public link resolver, and offline file utility suite styled in a high-contrast OLED monochrome interface.

---

## 📖 About The App

**MonoSave** (installed as **Mono** on your home screen) brings together direct link downloading, shortlink unwrapping, and native offline image & PDF utilities inside a single distraction-free Android workspace—with **zero accounts**, **zero ads**, and **zero tracking**.

All saved videos, audio tracks, images, and PDFs remain stored locally on your device, with instant previews, favorites pinning, batch management, and one-tap export to your device's Gallery or Downloads folder.

---

## ✨ Core Features

- **OLED Monochrome Experience**: Pure black `#000000` canvas, matte charcoal cards, crisp geometric typography (`Plus Jakarta Sans` & `Inter`), and optional grayscale preview thumbnails.
- **Public Link Parsing & Custom Server Support**:
  - Downloads direct media links (`.mp4`, `.webm`, `.mov`, `.mp3`, `.m4a`, `.wav`, `.png`, `.jpg`, `.webp`, `.pdf`), public Reddit media, and OpenGraph/oEmbed streams.
  - Supports an optional self-hosted Cobalt-compatible **Custom Server URL** in **Settings** for protected social platform streams.
  - Registers as an Android **Share Target** (`ACTION_SEND`) so you can share links directly from other apps into MonoSave.
- **16+ Supported Platform Profiles**: Official monochrome brand tiles and URL templates for **TikTok, YouTube, Instagram, X, Spotify, SoundCloud, Reddit, Facebook, Pinterest, Vimeo, Twitch, Weibo, Bilibili, Threads, Tumblr**, and **Direct Media / Shortlinks**.
- **Built-In Offline Utility Suite**:
  - **Shortlink & Media URL Resolver**: Traces multi-hop HTTP redirects, decodes Base64/wrapped destination query targets, and lists discovered media streams.
  - **Image Converter & Resizer**: Converts between **WebP, JPG, and PNG** with adjustable quality and resolution scaling using the zero-permission Android Photo Picker.
  - **Images to PDF**: Combines multiple photos into **A4 Portrait** or **Fit-to-Image** PDFs with page reordering.
  - **PDF to Images**: Renders PDF pages natively and exports selected pages as crisp **PNG, JPG, or WebP** files.
- **Library, Favorites & In-App Previewer**:
  - Strictly local **Room** database and **DataStore** preferences.
  - Filter by **All, Video, Audio, Images, or PDFs**, multi-select batch Favorite/Delete, search across titles & platforms, and preview images, videos, audio tracks, or multi-page PDFs right inside the app.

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
- **Local Persistence**: Room (`KSP`), Preferences DataStore, Android `MediaStore` & `FileProvider`
- **Networking & Media**: OkHttp, Coil, native Android `Bitmap` / `PdfDocument` / `PdfRenderer` / `MediaMetadataRetriever`
- **Build Toolchain**: Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, Temurin JDK `17`

---

## 📄 License

[![License: MIT](https://img.shields.io/badge/License-MIT-white.svg)](https://opensource.org/licenses/MIT)

Distributed under the **MIT License**. Free to inspect, build, and fork.
