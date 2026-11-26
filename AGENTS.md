# AGENTS.md — Nota AI Agent Playbook

Read this file **first** before modifying any code in `Nota`. Follow every rule below strictly so all agents (Claude, GPT, Gemini, Codex, Cursor, Antigravity) work consistently without breaking existing design or behavior.

## 1. Required Reading Order
1. `AGENTS.md` (this file)
2. `PROJECT_RULES.md` (build gates, git rules, permissions)
3. `docs/ARCHITECTURE.md` (exact package/module map & data flows)
4. `docs/DESIGN_SYSTEM.md` (Liquid Glass UI & `ui/theme/` token rules)

## 2. Non-Negotiable Code Rules
1. **Zero Hard-Coded Design Tokens**:
   - **NEVER** write `.dp`, `.sp`, or `Color(...)` outside `app/src/main/java/com/xelilovth/nota/ui/theme/`.
   - Always add/use tokens in `AppDimens` (`ui/theme/Dimens.kt`), `Color.kt`, `Type.kt`, `Shape.kt`.
   - Before committing, run:
     `rg -n "\.dp\b|\.sp\b|Color\(" app/src/main/java/com/xelilovth/nota/ --glob "!**/ui/theme/**"`
2. **Liquid Glass UI Consistency**:
   - All cards, bars, sheets, menus, and dialogs **must** use `GlassSurface`, `GlassBottomSheet`, `GlassDropdownMenu`, or `Dialog + GlassSurface(elevated = true, blurBackdrop = true)` from `ui/components/GlassComponents.kt` (never raw `ModalBottomSheet`, `DropdownMenu`, `AlertDialog`, or flat opaque `Surface` for modals/cards).
   - Screens hosting `GlassBottomSheet` (`NowPlayingScreen`, `PlaylistDetailScreen`, `LibraryScreen`) must provide a local `HazeState` (`hazeSource` on the screen content, `LocalHazeState` around the sheet) so backdrop blur works without self-loop bleed-through.
   - Respect `LocalBottomContentPadding` (`Theme.kt`) on scrollable lists and bottom sheets so content clears the floating `MiniPlayer` + `LiquidGlassBottomBar`.
3. **Architecture & DI**:
   - Clean Architecture + MVVM + Hilt (`data/` -> `domain/` -> `presentation/` + `ui/`).
   - ViewModels inject domain repositories/use cases, never Android `Context` directly (use repositories).
   - Always rethrow `kotlinx.coroutines.CancellationException` in `try/catch` blocks inside `suspend` functions.
4. **Build & Verification**:
   - Note: On the owner's Windows machine there is **no local Android SDK** (`ANDROID_HOME` / `local.properties` absent).
   - Verify static checks locally (`rg` token check, `git diff`) and push to GitHub Actions (`.github/workflows/android-build.yml`), which runs `./gradlew --no-daemon assembleDebug lint testDebugUnitTest`, `assembleRelease`, and `apksigner verify` on every `push` and `pull_request` to any branch.
   - If a connected phone is available via `adb devices`, test live UI/UX flows via `adb shell` (`screencap`, `uiautomator dump`, `logcat`).

## 3. Critical Architectural Guardrails (Do NOT Break These!)
- **NowPlaying Modal Overlay (`presentation/NotaApp.kt`)**:
  - `NowPlayingScreen` is a **single-`Animatable` (`playerOffsetY`) modal overlay** in `NotaApp.kt`, **NOT** a `NavHost` destination. Moving it back into `NavHost` causes swipe-down dismiss snap-back glitches.
  - Both root vertical drags and `LyricsSwipeHint` downward drags forward to `onVerticalDrag` / `onVerticalDragEnd` / `onVerticalDragCancel` in `NotaApp.kt`.
- **NowPlaying Layout Anchoring (`presentation/player/NowPlayingScreen.kt`)**:
  - Keep `Spacer(modifier = Modifier.height(AppDimens.PlayerControlsBottomSpacing))` below the Play/Pause `GlassSurface` and `Modifier.weight(1f)` on the Lyrics/Hint `Box`. Never use a `Modifier.weight(...)` spacer below Play/Pause, or expanding lyrics will shift the Play/Pause controls upward.
  - Progress seeking on the artwork is strictly limited to the circular arc track (`CircularArcPlayerArt`), not dragging on the inner album artwork.
- **MP3 / Audio Seek Precision (`data/media/PlaybackPlayerHolder.kt`)**:
  - Use `DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)` and `player.setSeekParameters(SeekParameters.EXACT)`.
  - **Do NOT** re-enable `Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING` — it conflicts with Xing/VBRI headers and causes inaccurate forward/backward seeks.
- **Online Streaming & Cache (`data/online/`, `data/media/StreamCacheHolder.kt`)**:
  - Online tracks use `nota://online/<videoId>` URIs and are resolved on-demand by `ResolvingDataSource.Factory` inside `StreamCacheHolder` (registered by `PlaybackRepositoryImpl` via `StreamCacheHolder.onlineUriResolver`). Never pass raw `nota://` URIs to `DefaultHttpDataSource` without `ResolvingDataSource`.
  - Offline downloads support `App Internal` (`filesDir/offline_tracks/<id>.m4a`) and `Music / Nota` (`MediaStore` `Music/Nota/`).
- **Lyrics, AI Transcription & Translation (`data/lyrics/LyricsRepositoryImpl.kt`)**:
  - **AI Lyrics Transcription** supports **Gemini (`gemini-2.5-flash`)** (`generateLyricsWithGemini`) and **Groq Whisper (`whisper-large-v3-turbo`)** (`generateLyricsWithGroq`) with Enhanced LRC (`<mm:ss.xx>`) word-level timestamps.
  - Tapping `Transcribe with AI` opens a provider chooser (`Gemini AI` / `Groq Whisper`) with automatic fallback to the other configured provider if the chosen one fails. Requires local/downloaded audio (`nota://` streams prompt the user to download offline first).
  - Non-instrumental AI-generated `.lrc` files are also saved to `Android/data/com.xelilovth.nota/files/gemini_lyrics/` and exported to `Documents/Nota/Lyrics/` (Android 10+).
  - **Lyrics translation** (`translateLyrics`) must **NOT** call Gemini (to save API quota). It uses the multi-tier free online chain (**Google Translate `gtx`** -> **Lingva** -> **MyMemory**) with `inFlightTranslations` deduplication, `translationMutex`, `600ms` request throttling, ~900-char chunking, and per-language disk/memory caching (`English`, `Russian`, `Azerbaijani`, `Turkish`).
  - LRC/TTML parsing (`LyricsParser.kt`) must strip any leaked inline `[mm:ss.xx]` or `<mm:ss.xx>` timestamp tags from displayed `Line.text` and `Word.text`.
- **Home & Smart Playlists (`presentation/home/`, `presentation/playlists/`)**:
  - `HomeViewModel` merges local library tracks with `offlineTracks` and `getCachedOnlineTracks()` (`allKnownTracks`) so online/downloaded tracks appear in `Recently Played`, `Favorites`, and `Most Played`.
  - `Favorites` and `Most Played` on Home use `CollapsibleHomeCollectionCard` (2 tracks when collapsed, expandable via header or `Show all (N)`).
  - `Favorites` and `Most Played` cards in `PlaylistsScreen` open `PlaylistDetailScreen` (auto-playlist route) showing the track list rather than immediately starting playback.
  - `Most Played` is sorted by cumulative listening time (`totalListeningMs`), not simple click count.
