package com.xelilovth.nota.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.xelilovth.nota.ui.theme.AppColors
import com.xelilovth.nota.ui.theme.AppDimens
import com.xelilovth.nota.ui.theme.LocalGlassColors

enum class QuickTileKind {
    FAVORITES,
    MOST_PLAYED,
    RECENT,
}

@Composable
fun QuickTileArt(
    kind: QuickTileKind,
    modifier: Modifier = Modifier,
) {
    val glass = LocalGlassColors.current
    val shape = RoundedCornerShape(AppDimens.QuickTileCornerRadius)
    val tileBrush = Brush.radialGradient(
        colors = listOf(AppColors.AccentSubtleBg, glass.surfaceTint),
    )

    Box(
        modifier = modifier
            .size(AppDimens.QuickTileSize)
            .clip(shape)
            .background(tileBrush)
            .border(AppDimens.BorderWidth, glass.borderEdge, shape),
        contentAlignment = Alignment.Center,
    ) {
        when (kind) {
            QuickTileKind.FAVORITES -> HeartTileArt(rimColor = glass.borderHighlight)
            QuickTileKind.MOST_PLAYED -> EqualizerTileArt()
            QuickTileKind.RECENT -> VinylTileArt(
                bgColor = MaterialTheme.colorScheme.background,
                rimColor = glass.borderEdge,
            )
        }
    }
}

@Composable
private fun HeartTileArt(rimColor: Color) {
    val transition = rememberInfiniteTransition(label = "quick_tile_heart")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "heart_pulse",
    )
    val sparkAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "heart_spark",
    )

    Canvas(modifier = Modifier.size(AppDimens.QuickTileIconSize)) {
        val w = size.width
        val h = size.height
        val heartPath = Path().apply {
            moveTo(w * 0.50f, h * 0.83f)
            cubicTo(w * 0.16f, h * 0.62f, w * 0.10f, h * 0.36f, w * 0.27f, h * 0.22f)
            cubicTo(w * 0.38f, h * 0.14f, w * 0.47f, h * 0.21f, w * 0.50f, h * 0.30f)
            cubicTo(w * 0.53f, h * 0.21f, w * 0.62f, h * 0.14f, w * 0.73f, h * 0.22f)
            cubicTo(w * 0.90f, h * 0.36f, w * 0.84f, h * 0.62f, w * 0.50f, h * 0.83f)
            close()
        }
        scale(scale = pulse, pivot = Offset(w * 0.5f, h * 0.5f)) {
            drawPath(
                path = heartPath,
                brush = Brush.verticalGradient(listOf(AppColors.AccentPrimary, AppColors.AccentSecondary)),
            )
            drawPath(
                path = heartPath,
                color = rimColor,
                style = Stroke(width = w * 0.032f),
            )
        }
        drawCircle(
            color = AppColors.AccentSecondary.copy(alpha = sparkAlpha),
            radius = w * 0.052f,
            center = Offset(w * 0.80f, h * 0.22f),
        )
        drawCircle(
            color = AppColors.AccentPrimary.copy(alpha = sparkAlpha * 0.85f),
            radius = w * 0.040f,
            center = Offset(w * 0.18f, h * 0.26f),
        )
    }
}

@Composable
private fun EqualizerTileArt() {
    val transition = rememberInfiniteTransition(label = "quick_tile_eq")
    val b1 by transition.animateFloat(
        initialValue = 0.38f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "eq_b1",
    )
    val b2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(tween(780), RepeatMode.Reverse),
        label = "eq_b2",
    )
    val b3 by transition.animateFloat(
        initialValue = 0.52f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(590), RepeatMode.Reverse),
        label = "eq_b3",
    )
    val b4 by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 0.32f,
        animationSpec = infiniteRepeatable(tween(710), RepeatMode.Reverse),
        label = "eq_b4",
    )
    val bars = listOf(b1, b2, b3, b4)
    val barBrush = Brush.verticalGradient(listOf(AppColors.AccentSecondary, AppColors.AccentPrimary))

    Row(
        modifier = Modifier.height(AppDimens.QuickTileEqHeight),
        horizontalArrangement = Arrangement.spacedBy(AppDimens.QuickTileEqGap),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { fraction ->
            Canvas(
                modifier = Modifier
                    .width(AppDimens.QuickTileEqBarWidth)
                    .fillMaxHeight(),
            ) {
                val barHeight = size.height * fraction
                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(0f, size.height - barHeight),
                    size = size.copy(height = barHeight),
                    cornerRadius = CornerRadius(size.width / 2f, size.width / 2f),
                )
            }
        }
    }
}

@Composable
private fun VinylTileArt(bgColor: Color, rimColor: Color) {
    val transition = rememberInfiniteTransition(label = "quick_tile_vinyl")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vinyl_spin",
    )

    Canvas(modifier = Modifier.size(AppDimens.QuickTileIconSize)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.40f
        rotate(degrees = angle, pivot = center) {
            drawCircle(color = AppColors.VinylDiscFill, radius = radius, center = center)
            drawCircle(
                color = rimColor,
                radius = radius,
                center = center,
                style = Stroke(width = size.minDimension * 0.035f),
            )
            drawCircle(
                color = AppColors.VinylGroove,
                radius = radius * 0.72f,
                center = center,
                style = Stroke(width = size.minDimension * 0.025f),
            )
            drawCircle(
                color = AppColors.VinylGroove,
                radius = radius * 0.50f,
                center = center,
                style = Stroke(width = size.minDimension * 0.025f),
            )
            drawCircle(
                brush = Brush.linearGradient(listOf(AppColors.AccentPrimary, AppColors.AccentSecondary)),
                radius = radius * 0.34f,
                center = center,
            )
            drawCircle(color = bgColor, radius = radius * 0.11f, center = center)
        }
    }
}
