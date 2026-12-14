package com.xelilovth.nota.presentation.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import com.xelilovth.nota.domain.model.LyricsSize
import com.xelilovth.nota.domain.model.LyricsTheme
import com.xelilovth.nota.ui.components.GlassSurface
import com.xelilovth.nota.ui.theme.AppDimens

/** Lyrics menu > Lyrics style: five themes with a live preview of each name, and a Small / Medium / Large row. */
@Composable
internal fun LyricsStyleDialog(
    look: LyricsLook,
    onSelectTheme: (LyricsTheme) -> Unit,
    onSelectSize: (LyricsSize) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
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
                Text(text = "Lyrics style", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(AppDimens.ElementSpacing))
                LyricsTheme.entries.forEach { theme ->
                    val selected = theme == look.theme
                    val preview = LyricsLook(theme = theme)
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        subtle = !selected,
                        onClick = { onSelectTheme(theme) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppDimens.CardPadding, vertical = AppDimens.RowVerticalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = preview.text(theme.label),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = preview.lineWeight(active = true, lineSynced = false),
                                fontFamily = preview.fontFamily,
                                fontStyle = preview.fontStyle,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    modifier = Modifier.size(AppDimens.IconSizeSmall),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(AppDimens.ElementSpacing))
                Text(
                    text = "Size",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing),
                ) {
                    LyricsSize.entries.forEach { size ->
                        val selected = size == look.size
                        GlassSurface(
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            subtle = !selected,
                            onClick = { onSelectSize(size) },
                        ) {
                            Text(
                                text = size.label,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = AppDimens.RowVerticalPadding),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Done")
                }
            }
        }
    }
}
