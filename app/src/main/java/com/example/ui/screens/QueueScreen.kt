package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.local.QueueItemEntity
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkHairlineDivider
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
    fullEpisodeTitles: Boolean = false,
    onBack: () -> Unit,
    onPlayItem: (QueueItemEntity) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearQueue: () -> Unit
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fallbackRowHeightPx = with(density) { 78.dp.toPx() }

    var localItems by remember(queueItems) { mutableStateOf(queueItems) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<String, Int>() }

    val totalMs = localItems.sumOf { it.durationMs }
    val adjustedMs = (totalMs / currentSpeed.coerceAtLeast(0.5f)).toLong()

    InkScreenScaffold(
        topBar = {
            InkPageHeader(
                title = "Cola inteligente (${localItems.size})",
                onBackClick = onBack,
                trailing = {
                    if (localItems.isNotEmpty()) {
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
        if (localItems.isEmpty()) {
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${localItems.size} elementos en cola",
                                        style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "Duración restante a ${String.format(Locale.US, "%.2fx", currentSpeed)}: ${formatDurationMs(adjustedMs)}",
                                        style = InkTheme.typography.caption,
                                        color = colors.inkMuted
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                InkBadge(text = formatDurationMs(adjustedMs), inverted = true)
                            }
                        }
                    }
                }

                item {
                    InkSectionHeader(title = "Orden de reproducción")
                    Text(
                        text = "Arrastra el asa izquierda para reordenar • Toca para reproducir",
                        style = InkTheme.typography.caption,
                        color = colors.inkMuted,
                        modifier = Modifier.padding(
                            start = spacing.screenHorizontal,
                            end = spacing.screenHorizontal,
                            bottom = 6.dp
                        )
                    )
                }

                itemsIndexed(localItems, key = { _, item -> item.mediaId }) { index, item ->
                    val isDragging = draggingId == item.mediaId
                    val rowShape = InkTheme.shapes.control(roundedRadius = 10.dp, pillRadius = 14.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .onSizeChanged { rowHeights[item.mediaId] = it.height }
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragOffsetY
                                    scaleX = 1.015f
                                    scaleY = 1.015f
                                }
                            }
                            .then(
                                if (isDragging) {
                                    Modifier
                                        .padding(horizontal = 8.dp)
                                        .background(colors.paper, rowShape)
                                        .border(spacing.strokeStrong, colors.borderStrong, rowShape)
                                } else {
                                    Modifier.background(colors.paper)
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = draggingId == null) { onPlayItem(item) }
                                .padding(
                                    start = if (isDragging) 4.dp else (spacing.screenHorizontal - 12.dp).coerceAtLeast(4.dp),
                                    end = if (isDragging) 4.dp else (spacing.screenHorizontal - 10.dp).coerceAtLeast(6.dp),
                                    top = 10.dp,
                                    bottom = 10.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Drag handle with full 48dp touch target
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .pointerInput(item.mediaId) {
                                        detectDragGestures(
                                            onDragStart = {
                                                val startIdx = localItems.indexOfFirst { it.mediaId == item.mediaId }
                                                if (startIdx >= 0) {
                                                    draggingId = item.mediaId
                                                    dragStartIndex = startIdx
                                                    dragOffsetY = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                }
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                if (draggingId != item.mediaId) return@detectDragGestures
                                                dragOffsetY += dragAmount.y
                                                val currentIdx = localItems.indexOfFirst { it.mediaId == item.mediaId }
                                                if (currentIdx < 0) return@detectDragGestures

                                                val stepPx = (rowHeights[item.mediaId]?.toFloat() ?: fallbackRowHeightPx)
                                                    .coerceAtLeast(48f)
                                                val threshold = stepPx * 0.55f

                                                if (dragOffsetY > threshold && currentIdx < localItems.lastIndex) {
                                                    val mutable = localItems.toMutableList()
                                                    val moved = mutable.removeAt(currentIdx)
                                                    mutable.add(currentIdx + 1, moved)
                                                    localItems = mutable
                                                    dragOffsetY -= stepPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else if (dragOffsetY < -threshold && currentIdx > 0) {
                                                    val mutable = localItems.toMutableList()
                                                    val moved = mutable.removeAt(currentIdx)
                                                    mutable.add(currentIdx - 1, moved)
                                                    localItems = mutable
                                                    dragOffsetY += stepPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onDragEnd = {
                                                val finalIdx = localItems.indexOfFirst { it.mediaId == item.mediaId }
                                                if (dragStartIndex >= 0 && finalIdx >= 0 && finalIdx != dragStartIndex) {
                                                    onMoveItem(dragStartIndex, finalIdx)
                                                }
                                                draggingId = null
                                                dragStartIndex = -1
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                localItems = queueItems
                                                draggingId = null
                                                dragStartIndex = -1
                                                dragOffsetY = 0f
                                            }
                                        )
                                    }
                                    .testTag("queue_drag_handle_$index"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Arrastrar para reordenar",
                                    tint = if (isDragging) colors.ink else colors.inkMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            InkMediaArtwork(
                                url = item.artworkUrl,
                                fallbackIcon = Icons.Rounded.Podcasts,
                                size = 46.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${item.title}",
                                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.ink,
                                    maxLines = if (fullEpisodeTitles) Int.MAX_VALUE else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${item.subtitle} • ${formatDurationMs(item.durationMs)}",
                                    style = InkTheme.typography.caption,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            InkIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Quitar de la cola",
                                bordered = false,
                                onClick = { onRemoveItem(item.mediaId) },
                                modifier = Modifier.testTag("queue_remove_btn_$index")
                            )
                        }
                        if (!isDragging) {
                            InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
                        }
                    }
                }
            }
        }
    }
}
