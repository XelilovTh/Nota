package com.xelilovth.nota.presentation.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xelilovth.nota.domain.repository.FeedbackCategory
import com.xelilovth.nota.domain.repository.FeedbackResult
import com.xelilovth.nota.ui.components.GlassSurface
import com.xelilovth.nota.ui.theme.AppDimens

/** "Send feedback" dialog: the message reaches the developer's Telegram via nota-web /api/feedback. */
@Composable
fun FeedbackDialog(
    onDismiss: () -> Unit,
    viewModel: FeedbackViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.result) {
        if (state.result == FeedbackResult.SENT) {
            Toast.makeText(context, "Thanks! Your message was sent.", Toast.LENGTH_SHORT).show()
            viewModel.acknowledgeSent()
            onDismiss()
        }
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
    )

    Dialog(onDismissRequest = { if (!state.isSending) onDismiss() }) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            elevated = true,
            blurBackdrop = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(AppDimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(AppDimens.SectionSpacing),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing)) {
                    Text("Send feedback", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Ideas, complaints, bugs: anything. The developer reads every message.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing)) {
                    FeedbackCategory.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing),
                        ) {
                            pair.forEach { category ->
                                val selected = state.category == category
                                GlassSurface(
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape,
                                    elevated = selected,
                                    subtle = !selected,
                                    onClick = { viewModel.setCategory(category) },
                                ) {
                                    Text(
                                        text = category.label(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = AppDimens.RowVerticalPadding),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    subtle = false,
                ) {
                    TextField(
                        value = state.message,
                        onValueChange = viewModel::setMessage,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("What do you like, what would you change?") },
                        minLines = 4,
                        maxLines = 8,
                        enabled = !state.isSending,
                        colors = fieldColors,
                    )
                }

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    subtle = false,
                ) {
                    TextField(
                        value = state.contact,
                        onValueChange = viewModel::setContact,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Email or Telegram (optional)") },
                        singleLine = true,
                        enabled = !state.isSending,
                        colors = fieldColors,
                    )
                }

                Text(
                    "Nota version, Android version and phone model are attached to help fix bugs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                when (state.result) {
                    FeedbackResult.RATE_LIMITED -> FeedbackError("Too many messages today. Please try again tomorrow.")
                    FeedbackResult.FAILED -> FeedbackError("Couldn't send it. Check your connection and try again.")
                    else -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppDimens.ElementSpacing, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss, enabled = !state.isSending) {
                        Text("Cancel")
                    }
                    Button(onClick = viewModel::send, enabled = state.canSend) {
                        if (state.isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(AppDimens.IconSizeSmall),
                                strokeWidth = AppDimens.BorderWidth,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text("Send")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackError(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

private fun FeedbackCategory.label(): String = when (this) {
    FeedbackCategory.IDEA -> "Idea"
    FeedbackCategory.COMPLAINT -> "Complaint"
    FeedbackCategory.BUG -> "Bug"
    FeedbackCategory.OTHER -> "Other"
}
