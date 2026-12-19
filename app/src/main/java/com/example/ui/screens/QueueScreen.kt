package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.QueueItemEntity
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkScreenScaffold
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkTheme
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.formatDurationMs
import java.util.Locale

@Composable
fun QueueScreen(
    queueItems: List<QueueItemEntity>,
    currentSpeed: Float,
    onBack: () -> Unit,
    onPlayItem: (QueueItemEntity) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearQueue: () -> Unit
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors
    val totalMs = queueItems.sumOf { it.durationMs }
    val adjustedMs = (totalMs / currentSpeed.coerceAtLeast(0.5f)).toLong()

    InkScreenScaffold(
        topBar = {
            InkPageHeader(
                title = "Cola inteligente (${queueItems.size})",
                onBackClick = onBack,
                trailing = {
                    if (queueItems.isNotEmpty()) {
                        InkIconButton(
                            icon = Icons.Rounded.DeleteSweep,
                            contentDescription = "Vaciar cola",
                            bordered = false,
                            onClick = onClearQueue,
                            modifier = Modifier.testTag("queue_clear_btn")
                        )
                    }
                }
            )
        }
    ) { contentModifier ->
        if (queueItems.isEmpty()) {
            InkEmptyState(
                title = "Cola de reproducción vacía",
                subtitle = "Añade episodios desde la pestaña Podcasts para escucharlos en orden continuo.",
                icon = Icons.AutoMirrored.Rounded.QueueMusic
            )
        } else {
            LazyColumn(
                modifier = contentModifier.fillMaxSize().testTag("queue_screen"),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item {
                    Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp)) {
                        InkCard(emphasized = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${queueItems.size} elementos en cola",
                                        style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "Duración restante a ${String.format(Locale.US, "%.2fx", currentSpeed)}: ${formatDurationMs(adjustedMs)}",
                                        style = InkTheme.typography.caption,
                                        color = colors.inkMuted
                                    )
                                }
                                InkBadge(text = formatDurationMs(adjustedMs), inverted = true)
                            }
                        }
                    }
                }

                item { InkSectionHeader(title = "Orden de reproducción") }

                itemsIndexed(queueItems, key = { _, item -> item.mediaId }) { index, item ->
                    Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
                        InkCard(onClick = { onPlayItem(item) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InkMediaArtwork(
                                    url = item.artworkUrl,
                                    fallbackIcon = Icons.Rounded.Podcasts,
                                    size = 46.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${index + 1}. ${item.title}",
                                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.subtitle} • ${formatDurationMs(item.durationMs)}",
                                        style = InkTheme.typography.caption,
                                        color = colors.inkMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                InkIconButton(
                                    icon = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Subir en la cola",
                                    bordered = false,
                                    enabled = index > 0,
                                    onClick = { onMoveItem(index, index - 1) }
                                )
                                InkIconButton(
                                    icon = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Bajar en la cola",
                                    bordered = false,
                                    enabled = index < queueItems.lastIndex,
                                    onClick = { onMoveItem(index, index + 1) }
                                )
                                InkIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "Quitar de la cola",
                                    bordered = false,
                                    onClick = { onRemoveItem(item.mediaId) }
                                )
                                InkIconButton(
                                    icon = Icons.Rounded.PlayArrow,
                                    contentDescription = "Reproducir ahora",
                                    inverted = true,
                                    onClick = { onPlayItem(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
