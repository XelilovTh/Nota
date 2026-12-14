package com.xelilovth.nota.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.xelilovth.nota.ui.theme.AppColors
import com.xelilovth.nota.ui.theme.AppDimens
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private const val BURST_DURATION_MS = 650
private const val POP_DURATION_MS = 500
private const val BURST_DOTS = 6

/**
 * Heart icon with the "favourite" feedback from Nota for Windows: when a track becomes a favourite
 * the heart pops (0.6 → 1.35 → 1) and six accent dots burst outwards and fade.
 * The animation only runs on a real change, not on first composition.
 */
@Composable
fun FavoriteIcon(
    isFavorite: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = AppDimens.IconSizeMedium,
) {
    val pop = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(isFavorite) }

    LaunchedEffect(isFavorite) {
        if (isFavorite && !previous) {
            launch {
                pop.snapTo(0.6f)
                pop.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = POP_DURATION_MS
                        1.35f at (POP_DURATION_MS * 0.55f).toInt()
                    },
                )
            }
            launch {
                burst.snapTo(0f)
                burst.animateTo(1f, tween(BURST_DURATION_MS, easing = FastOutSlowInEasing))
            }
        }
        previous = isFavorite
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (burst.value < 1f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val progress = burst.value
                val distance = AppDimens.FavoriteBurstRadius.toPx() * (0.2f + progress * 1.15f)
                val dotRadius = AppDimens.FavoriteBurstDotRadius.toPx() * (1f - progress * 0.4f)
                val alpha = 1f - progress
                for (i in 0 until BURST_DOTS) {
                    val angle = Math.toRadians(-90.0 + i * (360.0 / BURST_DOTS))
                    val color = if (i % 2 == 0) AppColors.AccentPrimary else AppColors.AccentSecondary
                    drawCircle(
                        color = color.copy(alpha = alpha),
                        radius = dotRadius,
                        center = center + Offset(
                            (cos(angle) * distance).toFloat(),
                            (sin(angle) * distance).toFloat(),
                        ),
                    )
                }
            }
        }
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
            tint = tint,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                }
                .size(iconSize),
        )
    }
}
