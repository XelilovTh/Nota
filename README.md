<div align="center">

# Nota

**Offline-first & online-capable Android music player with a custom Liquid Glass UI.**

[![Release](https://img.shields.io/github/v/release/XelilovTh/Nota?style=for-the-badge&color=111111&labelColor=222222)](https://github.com/XelilovTh/Nota/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-111111?style=for-the-badge&logo=android&logoColor=white)](https://github.com/XelilovTh/Nota/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-111111?style=for-the-badge&logo=kotlin&logoColor=white)](#tech-stack)
[![Build](https://img.shields.io/github/actions/workflow/status/XelilovTh/Nota/android-build.yml?style=for-the-badge&color=111111&label=CI)](https://github.com/XelilovTh/Nota/actions)

<br/>

[Download Latest APK](https://github.com/XelilovTh/Nota/releases/latest) · [Report a Bug](https://github.com/XelilovTh/Nota/issues)

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center"><b>Home</b></td>
    <td align="center"><b>Now Playing</b></td>
    <td align="center"><b>Synced Lyrics</b></td>
    <td align="center"><b>Online Search</b></td>
    <td align="center"><b>Playlists</b></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="Home screen" width="180"/></td>
    <td><img src="docs/screenshots/now-playing.png" alt="Now Playing screen" width="180"/></td>
    <td><img src="docs/screenshots/lyrics.png" alt="Synced & translated lyrics" width="180"/></td>
    <td><img src="docs/screenshots/online-search.png" alt="Online music search" width="180"/></td>
    <td><img src="docs/screenshots/playlists.png" alt="Playlists screen" width="180"/></td>
  </tr>
</table>

---

## Features

| | |
| :--- | :--- |
| **Local & Offline Library** | Fast MediaStore scanning, folder filters, duplicate finder, tag editing, and smart sorting. |
| **Online Streaming** | Search and stream music with NewPipe Extractor + Piped fallbacks, configurable stream cache, and offline downloads to private app storage or `Music / Nota`. |
| **Synced & Word-Level Lyrics** | Embedded tags, `.lrc` import, online lookup (`BetterLyrics`, `LRCLIB`, `lyrics.ovh`), and multi-tier translation (`English`, `Russian`, `Azerbaijani`, `Turkish`). |
| **AI Transcription (Optional)** | Generate word-synced Enhanced LRC from downloaded audio using **Gemini** or **Groq Whisper** with automatic `.lrc` export to `Documents/Nota/Lyrics/`. |
| **Liquid Glass Interface** | Dark & Light glassmorphism, breathing ambient artwork backdrop, floating `MiniPlayer`, draggable `LiquidGlassBottomBar`, and `GlassBottomSheet` overlays. |
| **Home Widget & Sleep Timer** | Real-time 4-bar audio-reactive equalizer widget with synced lyrics, Media3 background service, and configurable sleep timer. |

---

## Download & Install

1. Download the latest signed APK from [**GitHub Releases**](https://github.com/XelilovTh/Nota/releases/latest).
2. Open the APK on your Android device (`Android 8.0+`).
3. If **Google Play Protect** shows a standard *"unknown developer"* prompt for sideloaded APKs, tap **More details → Install anyway**.

> **Optional AI Lyrics:** Open **Settings → Lyrics & AI → AI Lyrics API Keys** and add your own **Gemini** and/or **Groq** key to transcribe downloaded tracks into word-synced `.lrc` files.

---

## Tech Stack

- **UI:** Kotlin, Jetpack Compose, Material 3, Haze (backdrop blur)
- **Media:** AndroidX Media3 (`ExoPlayer`, `SimpleCache`, `MediaSessionService`, `TeeAudioProcessor`)
- **Architecture:** Clean Architecture, MVVM, Hilt
- **Online:** NewPipe Extractor, Piped HTTP fallback
