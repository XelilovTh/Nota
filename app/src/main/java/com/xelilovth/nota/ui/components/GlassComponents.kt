package com.xelilovth.nota.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import com.xelilovth.nota.ui.theme.AppDimens
import com.xelilovth.nota.ui.theme.LocalGlassColors
import com.xelilovth.nota.ui.theme.LocalHazeState
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun GlassAmbientBackground(
    modifier: Modifier = Modifier,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val glassColors = LocalGlassColors.current

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
    ) {
        val topRightCenter = Offset(x = size.width * 0.88f, y = size.height * 0.14f)
        val topRightRadius = size.minDimension * 0.72f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glassColors.ambientOrbPrimary,
                    glassColors.ambientOrbPrimary.copy(alpha = 0f),
                ),
                center = topRightCenter,
                radius = topRightRadius,
            ),
            radius = topRightRadius,
            center = topRightCenter,
        )

        val midLeftCenter = Offset(x = size.width * 0.10f, y = size.height * 0.48f)
        val midLeftRadius = size.minDimension * 0.68f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glassColors.ambientOrbSecondary,
                    glassColors.ambientOrbSecondary.copy(alpha = 0f),
                ),
                center = midLeftCenter,
                radius = midLeftRadius,
            ),
            radius = midLeftRadius,
            center = midLeftCenter,
        )

        val bottomRightCenter = Offset(x = size.width * 0.78f, y = size.height * 0.86f)
        val bottomRightRadius = size.minDimension * 0.65f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glassColors.ambientOrbPrimary,
                    glassColors.ambientOrbPrimary.copy(alpha = 0f),
                ),
                center = bottomRightCenter,
                radius = bottomRightRadius,
            ),
            radius = bottomRightRadius,
            center = bottomRightCenter,
        )
    }
}

@Composable
fun BreathingAmbientBackground(
    isPlaying: Boolean,
    trackId: Long?,
    trackUri: String?,
    modifier: Modifier = Modifier,
    colorful: Boolean = false,
    artworkUrl: String? = null,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val glassColors = LocalGlassColors.current
    val isDark = !glassColors.subtleRowBorder
    val context = LocalContext.current

    // 5.5 s in, 5.5 s out. Ticks at ~8 fps: one step moves the orbs by about a pixel.
    val breathCycle = rememberLowRateCycle(
        running = isPlaying,
        periodMs = BREATH_PERIOD_MS,
        frameIntervalMs = BREATH_FRAME_INTERVAL_MS,
    )
    val breathWeightState = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "breathWeight",
    )
    val readBreath: () -> Float = {
        val infiniteBreath = FastOutSlowInEasing.transform(pingPong(breathCycle.value))
        0.5f + (infiniteBreath - 0.5f) * breathWeightState.value
    }

    // Online tracks have no local file to read a thumbnail from; in colourful mode their cover URL is used,
    // otherwise the colourful option would do nothing for streamed music. The monochrome default is unchanged.
    val remoteUrl = artworkUrl.takeIf { colorful }
    var artworkBitmap by remember(trackId, trackUri, remoteUrl, colorful) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(trackId, trackUri, remoteUrl, colorful) {
        if (trackUri == null) {
            artworkBitmap = null
            return@LaunchedEffect
        }
        artworkBitmap = withContext(Dispatchers.IO) {
            val source = loadSmallArtworkThumbnail(context, trackUri) ?: remoteUrl?.let(::loadRemoteArtwork)
            // Colourful: shrink the cover to a few pixels and let smooth upscaling turn it into soft colour
            // fields (like the Windows mesh gradient) - no blur pass, so no extra GPU cost while scrolling.
            val shown = if (colorful && source != null) {
                Bitmap.createScaledBitmap(source, COLORFUL_MESH_SIZE, COLORFUL_MESH_SIZE, true)
            } else {
                source
            }
            shown?.asImageBitmap()
        }
    }

    // Monochrome by default; the colourful option (Settings > Appearance) boosts the cover's own colours
    // instead, like the Nota for Windows mesh background ("richen": saturated, never washed out).
    val artworkFilter = remember(colorful) {
        ColorFilter.colorMatrix(
            ColorMatrix().apply { setToSaturation(if (colorful) COLORFUL_SATURATION else 0f) },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Render the full-screen artwork + gradient + orb stack into one cached offscreen
            // layer. Measured on a Redmi 12 (Home scroll): janky frames 15-17% -> 9-11%, with no
            // visible change since the background is opaque.
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .background(backgroundColor),
    ) {
        val bitmap = artworkBitmap
        if (bitmap != null) {
            val baseAlpha = when {
                colorful && isDark -> 0.34f
                colorful -> 0.22f
                isDark -> 0.12f
                else -> 0.08f
            }
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = artworkFilter,
                alpha = baseAlpha,
                filterQuality = if (colorful) FilterQuality.High else FilterQuality.Medium,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1.04f + (readBreath() - 0.5f) * 0.06f
                        scaleX = scale
                        scaleY = scale
                    },
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                backgroundColor.copy(alpha = 0.55f),
                                backgroundColor.copy(alpha = 0.15f),
                                backgroundColor.copy(alpha = 0.72f),
                            ),
                        ),
                    ),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val delta = readBreath() - 0.5f

            val topRightCenter = Offset(
                x = size.width * (0.88f - delta * 0.05f),
                y = size.height * (0.14f + delta * 0.04f),
            )
            val topRightRadius = size.minDimension * (0.72f + delta * 0.10f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glassColors.ambientOrbPrimary,
                        glassColors.ambientOrbPrimary.copy(alpha = 0f),
                    ),
                    center = topRightCenter,
                    radius = topRightRadius,
                ),
                radius = topRightRadius,
                center = topRightCenter,
            )

            val midLeftCenter = Offset(
                x = size.width * (0.10f + delta * 0.05f),
                y = size.height * (0.48f - delta * 0.05f),
            )
            val midLeftRadius = size.minDimension * (0.68f - delta * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glassColors.ambientOrbSecondary,
                        glassColors.ambientOrbSecondary.copy(alpha = 0f),
                    ),
                    center = midLeftCenter,
                    radius = midLeftRadius,
                ),
                radius = midLeftRadius,
                center = midLeftCenter,
            )

            val bottomRightCenter = Offset(
                x = size.width * (0.78f + delta * 0.04f),
                y = size.height * (0.86f - delta * 0.04f),
            )
            val bottomRightRadius = size.minDimension * (0.65f + delta * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glassColors.ambientOrbPrimary,
                        glassColors.ambientOrbPrimary.copy(alpha = 0f),
                    ),
                    center = bottomRightCenter,
                    radius = bottomRightRadius,
                ),
                radius = bottomRightRadius,
                center = bottomRightCenter,
            )
        }
    }
}

@Composable
fun AudioWaveformVisualizer(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val waveCycle = rememberLowRateCycle(
        running = isPlaying,
        periodMs = WAVE_PERIOD_MS,
        frameIntervalMs = WAVE_FRAME_INTERVAL_MS,
    )
    val playWeightState = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "wavePlayWeight",
    )
    val barAlphaState = animateFloatAsState(
        targetValue = if (isPlaying) 0.78f else 0.28f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "waveAlpha",
    )
    val onSurface = MaterialTheme.colorScheme.onSurface

    val phaseOffsets = remember { floatArrayOf(0.0f, 1.35f, 2.7f, 0.85f, 2.15f) }
    val idleHeights = remember { floatArrayOf(0.28f, 0.44f, 0.56f, 0.38f, 0.26f) }

    Canvas(
        modifier = modifier.size(
            width = AppDimens.VisualizerWidth,
            height = AppDimens.VisualizerHeight,
        ),
    ) {
        val phase = waveCycle.value * (2.0 * PI).toFloat()
        val playWeight = playWeightState.value
        val barColor = onSurface.copy(alpha = barAlphaState.value)
        val barWidthPx = AppDimens.VisualizerBarWidth.toPx()
        val barSpacingPx = AppDimens.VisualizerBarSpacing.toPx()
        val barCount = phaseOffsets.size
        val totalWidth = barCount * barWidthPx + (barCount - 1) * barSpacingPx
        val startX = (size.width - totalWidth) / 2f + barWidthPx / 2f
        val maxStrokeSpan = (size.height - barWidthPx).coerceAtLeast(0f)
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val wave = 0.5f + 0.5f * sin(phase + phaseOffsets[i])
            val activeFraction = 0.24f + wave * 0.76f
            val fraction = idleHeights[i] + (activeFraction - idleHeights[i]) * playWeight
            val span = maxStrokeSpan * fraction
            val x = startX + i * (barWidthPx + barSpacingPx)
            drawLine(
                color = barColor,
                start = Offset(x, centerY - span / 2f),
                end = Offset(x, centerY + span / 2f),
                strokeWidth = barWidthPx,
                cap = StrokeCap.Round,
            )
        }
    }
}

private const val BREATH_PERIOD_MS = 11_000L
private const val BREATH_FRAME_INTERVAL_MS = 125L
private const val WAVE_PERIOD_MS = 1_400L
private const val WAVE_FRAME_INTERVAL_MS = 66L

private fun loadSmallArtworkThumbnail(context: Context, trackUri: String): Bitmap? = runCatching {
    val uri = Uri.parse(trackUri)
    val rawBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching {
            context.contentResolver.loadThumbnail(uri, Size(256, 256), null)
        }.getOrNull()
    } else {
        null
    } ?: run {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val art = retriever.embeddedPicture ?: return@run null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(art, 0, art.size, bounds)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateThumbnailSampleSize(bounds.outWidth, bounds.outHeight, 256, 256)
            }
            BitmapFactory.decodeByteArray(art, 0, art.size, decodeOptions)
        } finally {
            runCatching { retriever.release() }
        }
    }
    rawBitmap?.let { bmp ->
        val scaled = Bitmap.createScaledBitmap(bmp, 32, 32, true)
        if (scaled !== bmp) {
            bmp.recycle()
        }
        scaled
    }
}.getOrNull()

private fun calculateThumbnailSampleSize(
    width: Int,
    height: Int,
    reqWidth: Int,
    reqHeight: Int,
): Int {
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
        val halfHeight = height / 2
        val halfWidth = width / 2
        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

private const val GLASS_BLUR_INPUT_SCALE = 0.5f
private const val GLASS_PRESSED_SCALE = 0.97f
private const val GLASS_PRESS_DAMPING = 0.6f
private const val GLASS_SHEEN_FADE_END = 0.55f
private const val GLASS_RIM_MID = 0.45f

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    elevated: Boolean = false,
    subtle: Boolean = false,
    blurBackdrop: Boolean = false,
    borderWidth: Dp = AppDimens.GlassBorderWidth,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = LocalGlassColors.current
    val hazeState = LocalHazeState.current
    val tint = when {
        elevated -> glass.surfaceElevatedTint
        subtle -> glass.surfaceSubtleTint
        else -> glass.surfaceTint
    }

    val backdropModifier = if (blurBackdrop && hazeState != null) {
        @OptIn(ExperimentalHazeApi::class)
        Modifier.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = tint,
                tint = HazeTint(color = tint),
                blurRadius = AppDimens.GlassBlurRadius,
            ),
        ) {
            // Blur a half-resolution copy of the backdrop. The 26dp blur hides the lower
            // resolution; 1/3 (HazeInputScale.Auto) made the noise grain visibly coarse.
            inputScale = HazeInputScale.Fixed(GLASS_BLUR_INPUT_SCALE)
        }
    } else {
        Modifier.background(tint)
    }

    // Pressing a glass surface sinks it slightly; only clickable surfaces get the extra layer.
    val interactionSource = remember { MutableInteractionSource() }
    val pressModifier = if (onClick != null) {
        val pressed by interactionSource.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (pressed) GLASS_PRESSED_SCALE else 1f,
            animationSpec = spring(dampingRatio = GLASS_PRESS_DAMPING, stiffness = Spring.StiffnessMediumLow),
            label = "glassPress",
        )
        Modifier.graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
    } else {
        Modifier
    }
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    // Light catching the top of the glass: a vertical sheen that fades out by mid-height.
    val sheenColor = if (subtle) glass.sheenSubtleTop else glass.sheenTop
    val sheenModifier = Modifier.drawWithCache {
        val sheen = Brush.verticalGradient(
            0f to sheenColor,
            GLASS_SHEEN_FADE_END to Color.Transparent,
            startY = 0f,
            endY = size.height,
        )
        onDrawBehind { drawRect(sheen) }
    }

    val borderModifier = if (!(subtle && !glass.subtleRowBorder)) {
        val resolvedBorderWidth = if (subtle) AppDimens.GlassSubtleBorderWidth else borderWidth
        // Bright top rim, faint sides, a little reflected light along the bottom, like real glass.
        val borderBrush = remember(glass.borderHighlight, glass.borderEdge, glass.borderBottomRim) {
            Brush.verticalGradient(
                0f to glass.borderHighlight,
                GLASS_RIM_MID to glass.borderEdge,
                1f to glass.borderBottomRim,
            )
        }
        Modifier.border(
            width = resolvedBorderWidth,
            brush = borderBrush,
            shape = shape,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(pressModifier)
            .clip(shape)
            .then(backdropModifier)
            .then(sheenModifier)
            .then(borderModifier)
            .then(clickModifier),
    ) {
        val onSurface = MaterialTheme.colorScheme.onSurface
        if (LocalContentColor.current == onSurface) {
            content()
        } else {
            CompositionLocalProvider(LocalContentColor provides onSurface) {
                content()
            }
        }
    }
}

/**
 * Counts open in-screen modal surfaces (e.g. [GlassBottomSheet]). Screens draw their sheets
 * inside the NavHost, below the app's floating MiniPlayer and bottom bar, so the app shell hides
 * that chrome while any sheet is open instead of letting it cover the sheet's content.
 */
@Stable
class ModalOverlayTracker {
    private var openCount by mutableIntStateOf(0)
    val isAnyOpen: Boolean get() = openCount > 0
    fun onOpened() { openCount++ }
    fun onClosed() { openCount = (openCount - 1).coerceAtLeast(0) }
}

val LocalModalOverlayTracker = compositionLocalOf<ModalOverlayTracker?> { null }

@Composable
fun GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(AppDimens.Zero, AppDimens.Zero),
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlassColors.current
    val shape = MaterialTheme.shapes.large
    val borderBrush = remember(glass.borderHighlight, glass.borderEdge) {
        Brush.linearGradient(colors = listOf(glass.borderHighlight, glass.borderEdge))
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
        shape = shape,
        containerColor = glass.sheetBackground,
        tonalElevation = AppDimens.Zero,
        shadowElevation = AppDimens.Zero,
        border = BorderStroke(AppDimens.GlassBorderWidth, borderBrush),
        content = content,
    )
}

@Composable
fun GlassBottomSheet(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    blurBackdrop: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlassColors.current
    BackHandler(enabled = visible) { onDismissRequest() }
    if (visible) {
        val overlayTracker = LocalModalOverlayTracker.current
        DisposableEffect(overlayTracker) {
            overlayTracker?.onOpened()
            onDispose { overlayTracker?.onClosed() }
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 200)),
        exit = fadeOut(tween(durationMillis = 180)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val scrimInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glass.sheetScrim)
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            )
            val sheetInteraction = remember { MutableInteractionSource() }
            GlassSurface(
                modifier = modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .heightIn(max = AppDimens.SheetMaxHeight)
                    .animateEnterExit(
                        enter = slideInVertically(
                            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                            initialOffsetY = { it },
                        ),
                        exit = slideOutVertically(
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            targetOffsetY = { it },
                        ),
                    )
                    .clickable(
                        interactionSource = sheetInteraction,
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(
                    topStart = AppDimens.ShapeExtraLarge,
                    topEnd = AppDimens.ShapeExtraLarge,
                ),
                elevated = true,
                blurBackdrop = blurBackdrop,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (blurBackdrop) Modifier else Modifier.background(glass.sheetBackground))
                        .navigationBarsPadding(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = AppDimens.ElementSpacing),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(AppDimens.LyricsHandleWidth)
                                .height(AppDimens.LyricsHandleThickness)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                        )
                    }
                    content()
                }
            }
        }
    }
}

fun Modifier.verticalEdgeFade(edgeHeight: Dp): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val fadePx = edgeHeight.toPx()
        if (size.height > 0f && fadePx > 0f) {
            val fraction = (fadePx / size.height).coerceIn(0f, 0.45f)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    fraction to Color.Black,
                    (1f - fraction) to Color.Black,
                    1f to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
    }

private const val COLORFUL_SATURATION = 1.35f
private const val COLORFUL_MESH_SIZE = 12
