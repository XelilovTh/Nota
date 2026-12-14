# Nota Design System (Liquid Glass)

## Golden Rule
**All** colors, typography styles, shapes, and dimensions **must** live in `app/src/main/java/com/xelilovth/nota/ui/theme/`.
Never hardcode `.dp`, `.sp`, or `Color(...)` in screens or components.

## 1. Theme & Tokens (`ui/theme/`)
- **`Dimens.kt` (`AppDimens`)**:
  - Screen & card spacing: `ScreenPadding` (`20.dp`), `ElementSpacing` (`8.dp`), `SectionSpacing` (`16.dp`), `CardPadding` (`16.dp`), `RowVerticalPadding` (`10.dp`)
  - Floating bottom chrome: `FloatingNavHorizontalPadding`, `FloatingNavBottomPadding`, `FloatingNavInnerPadding`, `FloatingMiniPlayerHeight`, `FloatingMiniPlayerGap`, `MiniPlayerPadding`
  - Player layout: `PlayerArtworkFraction` (`0.78f`), `PlayerArtworkSize`, `PlayerControlSpacing`, `PlayerControlsBottomSpacing` (`44.dp`), `PlayerBottomSafePadding` (`32.dp`), `PlayButtonSize`, `SwipeDismissThreshold`, `LyricsDragThreshold`, `LyricsScrubberHeight`
  - Lyrics typography/spacing: `LyricsLineSpacing`, `LyricsContentVerticalPadding`, `LyricsContentHorizontalPadding`, `LyricsWordHorizontalPadding`, `LyricsWordSpacing`
- **`Color.kt`**: Dark-first & Light glass palettes (`GlassColors`: `surfaceTint`, `surfaceElevatedTint`, `surfaceSubtleTint`, `sheetBackground`, `sheetScrim`, `borderHighlight`, `borderEdge`, ambient orbs, liquid lens tokens).
- **`Shape.kt`**: Rounded pill/card corner radii (`AppShapes`).
- **`Type.kt`**: `Typography` scale (`tnum` tabular numerals used for timestamps).
- **`Theme.kt`**: Provides `NotaTheme` and `LocalBottomContentPadding` for scrollable screens to clear the floating `MiniPlayer` + `LiquidGlassBottomBar`.

## 2. Core Glass Components (`ui/components/`)
- **`GlassSurface`** (`GlassComponents.kt`):
  - Standard container for cards, control pills, buttons, and panels.
  - Supports `shape`, `elevated`, `subtle`, `blurBackdrop`, and `onClick`.
- **`GlassBottomSheet`** (`GlassComponents.kt`):
  - **Mandatory** for all bottom sheets (`Up Next` queue, `AddToPlaylistSheet`, `PlaylistDetailScreen` add songs). Uses `GlassSurface(elevated = true, blurBackdrop = true)` inside the Compose tree so `Haze` blurs the underlying screen without separate-window bleed-through.
- **`GlassDropdownMenu`** (`GlassComponents.kt`):
  - **Mandatory** for all dropdown/overflow menus (`LibraryScreen` Sort & track menu, `NowPlayingScreen` menu, `PlaylistsScreen` menu) with rounded `MaterialTheme.shapes.large`, `sheetBackground`, and gradient glass border.
- **`GlassDialog` / `Dialog + GlassSurface`** (`GlassComponents.kt`):
  - **Mandatory** for all modal dialogs (delete confirmations, lyrics delete confirmation, translation language picker, AI provider chooser, masked Gemini/Groq API key dialog, playlist creation/rename, `OfflineDownloadDialog`).
- **`LiquidGlassBottomBar`** (`LiquidGlassBottomBar.kt`):
  - Floating 4-tab navigation bar (`Home`, `Playlists`, `Search`, `Library`) with animated/draggable glass lens indicator.
  - Do not overwrite drag target state with stale `selectedIndex` snaps during tab transition animations.
- **`BreathingAmbientBackground`**:
  - Ambient artwork-tinted background rendered behind the app/player.

## 3. Player UI Rules (`NowPlayingScreen.kt`)
- **Play/Pause Row**: Anchored at `AppDimens.PlayerControlsBottomSpacing` (`44.dp`) above the `Queue` / `Sleep Timer` row. Expanding or collapsing lyrics must **never** shift the Play/Pause row vertically.
- **Circular Arc Seekbar (`CircularArcPlayerArt`)**: Seek gestures are restricted to the circular progress arc ring; dragging the album art image itself does not seek.
- **Lyrics Controls**: Offset `-`/`+`, Translate (`文A` tap to toggle, long-press to pick language via `GlassDialog`), Delete (with `GlassDialog` confirmation), Import `.lrc`, and Gemini Transcribe (when lyrics are missing or requested).
- **Lyrics style** (lyrics `⋮` > Lyrics style, `LyricsStyleDialog` + `LyricsLook`): Classic, Neon glow, Serif book, Minimal light (no depth blur/scale), Bold caps; size Small/Medium/Large (`LyricsSize.scale`). Saved in `AppSettings.lyricsTheme` / `lyricsSize`.
- **Focus mode**: while playing, the scrubber and control pill dim to 60% after 3 s idle (`FOCUS_CONTROLS_*`); any touch restores them. They stay tappable.
- **Vinyl mode** (player `⋮`, `AppSettings.vinylMode`): the round cover spins once per 18 s while playing (pauses in place), with grooves, spindle and a fixed sheen (`VinylOverlay`).
- **Favourite feedback**: `FavoriteIcon` pops the heart and bursts six accent dots when a track becomes a favourite (Now Playing, Home rows).
- **Artwork**: remote covers retry after 1.2 s / 2.4 s; tracks without art get a monochrome generated cover with the title's first letter (`generatedCoverColors`).
