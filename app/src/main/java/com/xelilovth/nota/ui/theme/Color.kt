package com.xelilovth.nota.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

object AppColors {
    val LightPrimary = Color(0xFF111111)
    val LightOnPrimary = Color(0xFFFFFFFF)
    val LightBackground = Color(0xFFFFFFFF)
    val LightSurface = Color(0xFFFFFFFF)
    val LightOnSurface = Color(0xFF111111)
    val LightSurfaceVariant = Color(0xFFF2F2F2)
    val LightOnSurfaceVariant = Color(0xFF666666)
    val LightOutline = Color(0xFFE5E5E5)
    val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
    val LightSurfaceContainerLow = Color(0xFFFAFAFA)
    val LightSurfaceContainer = Color(0xFFF5F5F5)
    val LightSurfaceContainerHigh = Color(0xFFEEEEEE)
    val LightSurfaceContainerHighest = Color(0xFFE5E5E5)
    val LightError = Color(0xFFD93025)
    val LightOnError = Color(0xFFFFFFFF)

    val DarkPrimary = Color(0xFFFFFFFF)
    val DarkOnPrimary = Color(0xFF0A0A0A)
    val DarkBackground = Color(0xFF0A0A0A)
    val DarkSurface = Color(0xFF121212)
    val DarkOnSurface = Color(0xFFFAFAFA)
    val DarkSurfaceVariant = Color(0xFF1E1E1E)
    val DarkOnSurfaceVariant = Color(0xFFA0A0A0)
    val DarkOutline = Color(0xFF282828)
    val DarkSurfaceContainerLowest = Color(0xFF0A0A0A)
    val DarkSurfaceContainerLow = Color(0xFF121212)
    val DarkSurfaceContainer = Color(0xFF181818)
    val DarkSurfaceContainerHigh = Color(0xFF202020)
    val DarkSurfaceContainerHighest = Color(0xFF282828)
    val DarkError = Color(0xFFFF6B6B)
    val DarkOnError = Color(0xFF1A0000)

    /** Text and scrim over cover art (chart cards, chart header): same in both themes. */
    val OnImage = Color(0xFFFFFFFF)
    val OnImageVariant = Color(0xCCFFFFFF)
    val ImageScrimTop = Color(0x00000000)
    val ImageScrimBottom = Color(0xC7000000)

    /** Windows Nota Liquid Glass accent pair (--accent / --accent2). */
    val AccentPrimary = Color(0xFF9AA4FF)
    val AccentSecondary = Color(0xFFC39BFF)
    val AccentGlow = Color(0x579AA4FF)
    val AccentSubtleBg = Color(0x229AA4FF)
    val VinylDiscFill = Color(0x24FFFFFF)
    val VinylGroove = Color(0x14FFFFFF)
    /** Vinyl mode on the Now Playing cover (Nota for Windows `.np-art.vinyl::after`). */
    val VinylCoverGroove = Color(0x21000000)
    val VinylCoverSpindle = Color(0xFF0B0B0F)
    val VinylCoverSpindleRing = Color(0x8CFFFFFF)
    val VinylCoverSheen = Color(0x38FFFFFF)
    val VinylCoverSheenSoft = Color(0x29FFFFFF)
}

@Immutable
data class GlassColors(
    val surfaceTint: Color,
    val surfaceElevatedTint: Color,
    val surfaceSubtleTint: Color,
    val sheetBackground: Color,
    val sheetScrim: Color,
    val borderHighlight: Color,
    val borderEdge: Color,
    val ambientOrbPrimary: Color,
    val ambientOrbSecondary: Color,
    val liquidLensFill: Color,
    val liquidLensRimBright: Color,
    val liquidLensRimSoft: Color,
    val subtleRowBorder: Boolean,
    /** Light caught by the top of the glass (fades out by mid-height). */
    val sheenTop: Color,
    val sheenSubtleTop: Color,
    /** Faint reflected light along the bottom rim of the border. */
    val borderBottomRim: Color,
)

val LightGlassColors = GlassColors(
    surfaceTint = Color(0x8CFFFFFF),
    surfaceElevatedTint = Color(0x99FFFFFF),
    surfaceSubtleTint = Color(0x57FFFFFF),
    sheetBackground = Color(0xFFF4F4F7),
    sheetScrim = Color(0x4714141E),
    borderHighlight = Color(0xF2FFFFFF),
    borderEdge = Color(0x1A000000),
    ambientOrbPrimary = Color(0x2E9AA4FF),
    ambientOrbSecondary = Color(0x22C39BFF),
    liquidLensFill = Color(0xD9FFFFFF),
    liquidLensRimBright = Color(0xFFFFFFFF),
    liquidLensRimSoft = Color(0x26000000),
    subtleRowBorder = true,
    sheenTop = Color(0xCCFFFFFF),
    sheenSubtleTop = Color(0x66FFFFFF),
    borderBottomRim = Color(0x24000000),
)

val DarkGlassColors = GlassColors(
    surfaceTint = Color(0x0EFFFFFF),
    surfaceElevatedTint = Color(0xB81E1E26),
    surfaceSubtleTint = Color(0x09FFFFFF),
    sheetBackground = Color(0xFF141418),
    sheetScrim = Color(0x80000000),
    borderHighlight = Color(0x57FFFFFF),
    borderEdge = Color(0x1AFFFFFF),
    ambientOrbPrimary = Color(0x389AA4FF),
    ambientOrbSecondary = Color(0x28C39BFF),
    liquidLensFill = Color(0x2EFFFFFF),
    liquidLensRimBright = Color(0x40FFFFFF),
    liquidLensRimSoft = Color(0x12FFFFFF),
    subtleRowBorder = false,
    sheenTop = Color(0x1AFFFFFF),
    sheenSubtleTop = Color(0x0DFFFFFF),
    borderBottomRim = Color(0x1AFFFFFF),
)

/**
 * Generated cover for a track without artwork (ported from Nota for Windows `Art.tsx`), kept monochrome
 * like the rest of the app: a stable grey gradient picked from the title + artist, so each track keeps its look.
 */
@Immutable
data class GeneratedCoverColors(val start: Color, val end: Color, val letter: Color)

fun generatedCoverColors(seed: String, dark: Boolean): GeneratedCoverColors {
    var hash = 0
    for (ch in seed) hash = hash * 31 + ch.code
    val step = Math.floorMod(hash, 6) / 5f
    return if (dark) {
        GeneratedCoverColors(
            start = Color.hsl(0f, 0f, 0.26f + step * 0.12f),
            end = Color.hsl(0f, 0f, 0.10f + step * 0.06f),
            letter = Color.hsl(0f, 0f, 1f, alpha = 0.86f),
        )
    } else {
        GeneratedCoverColors(
            start = Color.hsl(0f, 0f, 0.86f - step * 0.10f),
            end = Color.hsl(0f, 0f, 0.66f - step * 0.10f),
            letter = Color.hsl(0f, 0f, 0.07f, alpha = 0.80f),
        )
    }
}
