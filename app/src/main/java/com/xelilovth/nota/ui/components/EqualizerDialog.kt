package com.xelilovth.nota.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import com.xelilovth.nota.domain.model.AppSettings
import com.xelilovth.nota.ui.theme.AppDimens
import kotlin.math.roundToInt

@Composable
fun EqualizerDialog(
    settings: AppSettings,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (String, List<Float>) -> Unit,
    onChangeBand: (Int, Float) -> Unit,
    onToggleNormalize: (Boolean) -> Unit,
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
                    .heightIn(max = AppDimens.SheetMaxHeight)
                    .padding(AppDimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing),
            ) {
                Text("Equalizer & Audio", style = MaterialTheme.typography.titleLarge)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Normalize volume", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Balances quiet and loud tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.normalizeVolume,
                        onCheckedChange = onToggleNormalize,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("10-band Equalizer", style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = settings.eqEnabled,
                        onCheckedChange = onToggleEq,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing),
                ) {
                    AppSettings.EQ_PRESETS.forEach { (name, bands) ->
                        FilterChip(
                            selected = settings.eqPreset == name,
                            onClick = { onSelectPreset(name, bands) },
                            label = { Text(name) },
                            shape = CircleShape,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.ShapeExtraSmall),
                ) {
                    AppSettings.EQ_FREQUENCIES_HZ.forEachIndexed { index, freqHz ->
                        val valueDb = settings.eqBandsDb.getOrNull(index) ?: 0f
                        val freqLabel = if (freqHz >= 1_000) "${freqHz / 1_000}kHz" else "${freqHz}Hz"
                        val dbLabel = "${if (valueDb > 0f) "+" else ""}${valueDb.roundToInt()} dB"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing),
                        ) {
                            Text(
                                text = freqLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(AppDimens.LyricsHandleWidth),
                            )
                            Slider(
                                value = valueDb,
                                onValueChange = { next -> onChangeBand(index, next) },
                                valueRange = -12f..12f,
                                enabled = settings.eqEnabled,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = dbLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(AppDimens.LyricsHandleWidth),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Done")
                    }
                }
            }
        }
    }
}
