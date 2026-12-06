# MonoSave 1.0

**Save. Organize. Access later.**

An all-in-one Android **Video & Audio Downloader** and **Universal Link Saver** styled in a high-contrast OLED monochrome interface—with zero accounts, zero ads, and zero tracking.

---

## 📸 Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="public/assets/aistudio/b40c8806-2012-457f-9e01-478504bac4f1_d7da7e94.png" alt="MonoSave Video Downloader Showcase" width="260" /><br />
      <sub><b>Video &amp; Audio Downloader</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="public/assets/aistudio/e861040e-1bd8-4587-bceb-940b1dc8bb94_c571e639.png" alt="MonoSave Universal Link Saver Showcase" width="260" /><br />
      <sub><b>Universal Link Saver</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="public/assets/aistudio/17942012-2cfa-4626-b15c-ec40cca74f21_a551f37a.png" alt="MonoSave Tools Showcase" width="260" /><br />
      <sub><b>MonoSave Tools &amp; More</b></sub>
    </td>
  </tr>
</table>

---

## 🌟 Hero Features

- **Dual-Engine Media & Link Hub**: Download videos and audio tracks offline *or* save, preview, and organize web links from any app in one unified workspace.
- **Smart Video & Audio Quality Picker**: Choose **Video (MP4: 1080p HD, 720p, 480p, 360p)** or **Audio (MP3 / M4A)** streams per link before downloading.
- **Rich Visual Link Previews**: Automatically extracts each saved link's **title**, **thumbnail**, **description**, and **favicon**, displayed cleanly on monochrome cards.
- **Universal Organization System**: Group saved links with **nested collections**, **tags**, **favorites**, **reading statuses**, **personal notes**, **duplicate detection**, and a **broken link checker**.
- **Native Android Share Integration**: Share any URL directly from your browser, YouTube, Reddit, X, or social apps into MonoSave to **Save Link**, **Download Media**, or **Both**.
- **True OLED Monochrome UI**: Pure `#000000` black background, matte charcoal cards, crisp typography (`Plus Jakarta Sans` & `Inter`), and optional grayscale thumbnails.

---

## 📖 About MonoSave 1.0

**MonoSave 1.0** brings two everyday mobile workflows together inside a single cohesive Android application:

1. **Video & Audio Downloader**: Resolves streams from major media platforms and direct URLs, lets you pick exact video resolutions or audio formats, and stores everything locally with built-in playback and one-tap export to Gallery or Downloads.
2. **Universal Link Saver**: Captures web pages, articles, repositories, threads, and videos as rich visual bookmarks backed by persistent local Room storage—so nothing you save gets lost in open browser tabs.

---

## ✨ Complete Features

### 🎬 Video & Audio Downloader
- **Per-Link Format & Quality Selector**: Tabbed picker separating **Video (MP4)**, **Audio (MP3 / M4A)**, and **Other** streams with bitrate and resolution tags.
- **Download Presets**: Choose defaults in **Settings** (`Best Quality (MP4)`, `1080p HD (MP4)`, `720p (MP4)`, or `Audio Only (M4A / MP3)`).
- **On-Device Audio Extraction & Muxing**: Automatically extracts `.m4a` audio tracks from video streams and muxes adaptive video+audio streams using Android `MediaExtractor` and `MediaMuxer`.
- **Media Library & Built-In Previewer**: Filter saved downloads by **All, Video, Audio, Images, or PDFs**, play media in-app, multi-select for batch Favorite/Delete, and export/share anytime.
- **Link & Stream Tools Hub**: Includes **Extract Audio**, **URL & Stream Inspector** (redirect tracing + full stream list), **Link & Snippet Scanner**, and **Diagnostics**.

### 🔖 Universal Link Saver
- **Quick Save & Android Share Target**: Paste links directly or share URLs from any Android app via `ACTION_SEND`.
- **Automatic Link Preview**: Fetches website **title**, **description**, **thumbnail**, and **favicon** across YouTube, social apps, and web pages—automatically capturing a random frame from the video when a dedicated thumbnail image isn't available.
- **Custom Titles, Descriptions & Personal Notes**: Rename saved links, edit descriptions, and attach personal notes.
- **Smart Views & Reading Workflow**:
  - **Favorites**, **Recently Saved**, and **Recently Opened** (tracks open counts and timestamps).
  - **Reading Status** tracking (`Unread` → `Reading` → `Completed`).
  - **Archive & Trash** with one-tap restore, permanent delete, and Empty Trash.
- **Collections, Nested Subcollections & Tags**: Create folders and sub-folders (`parentId` hierarchy with breadcrumb navigation) and assign multiple labels/tags.
- **Smart Search, Filtering & Custom Sorting**:
  - Search across titles, URLs, descriptions, notes, tags, domains, and categories.
  - Filter by **Domain**, **Date Range** (`Any Time`, `Today`, `Last 7 Days`, `Last 30 Days`), **Category**, or **Tag**.
  - Sort by **Newest Saved**, **Oldest Saved**, **Recently Opened**, **Title A–Z**, **Domain A–Z**, or **Manual Order**.
- **Duplicate Detection & Broken Link Checker**: Prevents duplicate saves (normalizing tracking parameters like `utm_*`, `si`, `fbclid`) and checks individual or all links for HTTP reachability.
- **Automatic Categorization & Domain Recognition**: Automatically identifies well-known websites and suggests categories (`Video & Media`, `Development`, `Reading & Articles`, `Social`, `Audio & Music`, `Research & Docs`, `Design & Inspiration`, `Community`, `Shopping`, `General`).
- **Bulk Actions**: Multi-select links to bulk Favorite, Move to Collection, Add Tag, Set Reading Status, Archive/Restore, or Trash/Delete.

---

## 📱 Supported Apps & Platforms

### Video & Audio Downloader Supported Apps (16 Platforms + Direct URLs)

| App / Platform | Supported Domains | Supported Media |
| :--- | :--- | :--- |
| **TikTok** | `tiktok.com`, `vm.tiktok.com`, `vt.tiktok.com` | Watermark-free HD video, photo slides & audio |
| **YouTube** | `youtube.com`, `youtu.be`, `music.youtube.com` | 1080p / 720p / 480p / 360p MP4 video & M4A / MP3 audio |
| **Instagram** | `instagram.com`, `instagr.am` | Reels, videos & photos |
| **X (Twitter)** | `x.com`, `twitter.com`, `t.co` | High-bitrate MP4 videos, GIFs & images |
| **Spotify** | `open.spotify.com`, `spotify.link` | Track audio previews & cover artwork |
| **SoundCloud** | `soundcloud.com`, `on.soundcloud.com` | Direct MP3/audio tracks & artwork |
| **Reddit** | `reddit.com`, `redd.it`, `v.redd.it`, `i.redd.it` | Muxed MP4 video + audio & gallery images |
| **Facebook** | `facebook.com`, `fb.watch`, `fb.com` | Reels & public HD/SD videos |
| **Pinterest** | `pinterest.com`, `pin.it` | Video pins & full-resolution images |
| **Vimeo** | `vimeo.com`, `player.vimeo.com` | HD progressive MP4 video & audio |
| **Twitch** | `twitch.tv`, `clips.twitch.tv` | Clips & public media streams |
| **Weibo** | `weibo.com`, `weibo.cn`, `m.weibo.cn` | Post videos & photo streams |
| **Bilibili** | `bilibili.com`, `b23.tv` | Direct MP4 video & audio streams |
| **Threads** | `threads.net`, `threads.com` | Public video & photo posts |
| **Tumblr** | `tumblr.com` | Video & image posts |
| **Direct Media & Shortlinks** | `bit.ly`, `tinyurl.com`, any direct URL | Unwraps shortlinks & saves `.mp4`, `.mp3`, `.png`, `.jpg`, `.pdf` |

### Universal Link Saver Supported Apps & Sites
Works with **any valid web URL (`http://` / `https://`)**, with dedicated automatic site recognition & categorization for:
- **Social & Video**: YouTube, TikTok, Instagram, X, Facebook, Reddit, Threads, LinkedIn, Twitch, Vimeo, Weibo, Bilibili, Tumblr
- **Developer & Docs**: GitHub, Gist, Stack Overflow, Android Developers, Kotlin, Wikipedia, arXiv, Google Scholar, Notion, Google Docs
- **Reading & Design**: Medium, Substack, Dev.to, Hashnode, Pinterest, Figma, Dribbble, Behance
- **Audio & Shopping**: Spotify, SoundCloud, Amazon, eBay, Etsy, plus any general web article or bookmark

---

## 📥 Quick Download & Installation

1. Open the **Releases** page in this GitHub repository and select the **Latest** release.
2. Under **Assets**, download the latest APK file (for example, `MonoSave-v1.0.apk`).
3. On your Android device, tap the downloaded `.apk` file from your notification shade or **Files** app.
4. If prompted, enable **Install Unknown Apps**:
   - Open **Settings → Apps → Special app access → Install unknown apps** (or tap **Settings** directly on the prompt).
   - Select your browser or file manager and toggle **Allow from this source** on.
5. Tap **Install** and launch **MonoSave** from your app drawer.

---

## 🛠️ Tech Stack & Requirements

- **Minimum Android Version**: Android 7.0 (API 24)
- **Target Android SDK**: Android 16 (API 36)
- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, Edge-to-Edge `WindowInsets`
- **Storage & Sharing**: Room (`KSP`, Schema v2 with automatic migration), Preferences DataStore, Android `MediaStore` & `FileProvider`
- **Networking & Media**: OkHttp, Coil, Android `MediaExtractor` / `MediaMuxer`, `MediaMetadataRetriever`, `VideoView` / `MediaPlayer`
- **Build Toolchain**: Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, Temurin JDK `17`

---

## 📄 License

[![License: MIT](https://img.shields.io/badge/License-MIT-white.svg)](https://opensource.org/licenses/MIT)

Distributed under the **MIT License**. Free to inspect, build, and fork.
