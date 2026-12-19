package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import com.example.data.model.AudiobookCatalogSource
import com.example.data.model.AudiobookSource
import com.example.data.model.LibriVoxBookPreview
import com.example.designsystem.InkBadge
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkHairlineDivider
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
    CATALOGS("Catálogos abiertos")
}

@Composable
fun AudiobooksScreen(
    shelfBooks: List<AudiobookEntity>,
    selectedCatalog: AudiobookCatalogSource,
    libriVoxState: AsyncLoadState<List<LibriVoxBookPreview>>,
    onOpenBookDetail: (String) -> Unit,
    onPickLocalFolder: () -> Unit,
    onPickLocalFile: () -> Unit,
    onSearchLibriVox: (String, AudiobookCatalogSource) -> Unit,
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
                        subtitle = "Importa carpetas locales (M4B, MP3, OGG) con el selector seguro de Android o explora audiolibros de dominio público en Internet Archive y LibriVox.",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        actionLabel = "Explorar catálogos",
                        onActionClick = { mode = AudiobookTabMode.CATALOGS }
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { InkSectionHeader(title = "Mis audiolibros") }
                        items(shelfBooks, key = { it.id }) { book ->
                            val sourceBadge = when (book.sourceType) {
                                AudiobookSource.LOCAL_SAF.name -> "LOCAL"
                                AudiobookSource.INTERNET_ARCHIVE.name -> "ARCHIVE"
                                else -> "LIBRIVOX"
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenBookDetail(book.id) }
                                        .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InkMediaArtwork(
                                        url = book.artworkUri,
                                        fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
                                        size = 56.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            InkBadge(
                                                text = sourceBadge,
                                                inverted = false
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
                                InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
                            }
                        }
                    }
                }
            }

            AudiobookTabMode.CATALOGS -> {
                // Open public audiobook catalogs (Archive Español, LibriVox, Archive Libros, Clásicos Audio)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AudiobookCatalogSource.entries) { catalog ->
                        InkFilterChip(
                            label = catalog.label,
                            selected = selectedCatalog == catalog,
                            onClick = { onSearchLibriVox(searchQuery, catalog) },
                            modifier = Modifier.testTag("audiobook_catalog_${catalog.name.lowercase()}")
                        )
                    }
                }
                InkSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar en ${selectedCatalog.label}...",
                    onSearch = { onSearchLibriVox(searchQuery, selectedCatalog) },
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
                            title = "Error al conectar con ${selectedCatalog.label}",
                            subtitle = libriVoxState.message,
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            actionLabel = "Reintentar",
                            onActionClick = { onSearchLibriVox(searchQuery, selectedCatalog) }
                        )
                    }
                    is AsyncLoadState.Success -> {
                        if (libriVoxState.data.isEmpty()) {
                            InkEmptyState(
                                title = "Sin resultados en ${selectedCatalog.label}",
                                subtitle = "Prueba buscando autores clásicos (p. ej. Quijote, Verne, Poe, Borges, Austen).",
                                icon = Icons.AutoMirrored.Rounded.MenuBook
                            )
                        } else {
                            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                                item { InkSectionHeader(title = "Dominio público • ${selectedCatalog.label}") }
                                items(libriVoxState.data, key = { it.id }) { item ->
                                    val alreadyAdded = item.id in importedIds
                                    val sourceTag = if (item.source == AudiobookSource.INTERNET_ARCHIVE) "ARCHIVE" else "LIBRIVOX"
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (alreadyAdded) onOpenBookDetail(item.id)
                                                    else onImportLibriVoxBook(item)
                                                }
                                                .padding(
                                                    start = spacing.screenHorizontal,
                                                    end = spacing.screenHorizontal - 8.dp,
                                                    top = 11.dp,
                                                    bottom = 11.dp
                                                ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            InkMediaArtwork(
                                                url = item.artworkUrl,
                                                fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
                                                size = 54.dp
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    InkBadge(text = sourceTag, inverted = false)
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
                                                val metaLine = buildString {
                                                    append(item.author)
                                                    if (item.numSections > 0) {
                                                        append(" • ${item.numSections} capítulos")
                                                    } else if (item.source == AudiobookSource.INTERNET_ARCHIVE) {
                                                        append(" • Dominio público")
                                                    }
                                                }
                                                Text(
                                                    text = metaLine,
                                                    style = InkTheme.typography.caption,
                                                    color = colors.inkMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            InkIconButton(
                                                icon = if (alreadyAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                                                contentDescription = if (alreadyAdded) "Abrir libro" else "Añadir a estantería",
                                                inverted = alreadyAdded,
                                                bordered = !alreadyAdded,
                                                onClick = {
                                                    if (alreadyAdded) onOpenBookDetail(item.id)
                                                    else onImportLibriVoxBook(item)
                                                }
                                            )
                                        }
                                        InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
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
