package com.xelilovth.nota.presentation.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.xelilovth.nota.domain.model.LyricsSize
import com.xelilovth.nota.domain.model.LyricsTheme
import com.xelilovth.nota.ui.theme.AppColors

/**
 * How each lyric theme draws a line (ported from Nota for Windows `data-ly-theme` / `data-ly-size`):
 * Classic is the existing look; Neon glows in the accent colour; Serif is an italic book face;
 * Minimal is light, without blur or glow; Bold caps is heavy uppercase.
 */
internal data class LyricsLook(
    val theme: LyricsTheme = LyricsTheme.CLASSIC,
    val size: LyricsSize = LyricsSize.MEDIUM,
) {
    val fontFamily: FontFamily?
        get() = if (theme == LyricsTheme.SERIF) FontFamily.Serif else null

    val fontStyle: FontStyle?
        get() = if (theme == LyricsTheme.SERIF) FontStyle.Italic else null

    /** Minimal keeps every line sharp: depth-of-field blur is part of the other themes. */
    val useDepthBlur: Boolean
        get() = theme != LyricsTheme.MINIMAL

    fun scaled(value: TextUnit): TextUnit = value * size.scale

    fun text(raw: String): String = if (theme == LyricsTheme.CAPS) raw.uppercase() else raw

    fun lineWeight(active: Boolean, lineSynced: Boolean): FontWeight = when (theme) {
        LyricsTheme.CLASSIC -> when {
            active && lineSynced -> FontWeight.Bold
            active -> FontWeight.SemiBold
            else -> FontWeight.Normal
        }
        LyricsTheme.NEON -> FontWeight.ExtraBold
        LyricsTheme.SERIF -> FontWeight.SemiBold
        LyricsTheme.MINIMAL -> if (active) FontWeight.Medium else FontWeight.Light
        LyricsTheme.CAPS -> FontWeight.Black
    }

    /** Weights for sung / current / upcoming words in a word-synced line. */
    fun wordWeights(): Triple<FontWeight, FontWeight, FontWeight> = when (theme) {
        LyricsTheme.CLASSIC -> Triple(FontWeight.SemiBold, FontWeight.ExtraBold, FontWeight.Medium)
        LyricsTheme.NEON -> Triple(FontWeight.ExtraBold, FontWeight.ExtraBold, FontWeight.ExtraBold)
        LyricsTheme.SERIF -> Triple(FontWeight.SemiBold, FontWeight.Bold, FontWeight.SemiBold)
        LyricsTheme.MINIMAL -> Triple(FontWeight.Normal, FontWeight.Medium, FontWeight.Light)
        LyricsTheme.CAPS -> Triple(FontWeight.Black, FontWeight.Black, FontWeight.Black)
    }

    /** Glow on the active line (null = no glow). */
    fun activeLineShadow(): Shadow? = when (theme) {
        LyricsTheme.NEON -> Shadow(color = AppColors.AccentPrimary, blurRadius = NEON_GLOW_BLUR)
        LyricsTheme.CAPS -> Shadow(color = AppColors.AccentPrimary.copy(alpha = 0.7f), blurRadius = CAPS_GLOW_BLUR)
        else -> null
    }

    /** Glow on the word being sung; [primary] is the theme colour used by Classic. */
    fun activeWordShadow(primary: Color): Shadow? = when (theme) {
        LyricsTheme.CLASSIC -> Shadow(color = primary.copy(alpha = 0.42f), blurRadius = CLASSIC_WORD_BLUR)
        LyricsTheme.NEON -> Shadow(color = AppColors.AccentPrimary, blurRadius = NEON_GLOW_BLUR)
        LyricsTheme.CAPS -> Shadow(color = AppColors.AccentPrimary.copy(alpha = 0.7f), blurRadius = CAPS_GLOW_BLUR)
        LyricsTheme.SERIF, LyricsTheme.MINIMAL -> null
    }

    /** Neon lights the current word in the text colour (the glow carries the accent); the rest use the theme primary. */
    fun activeWordTint(primary: Color, onSurface: Color): Color =
        if (theme == LyricsTheme.NEON) onSurface else primary

    private companion object {
        const val CLASSIC_WORD_BLUR = 12f
        const val NEON_GLOW_BLUR = 22f
        const val CAPS_GLOW_BLUR = 30f
    }
}
