package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.local.AudiobookEntity
import com.example.data.model.AudiobookSource
import com.example.data.model.LibriVoxBookPreview
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkTheme
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.formatDurationMs
import com.example.ui.viewmodel.AsyncLoadState

private enum class AudiobookTabMode(val label: String) {
    SHELF("Mi Estantería"),
    LIBRIVOX("Catálogo LibriVox")
}

@Composable
fun AudiobooksScreen(
    shelfBooks: List<AudiobookEntity>,
    libriVoxState: AsyncLoadState<List<LibriVoxBookPreview>>,
    onOpenBookDetail: (String) -> Unit,
    onPickLocalFolder: () -> Unit,
    onPickLocalFile: () -> Unit,
    onSearchLibriVox: (String) -> Unit,
    onImportLibriVoxBook: (LibriVoxBookPreview) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors
    var mode by remember { mutableStateOf(AudiobookTabMode.SHELF) }
    var searchQuery by remember { mutableStateOf("") }

    val importedIds = remember(shelfBooks) { shelfBooks.map { it.id }.toSet() }

    Column(modifier = modifier.fillMaxSize().testTag("audiobooks_screen")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AudiobookTabMode.entries.forEach { m ->
                val count = if (m == AudiobookTabMode.SHELF && shelfBooks.isNotEmpty()) " (${shelfBooks.size})" else ""
                InkFilterChip(
                    label = "${m.label}$count",
                    selected = mode == m,
                    onClick = { mode = m },
                    modifier = Modifier.testTag("audiobook_mode_${m.name.lowercase()}")
                )
            }
        }

        // Local SAF Import Actions (zero broad storage permissions!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InkOutlinedButton(
                text = "Carpeta M4B/MP3",
                icon = Icons.Rounded.FolderOpen,
                onClick = onPickLocalFolder,
                modifier = Modifier.weight(1f).testTag("audiobook_pick_folder_btn")
            )
            InkOutlinedButton(
                text = "Archivo suelto",
                icon = Icons.Rounded.AudioFile,
                onClick = onPickLocalFile,
                modifier = Modifier.weight(1f).testTag("audiobook_pick_file_btn")
            )
        }

        when (mode) {
            AudiobookTabMode.SHELF -> {
                if (shelfBooks.isEmpty()) {
                    InkEmptyState(
                        title = "Tu estantería está vacía",
                        subtitle = "Importa carpetas locales (M4B, MP3, OGG) con el selector seguro de Android o añade clásicos gratuitos de LibriVox.",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        actionLabel = "Explorar LibriVox",
                        onActionClick = { mode = AudiobookTabMode.LIBRIVOX }
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { InkSectionHeader(title = "Mis audiolibros") }
                        items(shelfBooks, key = { it.id }) { book ->
                            Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
                                InkCard(onClick = { onOpenBookDetail(book.id) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        InkMediaArtwork(
                                            url = book.artworkUri,
                                            fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
                                            size = 58.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                InkBadge(
                                                    text = if (book.sourceType == AudiobookSource.LOCAL_SAF.name) "LOCAL" else "LIBRIVOX",
                                                    inverted = book.sourceType == AudiobookSource.LOCAL_SAF.name
                                                )
                                                InkBadge(
                                                    text = "CAP ${book.currentChapterIndex + 1}",
                                                    inverted = false
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = book.title,
                                                style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${book.author} • ${formatDurationMs(book.totalDurationMs)}",
                                                style = InkTheme.typography.caption,
                                                color = colors.inkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AudiobookTabMode.LIBRIVOX -> {
                InkSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar título o autor en LibriVox...",
                    onSearch = { onSearchLibriVox(searchQuery) },
                    modifier = Modifier
                        .padding(horizontal = spacing.screenHorizontal, vertical = 6.dp)
                        .testTag("librivox_search_bar")
                )

                when (libriVoxState) {
                    is AsyncLoadState.Idle, is AsyncLoadState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.ink, strokeWidth = 2.dp)
                        }
                    }
                    is AsyncLoadState.Error -> {
                        InkEmptyState(
                            title = "Error al conectar con LibriVox",
                            subtitle = libriVoxState.message,
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            actionLabel = "Reintentar",
                            onActionClick = { onSearchLibriVox(searchQuery) }
                        )
                    }
                    is AsyncLoadState.Success -> {
                        if (libriVoxState.data.isEmpty()) {
                            InkEmptyState(
                                title = "Sin resultados en LibriVox",
                                subtitle = "Prueba buscando en inglés o español (p. ej. Quijote, Poe, Austen, Verne).",
                                icon = Icons.AutoMirrored.Rounded.MenuBook
                            )
                        } else {
                            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                                item { InkSectionHeader(title = "Dominio público LibriVox") }
                                items(libriVoxState.data, key = { it.id }) { item ->
                                    val alreadyAdded = item.id in importedIds
                                    Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
                                        InkCard(
                                            emphasized = alreadyAdded,
                                            onClick = {
                                                if (alreadyAdded) onOpenBookDetail(item.id)
                                                else onImportLibriVoxBook(item)
                                            }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        if (item.language.isNotBlank()) {
                                                            InkBadge(text = item.language, inverted = false)
                                                        }
                                                        if (item.totalTime.isNotBlank()) {
                                                            InkBadge(text = item.totalTime, inverted = false)
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = item.title,
                                                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${item.author} • ${item.numSections} capítulos",
                                                        style = InkTheme.typography.caption,
                                                        color = colors.inkMuted,
                                                        maxLines = 1
                                                    )
                                                }
                                                InkIconButton(
                                                    icon = if (alreadyAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                                                    contentDescription = if (alreadyAdded) "Abrir libro" else "Añadir a estantería",
                                                    inverted = alreadyAdded,
                                                    onClick = {
                                                        if (alreadyAdded) onOpenBookDetail(item.id)
                                                        else onImportLibriVoxBook(item)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
