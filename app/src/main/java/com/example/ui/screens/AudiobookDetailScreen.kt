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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AudiobookChapterEntity
import com.example.data.local.AudiobookEntity
import com.example.data.model.AudiobookSource
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkListRow
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkPrimaryButton
import com.example.designsystem.InkScreenScaffold
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkTheme
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.InkProgressBar
import com.example.ui.components.formatDurationMs

@Composable
fun AudiobookDetailScreen(
    book: AudiobookEntity?,
    chapters: List<AudiobookChapterEntity>,
    activeMediaId: String?,
    onBack: () -> Unit,
    onPlayBook: (AudiobookEntity, List<AudiobookChapterEntity>, Int?) -> Unit,
    onDownloadAll: (String) -> Unit,
    onDeleteBook: (String) -> Unit
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors

    InkScreenScaffold(
        topBar = {
            InkPageHeader(
                title = book?.title ?: "Audiolibro",
                onBackClick = onBack,
                trailing = {
                    if (book != null) {
                        InkIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar audiolibro",
                            bordered = false,
                            onClick = {
                                onDeleteBook(book.id)
                                onBack()
                            }
                        )
                    }
                }
            )
        }
    ) { contentModifier ->
        if (book == null) {
            InkEmptyState(
                title = "Audiolibro no encontrado",
                subtitle = "Este título ya no está disponible en la biblioteca.",
                icon = Icons.AutoMirrored.Rounded.MenuBook
            )
        } else {
            val completedBeforeMs = chapters
                .filter { it.chapterIndex < book.currentChapterIndex }
                .sumOf { it.durationMs }
            val elapsedTotalMs = completedBeforeMs + book.currentPositionMs
            val totalMs = book.totalDurationMs.takeIf { it > 0 } ?: chapters.sumOf { it.durationMs }
            val overallProgress = if (totalMs > 0) (elapsedTotalMs.toFloat() / totalMs).coerceIn(0f, 1f) else 0f
            val offlineCount = chapters.count { it.downloadStatus == "COMPLETED" }

            LazyColumn(
                modifier = contentModifier.fillMaxSize().testTag("audiobook_detail_screen"),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item {
                    Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)) {
                        InkCard(emphasized = true) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InkMediaArtwork(
                                    url = book.artworkUri,
                                    fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
                                    size = 76.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    InkBadge(
                                        text = if (book.sourceType == AudiobookSource.LOCAL_SAF.name) "LOCAL SAF" else "LIBRIVOX",
                                        inverted = true
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = book.title,
                                        style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = book.author,
                                        style = InkTheme.typography.subtitle,
                                        color = colors.inkSecondary
                                    )
                                    Text(
                                        text = "${chapters.size} capítulos • $offlineCount offline",
                                        style = InkTheme.typography.caption,
                                        color = colors.inkMuted
                                    )
                                }
                            }
                            if (book.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = book.description,
                                    style = InkTheme.typography.subtitle,
                                    maxLines = 4
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Progreso total (${(overallProgress * 100).toInt()}%)",
                                    style = InkTheme.typography.caption,
                                    color = colors.inkSecondary
                                )
                                Text(
                                    text = "${formatDurationMs(elapsedTotalMs)} / ${formatDurationMs(totalMs)}",
                                    style = InkTheme.typography.caption,
                                    color = colors.inkMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            InkProgressBar(progress = overallProgress)
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InkPrimaryButton(
                                    text = if (book.currentPositionMs > 0 || book.currentChapterIndex > 0) "Reanudar" else "Escuchar",
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = { onPlayBook(book, chapters, null) },
                                    modifier = Modifier.weight(1f).testTag("audiobook_play_btn")
                                )
                                if (book.sourceType == AudiobookSource.LIBRIVOX.name && offlineCount < chapters.size) {
                                    InkOutlinedButton(
                                        text = "Offline",
                                        icon = Icons.Rounded.Download,
                                        onClick = { onDownloadAll(book.id) },
                                        modifier = Modifier.weight(1f).testTag("audiobook_download_btn")
                                    )
                                }
                            }
                        }
                    }
                }

                item { InkSectionHeader(title = "Capítulos (${chapters.size})") }

                items(chapters, key = { it.chapterId }) { ch ->
                    val isCurrent = ch.chapterId == activeMediaId || ch.chapterIndex == book.currentChapterIndex
                    InkListRow(
                        title = "${ch.chapterIndex + 1}. ${ch.title}",
                        subtitle = buildString {
                            if (ch.durationMs > 0) append(formatDurationMs(ch.durationMs))
                            if (ch.downloadStatus == "COMPLETED") {
                                if (isNotEmpty()) append(" • ")
                                append("Offline")
                            } else if (ch.downloadStatus == "DOWNLOADING" || ch.downloadStatus == "QUEUED") {
                                if (isNotEmpty()) append(" • ")
                                append("Descargando...")
                            }
                        }.ifBlank { "Capítulo" },
                        accentBar = isCurrent,
                        onClick = { onPlayBook(book, chapters, ch.chapterIndex) },
                        trailing = {
                            InkIconButton(
                                icon = Icons.Rounded.PlayArrow,
                                contentDescription = "Reproducir capítulo ${ch.chapterIndex + 1}",
                                inverted = ch.chapterId == activeMediaId,
                                onClick = { onPlayBook(book, chapters, ch.chapterIndex) }
                            )
                        }
                    )
                }
            }
        }
    }
}
