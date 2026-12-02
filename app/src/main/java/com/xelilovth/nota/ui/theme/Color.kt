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
    surfaceTint = Color(0x99FFFFFF),
    surfaceElevatedTint = Color(0xDBFFFFFF),
    surfaceSubtleTint = Color(0x66F5F5F5),
    sheetBackground = Color(0xFFFAFAFA),
    sheetScrim = Color(0x4D000000),
    borderHighlight = Color(0xFFFFFFFF),
    borderEdge = Color(0x2E000000),
    ambientOrbPrimary = Color(0x2E111111),
    ambientOrbSecondary = Color(0x1A555555),
    liquidLensFill = Color(0xD9FFFFFF),
    liquidLensRimBright = Color(0xFFFFFFFF),
    liquidLensRimSoft = Color(0x26000000),
    subtleRowBorder = true,
    sheenTop = Color(0x8CFFFFFF),
    sheenSubtleTop = Color(0x4DFFFFFF),
    borderBottomRim = Color(0x3D000000),
)

val DarkGlassColors = GlassColors(
    surfaceTint = Color(0x66222222),
    surfaceElevatedTint = Color(0xB8181818),
    surfaceSubtleTint = Color(0x471E1E1E),
    sheetBackground = Color(0xFF161616),
    sheetScrim = Color(0x85000000),
    borderHighlight = Color(0x33FFFFFF),
    borderEdge = Color(0x08FFFFFF),
    ambientOrbPrimary = Color(0x26FFFFFF),
    ambientOrbSecondary = Color(0x18A8A8A8),
    liquidLensFill = Color(0x2EFFFFFF),
    liquidLensRimBright = Color(0x38FFFFFF),
    liquidLensRimSoft = Color(0x08FFFFFF),
    subtleRowBorder = false,
    sheenTop = Color(0x17FFFFFF),
    sheenSubtleTop = Color(0x0DFFFFFF),
    borderBottomRim = Color(0x14FFFFFF),
)
