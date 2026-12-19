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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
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
import com.example.data.local.RadioStationEntity
import com.example.data.model.RadioStationPreview
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkDialog
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkTheme
import com.example.ui.components.InkMediaArtwork
import com.example.ui.viewmodel.AsyncLoadState

private enum class RadioTabMode(val label: String) {
    EXPLORE("Explorar"),
    FAVORITES("Favoritas"),
    RECENT("Recientes")
}

private val radioGenreTags = listOf(
    "Top" to "",
    "Noticias" to "news",
    "Jazz" to "jazz",
    "Clásica" to "classical",
    "Rock" to "rock",
    "Electrónica" to "electronic",
    "Lo-Fi" to "lofi",
    "España" to "country:ES",
    "México" to "country:MX",
    "Argentina" to "country:AR"
)

@Composable
fun RadioScreen(
    discoveryState: AsyncLoadState<List<RadioStationPreview>>,
    favorites: List<RadioStationEntity>,
    recent: List<RadioStationEntity>,
    activeMediaId: String?,
    onSearch: (query: String, tag: String, countryCode: String) -> Unit,
    onLoadTop: () -> Unit,
    onPlayPreview: (RadioStationPreview) -> Unit,
    onPlayEntity: (RadioStationEntity) -> Unit,
    onToggleFavoritePreview: (RadioStationPreview) -> Unit,
    onToggleFavoriteEntity: (RadioStationEntity) -> Unit,
    onAddCustomRadio: (name: String, url: String, tags: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    var selectedMode by remember { mutableStateOf(RadioTabMode.EXPLORE) }
    var query by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("Top") }
    var showAddDialog by remember { mutableStateOf(false) }

    val favoriteIds = remember(favorites) { favorites.map { it.stationUuid }.toSet() }

    Column(modifier = modifier.fillMaxSize().testTag("radio_screen")) {
        // Sub-tabs + Add custom URL button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioTabMode.entries.forEach { mode ->
                InkFilterChip(
                    label = if (mode == RadioTabMode.FAVORITES && favorites.isNotEmpty()) "${mode.label} (${favorites.size})" else mode.label,
                    selected = selectedMode == mode,
                    onClick = { selectedMode = mode },
                    modifier = Modifier.testTag("radio_mode_${mode.name.lowercase()}")
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            InkIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Añadir URL de radio personalizada",
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("radio_add_custom_btn")
            )
        }

        if (selectedMode == RadioTabMode.EXPLORE) {
            InkSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Buscar emisora en Radio Browser...",
                onSearch = { onSearch(query, "", "") },
                modifier = Modifier
                    .padding(horizontal = spacing.screenHorizontal, vertical = 6.dp)
                    .testTag("radio_search_bar")
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(radioGenreTags) { (label, filterVal) ->
                    InkFilterChip(
                        label = label,
                        selected = selectedGenre == label,
                        onClick = {
                            selectedGenre = label
                            when {
                                filterVal.isBlank() -> onLoadTop()
                                filterVal.startsWith("country:") -> onSearch(query, "", filterVal.removePrefix("country:"))
                                else -> onSearch(query, filterVal, "")
                            }
                        }
                    )
                }
            }
        }

        when (selectedMode) {
            RadioTabMode.EXPLORE -> {
                when (discoveryState) {
                    is AsyncLoadState.Idle, is AsyncLoadState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = colors.ink, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Consultando directorio abierto Radio Browser...", style = InkTheme.typography.subtitle)
                            }
                        }
                    }
                    is AsyncLoadState.Error -> {
                        InkEmptyState(
                            title = "Sin conexión con Radio Browser",
                            subtitle = discoveryState.message,
                            icon = Icons.Rounded.Radio,
                            actionLabel = "Reintentar",
                            onActionClick = onLoadTop
                        )
                    }
                    is AsyncLoadState.Success -> {
                        if (discoveryState.data.isEmpty()) {
                            InkEmptyState(
                                title = "Sin resultados",
                                subtitle = "Prueba otro término, género o añade tu propia URL de stream.",
                                icon = Icons.Rounded.Radio,
                                actionLabel = "Añadir URL manual",
                                onActionClick = { showAddDialog = true }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 24.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item { InkSectionHeader(title = "Emisoras abiertas ($selectedGenre)") }
                                items(discoveryState.data, key = { it.stationUuid }) { station ->
                                    val isFav = station.stationUuid in favoriteIds
                                    val isActive = station.stationUuid == activeMediaId
                                    RadioStationCard(
                                        name = station.name,
                                        subtitle = buildRadioSubtitle(station.country, station.tags, station.codec, station.bitrate),
                                        artworkUrl = station.faviconUrl,
                                        isFavorite = isFav,
                                        isPlayingHere = isActive,
                                        onPlay = { onPlayPreview(station) },
                                        onToggleFavorite = { onToggleFavoritePreview(station) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            RadioTabMode.FAVORITES -> {
                if (favorites.isEmpty()) {
                    InkEmptyState(
                        title = "Sin emisoras favoritas",
                        subtitle = "Toca el icono de corazón en cualquier emisora o añade un enlace directo.",
                        icon = Icons.Rounded.FavoriteBorder,
                        actionLabel = "Explorar emisoras",
                        onActionClick = { selectedMode = RadioTabMode.EXPLORE }
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { InkSectionHeader(title = "Mis emisoras guardadas") }
                        items(favorites, key = { it.stationUuid }) { st ->
                            RadioStationCard(
                                name = st.name,
                                subtitle = buildRadioSubtitle(st.country, st.tags, st.codec, st.bitrate),
                                artworkUrl = st.faviconUrl,
                                isFavorite = st.isFavorite,
                                isPlayingHere = st.stationUuid == activeMediaId,
                                onPlay = { onPlayEntity(st) },
                                onToggleFavorite = { onToggleFavoriteEntity(st) }
                            )
                        }
                    }
                }
            }
            RadioTabMode.RECENT -> {
                if (recent.isEmpty()) {
                    InkEmptyState(
                        title = "Sin historial de radio",
                        subtitle = "Las emisoras que sintonices aparecerán aquí para volver en un toque.",
                        icon = Icons.Rounded.Radio
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { InkSectionHeader(title = "Sintonizadas recientemente") }
                        items(recent, key = { it.stationUuid }) { st ->
                            RadioStationCard(
                                name = st.name,
                                subtitle = buildRadioSubtitle(st.country, st.tags, st.codec, st.bitrate),
                                artworkUrl = st.faviconUrl,
                                isFavorite = st.isFavorite,
                                isPlayingHere = st.stationUuid == activeMediaId,
                                onPlay = { onPlayEntity(st) },
                                onToggleFavorite = { onToggleFavoriteEntity(st) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var tags by remember { mutableStateOf("") }

        InkDialog(
            title = "Añadir emisora manual",
            onDismissRequest = { showAddDialog = false },
            dismissText = "Cancelar",
            confirmText = "Guardar",
            onConfirm = {
                onAddCustomRadio(name, url, tags)
                showAddDialog = false
            }
        ) {
            Text(
                text = "Compatible con streams Icecast, Shoutcast, MP3, AAC y HLS (.m3u8).",
                style = InkTheme.typography.subtitle
            )
            Spacer(modifier = Modifier.height(10.dp))
            InkSearchBar(
                query = name,
                onQueryChange = { name = it },
                placeholder = "Nombre de la emisora"
            )
            Spacer(modifier = Modifier.height(8.dp))
            InkSearchBar(
                query = url,
                onQueryChange = { url = it },
                placeholder = "https://stream.ejemplo.com/radio.mp3"
            )
            Spacer(modifier = Modifier.height(8.dp))
            InkSearchBar(
                query = tags,
                onQueryChange = { tags = it },
                placeholder = "Género o etiqueta (opcional)"
            )
        }
    }
}

@Composable
private fun RadioStationCard(
    name: String,
    subtitle: String,
    artworkUrl: String,
    isFavorite: Boolean,
    isPlayingHere: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val spacing = InkTheme.spacing
    Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
        InkCard(
            emphasized = isPlayingHere,
            onClick = onPlay
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InkMediaArtwork(
                    url = artworkUrl,
                    fallbackIcon = Icons.Rounded.Radio,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    if (isPlayingHere) {
                        InkBadge(text = "EN EMISIÓN", inverted = true)
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Text(
                        text = name,
                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = InkTheme.typography.caption,
                        color = InkTheme.colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                InkIconButton(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "Quitar de favoritos" else "Guardar en favoritos",
                    bordered = false,
                    onClick = onToggleFavorite
                )
                InkIconButton(
                    icon = Icons.Rounded.PlayArrow,
                    contentDescription = "Sintonizar emisora",
                    inverted = isPlayingHere,
                    onClick = onPlay
                )
            }
        }
    }
}

private fun buildRadioSubtitle(country: String, tags: String, codec: String, bitrate: Int): String {
    val cleanTag = tags.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(2).joinToString(" · ")
    val tech = listOfNotNull(
        codec.takeIf { it.isNotBlank() },
        bitrate.takeIf { it > 0 }?.let { "${it}kbps" }
    ).joinToString(" ")
    return listOf(country, cleanTag, tech).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Stream en directo" }
}
