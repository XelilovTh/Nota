# Nota Architecture

This document maps Nota's codebase, data flows, and critical design decisions so any developer or AI agent can navigate and modify the project safely.

## 1. Layering & Package Map

```
com.xelilovth.nota
├── data/
│   ├── lyrics/        LyricsParser.kt, LyricsRepositoryImpl.kt
│   ├── media/         AudioMediaStore.kt, MediaStoreScanner.kt, PlaybackNavigation.kt,
│   │                  PlaybackPlayerHolder.kt, PlaybackService.kt, PlaybackStateMapper.kt,
│   │                  SleepTimerManager.kt, StreamCacheHolder.kt
│   ├── online/        NewPipeDownloader.kt, OnlineMusicRepositoryImpl.kt
│   └── repository/    CustomPlaylistRepositoryImpl.kt, LibraryRepositoryImpl.kt,
│                      PlaybackRepositoryImpl.kt, SettingsRepositoryImpl.kt
├── di/                DispatcherModule, LibraryModule, LyricsModule, OnlineModule,
│                      PlaybackModule, PlaylistModule, SettingsModule
├── domain/
│   ├── model/         AppSettings, AutoPlaylist, CustomPlaylist, DeleteTrackResult,
│   │                  PlaybackState, Track, TrackLyrics, TrackMetadataOverride, TrackSearch
│   ├── repository/    CustomPlaylistRepository, LibraryRepository, LyricsRepository,
│   │                  PlaybackRepository, SettingsRepository
│   └── usecase/       CycleRepeatModeUseCase, ObserveTracksUseCase, PlayTrackUseCase,
│                      ScanLibraryUseCase, SeekToUseCase, SkipNextUseCase,
│                      SkipPreviousUseCase, TogglePlayPauseUseCase, ToggleShuffleUseCase
├── presentation/
│   ├── NotaApp.kt     Root shell, NavHost, MiniPlayerHost, LiquidGlassBottomBar, Modal Player Overlay
│   ├── AppRoute.kt    Route constants & bottom tab definitions
│   ├── home/          HomeScreen, HomeViewModel
│   ├── library/       LibraryScreen, LibraryViewModel
│   ├── player/        NowPlayingScreen, MiniPlayer, LyricsPanel, LyricsUiState, PlayerViewModel
│   ├── playlists/     PlaylistsScreen, PlaylistDetailScreen, AddToPlaylistSheet, PlaylistsViewModel
│   ├── search/        SearchScreen
│   └── settings/      SettingsScreen, SleepTimerScreen, SettingsViewModel
├── ui/
│   ├── components/    GlassComponents (GlassSurface, GlassBottomSheet, GlassDropdownMenu),
│   │                  LiquidGlassBottomBar, OfflineDownloadDialog, TrackArtwork
│   └── theme/         Color.kt, Dimens.kt, Shape.kt, Theme.kt, Type.kt
└── widget/            NotaWidgetProvider.kt
```

## 2. Playback & Seek Pipeline (`data/media/`)
- **`PlaybackPlayerHolder.kt`**:
  - Configures `DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)` (without `Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING`, which breaks Xing/VBRI VBR MP3 seeking).
  - Sets `player.setSeekParameters(SeekParameters.EXACT)` on `ExoPlayer` so seeks land on the exact requested frame instead of drifting earlier/later.
- **`PlaybackService.kt`**: Plain Android `Service` (not `MediaSessionService`) that owns a Media3 `MediaSession` and manages its own foreground notification via `MediaStyleNotificationHelper.MediaStyle` + `ServiceCompat.startForeground` (Previous / Play-Pause / Next actions). Do not migrate it to `MediaSessionService`: its internal notification manager conflicted with manual `startForeground`.
- **`AudioEqualizerAnalyzer.kt`**: `TeeAudioProcessor.AudioBufferSink` installed in `PlaybackPlayerHolder`'s audio sink; derives 4 smoothed band levels from decoded PCM (no `RECORD_AUDIO` permission) for the home-screen widget equalizer.
- **`StreamCacheHolder.kt` & `OnlineMusicRepositoryImpl.kt`**:
  - `StreamCacheHolder` configures `SimpleCache` (`100–2048 MB`) and wraps `DefaultDataSource` with `ResolvingDataSource.Factory` so `nota://online/<videoId>` URIs are resolved on-demand on ExoPlayer's loader thread (including queue pre-buffering) while caching by the stable `nota://` key.
  - `OnlineMusicRepositoryImpl` uses NewPipe Extractor + Piped fallbacks for search/stream resolution and supports offline downloads to `App Internal` (`filesDir/offline_tracks/<id>.m4a`) or `Music / Nota` (`MediaStore`).
- **`PlaybackRepositoryImpl.kt`**: Bridges Media3 `Player` state (`PlaybackStateMapper`) with domain `StateFlow<PlaybackState>`, listening-time tracking, `addRecentTrack` recording, and `Recently Played` / `Most Played` stats.

## 3. Navigation & Modal Player (`presentation/NotaApp.kt`)
- **Bottom Tabs (`NavHost`)**: `Home`, `Playlists`, `Search`, `Library`, plus detail/settings routes (`PlaylistDetail`, `Settings`, `SleepTimer`).
- **Floating Chrome**: `MiniPlayerHost` + `LiquidGlassBottomBar` sit in a bottom-aligned `Column` over `NavHost`, sharing a `HazeState` backdrop.
- **Modal `NowPlayingScreen` Overlay**:
  - Controlled by `isPlayerOpen` (`rememberSaveable`) and a single `Animatable` (`playerOffsetY`) inside `BoxWithConstraints`.
  - **Not inside `NavHost`**: Using a single `Animatable` eliminates the snap-back race condition between `NavHost` exit transitions and screen-level drag offsets.
  - `BackHandler(enabled = isPlayerOpen)` closes the overlay smoothly.
  - Both the root `NowPlayingScreen` container and `LyricsSwipeHint` forward downward drags to `onVerticalDrag` / `onVerticalDragEnd` / `onVerticalDragCancel`.
- **Navigation rule — `navigateSingle(route)` only**: Because the player overlay sits above the `NavHost`, the back stack is unchanged while it is open. Every push onto the back stack must use `NavController.navigateSingle(route)` (`popUpTo(route) { inclusive = true }` + `launchSingleTop`) so a destination exists at most once; a plain `navigate(route)` from the player stacked duplicate Settings / Sleep Timer screens and Back kept reopening them. Only bottom-bar tab switches use their own `saveState` / `restoreState` options.
- **Orientation**: `MainActivity` is locked to portrait (the floating chrome and player are designed for a tall viewport).

## 4. Lyrics & Translation Pipeline (`data/lyrics/`)
- **`LyricsParser.kt`**:
  - Parses TTML (`fromTtml`), Enhanced LRC (`<mm:ss.xx>` word-level sync), standard `[mm:ss.xx]` LRC, and plain lyrics.
  - Strips any residual `[mm:ss.xx]` or `<mm:ss.xx>` tags from `LyricLine.text` and `LyricWord.text` so raw timestamps never render in the UI.
- **`LyricsRepositoryImpl.kt`**:
  - **Fetch order**: In-memory cache -> disk cache (`filesDir/lyrics_cache/<trackId>.json`) -> `BetterLyrics` -> `LRCLIB` -> `lyrics.ovh`.
  - **AI Audio Transcription**: Supports **Gemini** (`generateLyricsWithGemini`; model chain `gemini-3.1-flash-lite` → `gemini-3-flash-preview` → `gemini-3.5-flash`, 503/429/500 retried once after 4 s, 404 skips to the next model, 400/401/403 stop; key sent as `x-goog-api-key`, `thinkingLevel: low`) and **Groq Whisper (`whisper-large-v3-turbo`)** (`generateLyricsWithGroq`, `verbose_json` word+segment timestamps) to generate Enhanced LRC. **Hybrid** (`generateLyricsHybrid`, offered when both keys are saved): Gemini text + Whisper word timings aligned by `WhisperAlignment` (weighted LCS, ≥50% of words must match, otherwise the Whisper result, then the Gemini one, is used; source `LyricsSource.HYBRID`). Users choose the provider via `Choose AI provider` (with automatic fallback to the other configured key) and non-instrumental `.lrc` outputs are saved to `Android/data/com.xelilovth.nota/files/gemini_lyrics/` and `Documents/Nota/Lyrics/` (API 29+). Never auto-runs without user action.
  - **Translation (`translateLyrics`)**:
    - **Does NOT use Gemini** (preserves Gemini API quota).
    - Checks per-language cache (`LyricLine.translations[targetLanguage]`) first.
    - Deduplicates concurrent requests (`inFlightTranslations`), serializes remote calls (`translationMutex`), throttles (`600ms` min interval), and batches lines into ~900-char chunks.
    - Multi-tier online fallback chain: **Google Translate (`translate.googleapis.com`, `client=gtx`)** -> **Lingva (`lingva.ml`, `lingva.lunar.icu`)** -> **MyMemory (`api.mymemory.translated.net`)**.
    - Supported target languages: `English`, `Russian`, `Azerbaijani`, `Turkish`.

## 5. Playlists & Listening Stats
- **Auto-Playlists (`AutoPlaylist`)**:
  - `FAVORITES`: All tracks marked favorite.
  - `MOST_PLAYED`: Sorted by cumulative listening duration (`totalListeningMs`), not tap count.
- Both `Favorites` and `Most Played` cards in `PlaylistsScreen` navigate to `PlaylistDetailScreen` instead of immediately hijacking playback.
