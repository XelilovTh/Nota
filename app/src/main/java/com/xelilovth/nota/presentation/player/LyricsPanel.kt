package com.xelilovth.nota.presentation.player

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.xelilovth.nota.domain.model.LyricsSize
import com.xelilovth.nota.domain.model.LyricsTheme
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.window.Dialog
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.xelilovth.nota.R
import com.xelilovth.nota.domain.model.LyricLine
import com.xelilovth.nota.domain.model.LyricsSyncType
import com.xelilovth.nota.domain.model.TrackLyrics
import com.xelilovth.nota.ui.components.GlassDropdownMenu
import com.xelilovth.nota.ui.components.GlassSurface
import com.xelilovth.nota.ui.components.verticalEdgeFade
import com.xelilovth.nota.ui.theme.AppDimens
import com.xelilovth.nota.ui.theme.LocalGlassColors
import java.util.Locale

private const val OFFSET_STEP_MS = 500L
private val TRANSLATION_LANGUAGES = listOf("English", "Russian", "Azerbaijani", "Turkish")

@Composable
internal fun LyricsPanel(
    state: LyricsUiState,
    positionMs: Long,
    isPlaying: Boolean,
    translationLanguage: String,
    onCollapse: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    onGenerateWithGemini: () -> Unit,
    onDeleteLyrics: () -> Unit,
    onToggleTranslation: () -> Unit,
    onSelectTranslationLanguage: (String) -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Long = 0L,
    focusMode: Boolean = false,
    onToggleFocusMode: (() -> Unit)? = null,
    onFetchOnlineLyrics: (() -> Unit)? = null,
    lyricsLook: LyricsLook = LyricsLook(),
    onSelectLyricsTheme: ((LyricsTheme) -> Unit)? = null,
    onSelectLyricsSize: ((LyricsSize) -> Unit)? = null,
) {
    val showOffsetControls = state.lyrics != null &&
        !state.lyrics.instrumental &&
        state.lyrics.syncType != LyricsSyncType.PLAIN
    val canTranslate = state.lyrics != null && !state.lyrics.instrumental

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LyricsHeader(
            syncOffsetMs = state.syncOffsetMs,
            showOffsetControls = showOffsetControls,
            hasLyrics = state.lyrics != null,
            canTranslate = canTranslate,
            showTranslation = state.showTranslation,
            isTranslating = state.isTranslating,
            translationLanguage = translationLanguage,
            focusMode = focusMode,
            onToggleFocusMode = onToggleFocusMode,
            onCollapse = onCollapse,
            onAdjustOffset = onAdjustOffset,
            onImportLyrics = onImportLyrics,
            onGenerateWithGemini = onGenerateWithGemini,
            onDeleteLyrics = onDeleteLyrics,
            onToggleTranslation = onToggleTranslation,
            onSelectTranslationLanguage = onSelectTranslationLanguage,
            lyricsLook = lyricsLook,
            onSelectLyricsTheme = onSelectLyricsTheme,
            onSelectLyricsSize = onSelectLyricsSize,
        )

        when {
            state.isLoading || (!state.notFound && state.lyrics == null) -> LoadingLyrics()
            state.lyrics?.instrumental == true -> EmptyLyrics(
                titleRes = R.string.lyrics_instrumental,
                subtitleRes = R.string.lyrics_instrumental_description,
                errorMessage = state.errorMessage,
                onImportLyrics = onImportLyrics,
                onGenerateWithGemini = null,
                onFetchOnlineLyrics = null,
            )
            state.lyrics == null -> EmptyLyrics(
                titleRes = R.string.lyrics_not_available,
                subtitleRes = R.string.lyrics_not_found_description,
                errorMessage = state.errorMessage,
                onImportLyrics = onImportLyrics,
                onGenerateWithGemini = onGenerateWithGemini,
                onFetchOnlineLyrics = onFetchOnlineLyrics,
            )
            else -> LyricsContent(
                lyrics = state.lyrics,
                positionMs = positionMs,
                durationMs = durationMs,
                syncOffsetMs = state.syncOffsetMs,
                showTranslation = state.showTranslation,
                isPlaying = isPlaying,
                onSeekTo = onSeekTo,
                look = lyricsLook,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricsHeader(
    syncOffsetMs: Long,
    showOffsetControls: Boolean,
    hasLyrics: Boolean,
    canTranslate: Boolean,
    showTranslation: Boolean,
    isTranslating: Boolean,
    translationLanguage: String,
    focusMode: Boolean,
    onToggleFocusMode: (() -> Unit)?,
    onCollapse: () -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onImportLyrics: () -> Unit,
    onGenerateWithGemini: () -> Unit,
    onDeleteLyrics: () -> Unit,
    onToggleTranslation: () -> Unit,
    onSelectTranslationLanguage: (String) -> Unit,
    lyricsLook: LyricsLook,
    onSelectLyricsTheme: ((LyricsTheme) -> Unit)?,
    onSelectLyricsSize: ((LyricsSize) -> Unit)?,
) {
    val haptic = LocalHapticFeedback.current
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showStyleDialog by remember { mutableStateOf(false) }
    var showLyricsMenu by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppDimens.LyricsHeaderHeight)
            .padding(horizontal = AppDimens.ElementSpacing)
            .pointerInput(Unit) {
                var dragDistance = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { change, amount ->
                        dragDistance += amount
                        change.consume()
                    },
                    onDragEnd = {
                        if (dragDistance > AppDimens.LyricsDragThreshold.toPx()) onCollapse()
                        dragDistance = 0f
                    },
                    onDragCancel = { dragDistance = 0f },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onCollapse,
            modifier = Modifier.size(AppDimens.LyricsToolbarButtonSize),
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Collapse lyrics",
                modifier = Modifier.size(AppDimens.LyricsToolbarIconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppDimens.ShapeExtraSmall),
        ) {
            if (canTranslate) {
                Box(
                    modifier = Modifier
                        .size(AppDimens.LyricsToolbarButtonSize)
                        .clip(CircleShape)
                        .combinedClickable(
                            enabled = !isTranslating,
                            onClick = onToggleTranslation,
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showLanguageMenu = true
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isTranslating) {
                        CircularProgressIndicator(
                            strokeWidth = AppDimens.MiniPlayerProgressHeight,
                            modifier = Modifier.size(AppDimens.LyricsToolbarIconSize),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Translate,
                            contentDescription = "Translate lyrics",
                            modifier = Modifier.size(AppDimens.LyricsToolbarIconSize),
                            tint = if (showTranslation) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
            if (onToggleFocusMode != null && hasLyrics) {
                IconButton(
                    onClick = onToggleFocusMode,
                    modifier = Modifier.size(AppDimens.LyricsToolbarButtonSize),
                ) {
                    Icon(
                        imageVector = if (focusMode) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = if (focusMode) "Exit focus mode" else "Focus mode",
                        modifier = Modifier.size(AppDimens.LyricsToolbarIconSize),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { showLyricsMenu = true },
                    modifier = Modifier.size(AppDimens.LyricsToolbarButtonSize),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Lyrics options",
                        modifier = Modifier.size(AppDimens.LyricsToolbarIconSize),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                GlassDropdownMenu(
                    expanded = showLyricsMenu,
                    onDismissRequest = { showLyricsMenu = false },
                ) {
                    if (showOffsetControls) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppDimens.CardPadding, vertical = AppDimens.ShapeExtraSmall),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { onAdjustOffset(-OFFSET_STEP_MS) },
                                modifier = Modifier.size(AppDimens.LyricsToolbarButtonSize),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Remove,
                                    contentDescription = "Decrease lyrics sync offset",
                                    modifier = Modifier.size(AppDimens.LyricsToolbarIconSize),
                                )
                            }
                            Text(
                                text = "Sync ${formatSyncOffset(syncOffsetMs)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                            )
                            IconButton(
                                onClick = { onAdjustOffset(OFFSET_STEP_MS) },
                                modifier = Modifier.size(AppDimens.LyricsToolbarButtonSize),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Increase lyrics sync offset",
                                    modifier = Modifier.size(AppDimens.LyricsToolbarIconSize),
                                )
                            }
                        }
                    }
                    if (onSelectLyricsTheme != null && onSelectLyricsSize != null) {
                        DropdownMenuItem(
                            text = { Text("Lyrics style") },
                            leadingIcon = { Icon(Icons.Outlined.TextFields, contentDescription = null) },
                            onClick = {
                                showLyricsMenu = false
                                showStyleDialog = true
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.lyrics_import_lrc)) },
                        leadingIcon = { Icon(Icons.Outlined.UploadFile, contentDescription = null) },
                        onClick = {
                            showLyricsMenu = false
                            onImportLyrics()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.lyrics_generate_gemini)) },
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                        onClick = {
                            showLyricsMenu = false
                            onGenerateWithGemini()
                        },
                    )
                    if (hasLyrics) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.lyrics_delete), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                showLyricsMenu = false
                                showDeleteConfirmDialog = true
                            },
                        )
                    }
                }
            }
        }
    }

    if (showLanguageMenu) {
        Dialog(onDismissRequest = { showLanguageMenu = false }) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                elevated = true,
                blurBackdrop = true,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppDimens.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing),
                ) {
                    Text(
                        text = "Translation language",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(modifier = Modifier.height(AppDimens.ElementSpacing))
                    TRANSLATION_LANGUAGES.forEach { lang ->
                        val isSelected = lang == translationLanguage
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            subtle = !isSelected,
                            onClick = {
                                showLanguageMenu = false
                                onSelectTranslationLanguage(lang)
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = AppDimens.CardPadding,
                                        vertical = AppDimens.RowVerticalPadding,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = lang,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(AppDimens.IconSizeSmall),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { showLanguageMenu = false },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }

    if (showStyleDialog && onSelectLyricsTheme != null && onSelectLyricsSize != null) {
        LyricsStyleDialog(
            look = lyricsLook,
            onSelectTheme = onSelectLyricsTheme,
            onSelectSize = onSelectLyricsSize,
            onDismiss = { showStyleDialog = false },
        )
    }

    if (showDeleteConfirmDialog) {
        Dialog(onDismissRequest = { showDeleteConfirmDialog = false }) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                elevated = true,
                blurBackdrop = true,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppDimens.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.SectionSpacing),
                ) {
                    Text(
                        text = "Delete lyrics?",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Remove saved lyrics for this track?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(
                            AppDimens.ElementSpacing,
                            Alignment.End,
                        ),
                    ) {
                        TextButton(onClick = { showDeleteConfirmDialog = false }) {
                            Text("Cancel")
                        }
                        Button(
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            onClick = {
                                showDeleteConfirmDialog = false
                                onDeleteLyrics()
                            },
                        ) {
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }
}

private fun formatSyncOffset(syncOffsetMs: Long): String {
    val seconds = syncOffsetMs / 1000f
    return if (syncOffsetMs > 0L) {
        String.format(Locale.US, "+%.1fs", seconds)
    } else {
        String.format(Locale.US, "%.1fs", seconds)
    }
}

@Composable
private fun LoadingLyrics() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            strokeWidth = AppDimens.MiniPlayerProgressHeight,
            modifier = Modifier.size(AppDimens.LyricsLoadingSpinnerSize),
        )
        Spacer(Modifier.height(AppDimens.SectionSpacing))
        Text(stringResource(R.string.lyrics_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val EMPTY_LYRICS_SCENES = listOf(
    "empty_lyrics/pepe-music.json",
    "empty_lyrics/black-rainbow-cat.json",
    "empty_lyrics/morty-dance.json",
    "empty_lyrics/pulp-fiction-cat.json",
    "empty_lyrics/among-us.json",
    "empty_lyrics/dancing-pallbearers.json",
    "empty_lyrics/dark-knight.json",
    "empty_lyrics/detective-search.json",
    "empty_lyrics/searching.json",
    "empty_lyrics/snake-ladder.json",
)

@Composable
private fun EmptyLyrics(
    titleRes: Int,
    subtitleRes: Int,
    errorMessage: String?,
    onImportLyrics: () -> Unit,
    onGenerateWithGemini: (() -> Unit)?,
    onFetchOnlineLyrics: (() -> Unit)?,
) {
    var sceneIndex by remember { mutableIntStateOf((0 until EMPTY_LYRICS_SCENES.size).random()) }
    val composition by rememberLottieComposition(
        LottieCompositionSpec.Asset(EMPTY_LYRICS_SCENES[sceneIndex]),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppDimens.LyricsEmptyPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(AppDimens.LyricsEmptyLottieSize)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { sceneIndex = (sceneIndex + 1) % EMPTY_LYRICS_SCENES.size },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (composition != null) {
                LottieAnimation(
                    composition = composition,
                    iterations = LottieConstants.IterateForever,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    Icons.Outlined.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(AppDimens.LyricsEmptyIconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                )
            }
        }
        Spacer(Modifier.height(AppDimens.ElementSpacing))
        Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(AppDimens.ElementSpacing))
        Text(
            stringResource(subtitleRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(AppDimens.ElementSpacing))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(AppDimens.SectionSpacing))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing),
        ) {
            if (onGenerateWithGemini != null) {
                Button(onClick = onGenerateWithGemini) {
                    Text(stringResource(R.string.lyrics_generate_gemini))
                }
            }
            if (onFetchOnlineLyrics != null) {
                OutlinedButton(onClick = onFetchOnlineLyrics) {
                    Text(stringResource(R.string.lyrics_fetch_online))
                }
            }
            TextButton(onClick = onImportLyrics) {
                Text(stringResource(R.string.lyrics_import_lrc))
            }
        }
    }
}

@Composable
private fun LyricsContent(
    lyrics: TrackLyrics,
    positionMs: Long,
    durationMs: Long,
    syncOffsetMs: Long,
    showTranslation: Boolean,
    @Suppress("UNUSED_PARAMETER") isPlaying: Boolean,
    onSeekTo: (Long) -> Unit,
    look: LyricsLook,
) {
    val lines = lyrics.lines
    val effectivePositionMs = (positionMs + syncOffsetMs).coerceAtLeast(0L)

    val activeLineIndex = if (lyrics.syncType == LyricsSyncType.PLAIN) {
        if (durationMs > 0L && lines.isNotEmpty()) {
            ((effectivePositionMs.toDouble() / durationMs.toDouble()) * lines.size)
                .toInt()
                .coerceIn(0, lines.lastIndex)
        } else {
            -1
        }
    } else {
        lines.indexOfLast { line ->
            val start = line.startMs
            start != null && start <= effectivePositionMs &&
                (line.endMs == null || effectivePositionMs < line.endMs)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex >= 0) {
            val layoutInfo = listState.layoutInfo
            val targetOffset = (layoutInfo.viewportSize.height / 3).coerceAtLeast(0)
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeLineIndex }
            if (visibleItem != null) {
                val delta = (visibleItem.offset - targetOffset).toFloat()
                if (kotlin.math.abs(delta) > 2f) {
                    listState.animateScrollBy(
                        value = delta,
                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    )
                }
            } else {
                listState.animateScrollToItem(activeLineIndex, scrollOffset = -targetOffset)
            }
        }
    }

    val isLightGlass = LocalGlassColors.current.subtleRowBorder
    val isLongPause = remember(lines, activeLineIndex, effectivePositionMs, lyrics.syncType) {
        if (lyrics.syncType == LyricsSyncType.PLAIN || activeLineIndex >= 0 || lines.isEmpty()) {
            false
        } else {
            val firstStart = lines.first().startMs
            if (firstStart != null && effectivePositionMs < firstStart) {
                firstStart >= 4_000L
            } else {
                val prevIndex = lines.indexOfLast { (it.startMs ?: Long.MAX_VALUE) <= effectivePositionMs }
                if (prevIndex in 0 until lines.lastIndex) {
                    val prevEnd = lines[prevIndex].endMs ?: lines[prevIndex].startMs ?: 0L
                    val nextStart = lines[prevIndex + 1].startMs ?: 0L
                    nextStart - prevEnd >= 4_000L
                } else {
                    false
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isLongPause) {
            BreathingDotsIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = AppDimens.ElementSpacing),
            )
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .verticalEdgeFade(AppDimens.LyricsEdgeFadeHeight),
        state = listState,
        contentPadding = PaddingValues(
            horizontal = AppDimens.LyricsContentHorizontalPadding,
            vertical = AppDimens.LyricsContentVerticalPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(AppDimens.LyricsLineSpacing),
    ) {
        itemsIndexed(lines, key = { index, _ -> index }) { index, line ->
            val isActive = index == activeLineIndex
            val clickableModifier = if (lyrics.syncType != LyricsSyncType.PLAIN && line.startMs != null) {
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable {
                        line.startMs.let { start ->
                            onSeekTo((start - syncOffsetMs).coerceAtLeast(0L))
                        }
                    }
                    .padding(vertical = AppDimens.ShapeExtraSmall)
            } else {
                Modifier
            }

            val lineScale by animateFloatAsState(
                targetValue = when {
                    !look.useDepthBlur -> 1f
                    isActive || (lyrics.syncType == LyricsSyncType.PLAIN && activeLineIndex < 0) -> 1.04f
                    else -> 0.94f
                },
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                label = "lyric-line-scale",
            )
            val scaleModifier = Modifier.graphicsLayer {
                scaleX = lineScale
                scaleY = lineScale
            }
            val dofBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activeLineIndex >= 0 && look.useDepthBlur) {
                val dist = kotlin.math.abs(index - activeLineIndex)
                when {
                    dist >= 3 -> Modifier.blur(AppDimens.LyricsDofBlurFar)
                    dist == 2 -> Modifier.blur(AppDimens.LyricsDofBlurNear)
                    else -> Modifier
                }
            } else {
                Modifier
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(scaleModifier)
                    .then(dofBlurModifier)
                    .then(clickableModifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isActive && lyrics.syncType == LyricsSyncType.WORD && line.words.isNotEmpty()) {
                    SyncedWordLine(
                        line = line,
                        effectivePositionMs = effectivePositionMs,
                        look = look,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val alphaTarget = when {
                        lyrics.syncType == LyricsSyncType.PLAIN && activeLineIndex < 0 -> 0.78f
                        lyrics.syncType == LyricsSyncType.PLAIN && isActive -> 1f
                        lyrics.syncType == LyricsSyncType.PLAIN -> 0.45f
                        isActive -> 1f
                        isLightGlass -> 0.45f
                        else -> 0.32f
                    }
                    val alpha by animateFloatAsState(
                        targetValue = alphaTarget,
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                        label = "lyric-line-alpha",
                    )
                    Text(
                        text = look.text(line.text),
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                        fontSize = look.scaled(
                            when (lyrics.syncType) {
                                LyricsSyncType.PLAIN -> AppDimens.LyricsPlainFontSize
                                LyricsSyncType.WORD, LyricsSyncType.LINE -> AppDimens.LyricsWordFontSize
                            },
                        ),
                        lineHeight = look.scaled(AppDimens.LyricsLineHeight),
                        textAlign = TextAlign.Center,
                        fontWeight = look.lineWeight(
                            active = isActive,
                            lineSynced = lyrics.syncType == LyricsSyncType.LINE,
                        ),
                        fontFamily = look.fontFamily,
                        fontStyle = look.fontStyle,
                        style = TextStyle(shadow = if (isActive) look.activeLineShadow() else null),
                    )
                }
                val translated = line.translatedText?.trim()
                if (showTranslation && !translated.isNullOrBlank() && !translated.equals(line.text.trim(), ignoreCase = true)) {
                    Text(
                        text = translated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = AppDimens.ShapeExtraSmall),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (isActive) 0.9f else 0.55f,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun BreathingDotsIndicator(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "lyrics_breathing_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "dot1",
    )
    val dot2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(900, delayMillis = 250), RepeatMode.Reverse),
        label = "dot2",
    )
    val dot3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(900, delayMillis = 500), RepeatMode.Reverse),
        label = "dot3",
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(dot1, dot2, dot3).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(AppDimens.ElementSpacing)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)),
            )
        }
    }
}

@Composable
private fun SyncedWordLine(
    line: LyricLine,
    effectivePositionMs: Long,
    look: LyricsLook,
    modifier: Modifier = Modifier,
) {
    val activeWordIndex = line.words.indices.lastOrNull { index ->
        val word = line.words[index]
        val nextWordStart = line.words.getOrNull(index + 1)?.startMs
        word.startMs <= effectivePositionMs &&
            (word.endMs ?: nextWordStart ?: line.endMs)?.let { effectivePositionMs < it } != false
    } ?: -1

    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    val upcomingAlpha = if (LocalGlassColors.current.subtleRowBorder) 0.45f else 0.35f

    val (sungWeight, currentWeight, upcomingWeight) = look.wordWeights()
    val annotatedLine = buildAnnotatedString {
        line.words.forEachIndexed { index, word ->
            if (index > 0) append(" ")
            val style = when {
                index < activeWordIndex -> SpanStyle(
                    color = onSurface.copy(alpha = 0.85f),
                    fontWeight = sungWeight,
                )
                index == activeWordIndex -> SpanStyle(
                    color = look.activeWordTint(primary, onSurface),
                    fontWeight = currentWeight,
                    shadow = look.activeWordShadow(primary),
                )
                else -> SpanStyle(
                    color = onSurface.copy(alpha = upcomingAlpha),
                    fontWeight = upcomingWeight,
                )
            }
            withStyle(style) {
                append(look.text(word.text.trim()))
            }
        }
    }

    Text(
        text = annotatedLine,
        modifier = modifier,
        fontSize = look.scaled(AppDimens.LyricsWordFontSize),
        lineHeight = look.scaled(AppDimens.LyricsLineHeight),
        textAlign = TextAlign.Center,
        fontFamily = look.fontFamily,
        fontStyle = look.fontStyle,
    )
}

@Composable
internal fun LyricsSwipeHint(
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "lyrics-swipe-arrow")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse),
        label = "lyrics-swipe-arrow-motion",
    )
    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppDimens.ShapeExtraSmall),
            modifier = Modifier.padding(bottom = AppDimens.ShapeExtraSmall),
        ) {
            GlassSurface(
                modifier = Modifier.size(AppDimens.LyricsSwipeHintSize),
                shape = CircleShape,
                subtle = true,
                blurBackdrop = true,
                onClick = onExpand,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowUp,
                        contentDescription = "Swipe up to show lyrics",
                        modifier = Modifier
                            .size(AppDimens.LyricsSwipeArrowSize)
                            .graphicsLayer {
                                translationY = -progress * AppDimens.LyricsSwipeTravel.toPx()
                                alpha = 0.58f + progress * 0.42f
                            },
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Text(
                text = "Lyrics",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
