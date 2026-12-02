# Nota — Local & Online Android Music Player

<p align="center">
  <img src="docs/nota-banner.jpg" alt="Nota — Liquid Glass Music Player" width="100%"/>
</p>

<p align="center">
  <a href="https://github.com/XelilovTh/Nota/actions/workflows/android-build.yml"><img src="https://img.shields.io/github/actions/workflow/status/XelilovTh/Nota/android-build.yml?style=for-the-badge&label=ci&color=18181b" alt="CI"/></a>
  <a href="https://github.com/XelilovTh/Nota/releases/latest"><img src="https://img.shields.io/github/v/release/XelilovTh/Nota?style=for-the-badge&label=release&color=1f2937" alt="Release"/></a>
  <a href="https://github.com/XelilovTh/Nota/releases/latest"><img src="https://img.shields.io/badge/android-8.0%2B%20(API%2026)-16a34a?style=for-the-badge" alt="Android 8.0+"/></a>
  <a href="#tech-stack"><img src="https://img.shields.io/badge/kotlin-jetpack%20compose-7c3aed?style=for-the-badge" alt="Kotlin"/></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-0f766e?style=for-the-badge" alt="GPL-3.0"/></a>
</p>

**Nota** is an offline-first and online-capable Android music player built with Kotlin, Jetpack Compose, AndroidX Media3, and a monochrome Liquid Glass interface. It brings your local audio library, server-free online music streaming, and word-synchronized lyrics together in one lightweight app.

**Your music, your storage.** Local tracks are scanned directly from Android MediaStore, while online streams can be cached progressively (`SimpleCache`) or saved offline either privately inside Nota or into your public `Music / Nota` folder.

**Synced lyrics & optional AI transcription.** Nota loads embedded tags, local `.lrc` files, and online lyrics (`BetterLyrics`, `LRCLIB`, `lyrics.ovh`), and translates lines without spending AI quota. For tracks without lyrics, you can optionally add your own **Gemini** or **Groq** API key to generate word-timed `.lrc` files saved to `Documents/Nota/Lyrics/`.

**Designed for everyday playback.** Includes a modal `NowPlaying` overlay with a circular arc seekbar, floating `MiniPlayer`, `LiquidGlassBottomBar`, custom & smart playlists (`Favorites`, `Most Played`, `Recently Played`), sleep timer, and a home-screen widget with synced lyrics and a real-time 4-bar audio equalizer.

---

## Download

Get the latest signed APK from [**GitHub Releases**](https://github.com/XelilovTh/Nota/releases/latest) and install it on Android 8.0 or newer.

> [!NOTE]
> Because Nota is distributed outside Google Play, **Google Play Protect** may show a standard *"unknown developer"* prompt on first install. Tap **More details → Install anyway** to proceed.

---

## Tech Stack

- **UI:** Kotlin, Jetpack Compose, Material 3, Haze (backdrop blur)
- **Media:** AndroidX Media3 (`ExoPlayer`, `SimpleCache`, `MediaSessionService`, `TeeAudioProcessor`)
- **Architecture:** Clean Architecture, MVVM, Hilt
- **Online:** NewPipe Extractor with Piped fallback

---

## Privacy

Nota has no account and no ads. Once a day it can send an anonymous ping (a random install ID and the app version) that powers the active-user count on the website and the update check; turn it off in **Settings → About → Anonymous usage stats**. Feedback you send from Settings goes to the developer. Online features talk to YouTube (search/streaming via NewPipe Extractor), Deezer (top charts), public lyrics services and, only with your own key, Google Gemini or Groq. Full policy: <https://nota-web-xi.vercel.app/privacy>

## Builds for F-Droid

The build flavour is chosen with a Gradle property:

```sh
./gradlew assembleRelease -Pnota.distribution=fdroid
```

`fdroid` builds need no signing config (F-Droid signs the APK), hide the in-app update notice (our GitHub APKs would not install over F-Droid's signature) and keep anonymous usage stats off until the user turns them on. The default is `github`. Store texts and screenshots live in `fastlane/metadata/android/`.

## License

Copyright (C) 2026 XelilovTh

Nota is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).

Nota uses [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0).

