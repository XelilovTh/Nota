package com.xelilovth.nota.presentation.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.xelilovth.nota.domain.model.ChartGenre
import com.xelilovth.nota.domain.model.Track
import com.xelilovth.nota.ui.components.GlassSurface
import com.xelilovth.nota.ui.components.TrackArtwork
import com.xelilovth.nota.ui.theme.AppColors
import com.xelilovth.nota.ui.theme.AppDimens

private val imageScrim = Brush.verticalGradient(
    0f to AppColors.ImageScrimTop,
    0.35f to AppColors.ImageScrimTop,
    1f to AppColors.ImageScrimBottom,
)

/** Fills the box with cover art and darkens its lower part so white text stays readable. */
@Composable
private fun BoxScope.CoverBackdrop(tracks: List<Track>) {
    when (tracks.size) {
        0 -> Unit
        in 1..3 -> CoverTile(tracks[0], Modifier.fillMaxSize())
        else -> Column(Modifier.fillMaxSize()) {
            listOf(tracks.subList(0, 2), tracks.subList(2, 4)).forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    row.forEach { track -> CoverTile(track, Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }
    if (tracks.isNotEmpty()) {
        Box(Modifier.matchParentSize().background(imageScrim))
    }
}

@Composable
private fun CoverTile(track: Track, modifier: Modifier) {
    TrackArtwork(
        trackId = track.id,
        trackUri = track.uri,
        artworkUrl = track.artworkUrl,
        modifier = modifier,
        shape = RectangleShape,
        title = track.title,
        artist = track.artist,
    )
}

/** Home card for a chart genre: the #1 track's cover with the genre name over it. */
@Composable
fun ChartGenreCard(
    genre: ChartGenre,
    cover: ChartCover?,
    onClick: () -> Unit,
) {
    val leader = cover?.track
    GlassSurface(
        modifier = Modifier.size(AppDimens.ChartGenreCardSize),
        shape = MaterialTheme.shapes.large,
        elevated = genre.id == 0,
        onClick = onClick,
    ) {
        CoverBackdrop(listOfNotNull(leader))
        val onImage = leader != null
        Column(
            modifier = Modifier.fillMaxSize().padding(AppDimens.CardPadding),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                if (genre.id == 0) Icons.Outlined.Public else Icons.Outlined.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(AppDimens.IconSizeSmall),
                tint = if (onImage) AppColors.OnImage else MaterialTheme.colorScheme.onSurface,
            )
            Column {
                Text(
                    genre.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (onImage) AppColors.OnImage else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (cover != null) {
                    Text(
                        "${cover.rank} · ${cover.track.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.OnImageVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Chart screen header: a 2x2 collage of the top covers with the genre name over it. */
@Composable
fun ChartHero(
    genre: ChartGenre,
    tracks: List<Track>,
) {
    val covers = tracks.take(4)
    GlassSurface(
        modifier = Modifier.fillMaxWidth().height(AppDimens.ChartHeroHeight),
        shape = MaterialTheme.shapes.extraLarge,
        elevated = true,
    ) {
        CoverBackdrop(covers)
        val onImage = covers.isNotEmpty()
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(AppDimens.CardPadding),
        ) {
            Text(
                genre.name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (onImage) AppColors.OnImage else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                if (tracks.isEmpty()) "Most played right now" else "${tracks.size} songs · most played right now",
                style = MaterialTheme.typography.bodySmall,
                color = if (onImage) AppColors.OnImageVariant else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
