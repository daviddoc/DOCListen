package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AudiobookChapterEntity
import com.example.data.local.AudiobookEntity
import com.example.data.model.AudiobookSource
import com.example.data.remote.RssAndOpmlParser
import com.example.designsystem.InkBadge
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkHairlineDivider
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkPrimaryButton
import com.example.designsystem.InkScreenScaffold
import com.example.designsystem.InkSearchBar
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
    noteCounts: Map<String, Int> = emptyMap(),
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

            var chapterQuery by remember { mutableStateOf("") }
            var expandBookDesc by remember { mutableStateOf(false) }
            val cleanBookDescription = remember(book.description) {
                RssAndOpmlParser.stripHtml(book.description)
            }
            val filteredChapters = remember(chapters, chapterQuery) {
                val q = chapterQuery.trim()
                if (q.isBlank()) chapters
                else chapters.filter {
                    it.title.contains(q, ignoreCase = true) || "${it.chapterIndex + 1}".contains(q)
                }
            }

            LazyColumn(
                modifier = contentModifier.fillMaxSize().testTag("audiobook_detail_screen"),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InkMediaArtwork(
                                url = book.artworkUri,
                                fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
                                size = 80.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val sourceLabel = when (book.sourceType) {
                                    AudiobookSource.LOCAL_SAF.name -> "LOCAL SAF"
                                    AudiobookSource.INTERNET_ARCHIVE.name -> "ARCHIVE.ORG"
                                    else -> "LIBRIVOX"
                                }
                                InkBadge(
                                    text = sourceLabel,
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
                                val totalBookNotes = chapters.sumOf { noteCounts[it.chapterId] ?: 0 }
                                Text(
                                    text = buildString {
                                        append("${chapters.size} capítulos • $offlineCount offline")
                                        if (totalBookNotes > 0) {
                                            append(" • ")
                                            append(if (totalBookNotes == 1) "1 nota" else "$totalBookNotes notas")
                                        }
                                    },
                                    style = InkTheme.typography.caption,
                                    color = colors.inkMuted
                                )
                            }
                        }
                        if (cleanBookDescription.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = cleanBookDescription,
                                style = InkTheme.typography.subtitle,
                                color = colors.inkSecondary,
                                maxLines = if (expandBookDesc) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (cleanBookDescription.length > 130) {
                                Text(
                                    text = if (expandBookDesc) "Mostrar menos" else "Leer sinopsis completa",
                                    style = InkTheme.typography.caption.copy(fontWeight = FontWeight.Bold),
                                    color = colors.ink,
                                    modifier = Modifier
                                        .clickable { expandBookDesc = !expandBookDesc }
                                        .padding(top = 6.dp, bottom = 2.dp)
                                )
                            }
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
                            if (book.sourceType != AudiobookSource.LOCAL_SAF.name && offlineCount < chapters.size) {
                                InkOutlinedButton(
                                    text = "Offline",
                                    icon = Icons.Rounded.Download,
                                    onClick = { onDownloadAll(book.id) },
                                    modifier = Modifier.weight(1f).testTag("audiobook_download_btn")
                                )
                            }
                        }
                    }
                    InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
                }

                if (chapters.size > 5) {
                    item {
                        InkSearchBar(
                            query = chapterQuery,
                            onQueryChange = { chapterQuery = it },
                            placeholder = "Buscar capítulo por título o número...",
                            modifier = Modifier
                                .padding(horizontal = spacing.screenHorizontal, vertical = 4.dp)
                                .testTag("audiobook_chapter_search")
                        )
                    }
                }

                item { InkSectionHeader(title = "Capítulos (${filteredChapters.size})") }

                items(filteredChapters, key = { it.chapterId }) { ch ->
                    val isPlayingHere = ch.chapterId == activeMediaId
                    val isCurrentBookmark = isPlayingHere || ch.chapterIndex == book.currentChapterIndex
                    val meta = buildString {
                        if (ch.durationMs > 0) append(formatDurationMs(ch.durationMs))
                        if (ch.downloadStatus == "COMPLETED") {
                            if (isNotEmpty()) append(" • ")
                            append("Offline")
                        } else if (ch.downloadStatus == "DOWNLOADING" || ch.downloadStatus == "QUEUED") {
                            if (isNotEmpty()) append(" • ")
                            append("Descargando...")
                        }
                    }.ifBlank { "Capítulo" }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPlayBook(book, chapters, ch.chapterIndex) }
                                .padding(
                                    start = if (isCurrentBookmark) 0.dp else spacing.screenHorizontal,
                                    end = spacing.screenHorizontal - 8.dp,
                                    top = 12.dp,
                                    bottom = 12.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isCurrentBookmark) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(44.dp)
                                        .background(colors.ink)
                                )
                                Spacer(modifier = Modifier.width(spacing.screenHorizontal - 4.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ch.chapterIndex + 1}. ${ch.title}",
                                    style = InkTheme.typography.title.copy(
                                        fontWeight = if (isCurrentBookmark) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        fontSize = 18.sp,
                                        lineHeight = 23.sp
                                    ),
                                    color = colors.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                val chNotes = noteCounts[ch.chapterId] ?: 0
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isPlayingHere) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = "Reproduciendo",
                                            tint = colors.ink,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "SONANDO ·",
                                            style = InkTheme.typography.badge.copy(fontWeight = FontWeight.Bold),
                                            color = colors.ink
                                        )
                                    }
                                    if (chNotes > 0) {
                                        InkBadge(
                                            text = if (chNotes == 1) "1 NOTA" else "$chNotes NOTAS",
                                            inverted = true
                                        )
                                    }
                                    Text(
                                        text = meta,
                                        style = InkTheme.typography.caption,
                                        color = colors.inkMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            InkIconButton(
                                icon = if (isPlayingHere) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                                contentDescription = "Reproducir capítulo ${ch.chapterIndex + 1}",
                                bordered = false,
                                onClick = { onPlayBook(book, chapters, ch.chapterIndex) }
                            )
                        }
                        InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
                    }
                }
            }
        }
    }
}
