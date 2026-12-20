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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RadioStationEntity
import com.example.data.model.RadioDefaultSection
import com.example.data.model.RadioStationPreview
import com.example.designsystem.InkCompactTag
import com.example.designsystem.InkDialog
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkHairlineDivider
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkTheme
import com.example.designsystem.InkUnderlineTabs
import com.example.ui.components.InkListSkeleton
import com.example.ui.components.InkMediaArtwork
import com.example.ui.viewmodel.AsyncLoadState

private enum class RadioTabMode(val label: String) {
    SPAIN("España"),
    EXPLORE("Explorar"),
    FAVORITES("Favoritas"),
    RECENT("Recientes")
}

private data class SpainRadioFilter(
    val label: String,
    val query: String = "",
    val tag: String = ""
)

private val spainRadioFilters = listOf(
    SpainRadioFilter("Todas"),
    SpainRadioFilter("80's", tag = "80s"),
    SpainRadioFilter("Eurodance", tag = "eurodance"),
    SpainRadioFilter("Noticias", tag = "news"),
    SpainRadioFilter("Música", tag = "music"),
    SpainRadioFilter("Deportes", tag = "sport"),
    SpainRadioFilter("RNE", query = "RNE"),
    SpainRadioFilter("Cadena SER", query = "SER"),
    SpainRadioFilter("COPE", query = "COPE"),
    SpainRadioFilter("Onda Cero", query = "Onda Cero"),
    SpainRadioFilter("Radio 3", query = "Radio 3"),
    SpainRadioFilter("Rock FM", query = "Rock FM"),
    SpainRadioFilter("LOS40", query = "LOS40"),
    SpainRadioFilter("Catalunya", query = "Catalunya"),
    SpainRadioFilter("Euskadi", query = "Euskadi")
)

private val radioGenreTags = listOf(
    "Top" to "",
    "80's" to "80s",
    "Eurodance" to "eurodance",
    "Noticias" to "news",
    "Jazz" to "jazz",
    "Clásica" to "classical",
    "Rock" to "rock",
    "Electrónica" to "electronic",
    "Lo-Fi" to "lofi",
    "México" to "country:MX",
    "Argentina" to "country:AR",
    "Colombia" to "country:CO"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadioScreen(
    defaultSection: RadioDefaultSection,
    spainState: AsyncLoadState<List<RadioStationPreview>>,
    discoveryState: AsyncLoadState<List<RadioStationPreview>>,
    favorites: List<RadioStationEntity>,
    recent: List<RadioStationEntity>,
    activeMediaId: String?,
    onEnsureSpainLoaded: () -> Unit = {},
    onEnsureExploreLoaded: () -> Unit = {},
    onSearchSpain: (query: String, tag: String) -> Unit,
    onSearch: (query: String, tag: String, countryCode: String) -> Unit,
    onLoadTop: () -> Unit,
    onPlayPreview: (RadioStationPreview) -> Unit,
    onPlayEntity: (RadioStationEntity) -> Unit,
    onToggleFavoritePreview: (RadioStationPreview) -> Unit,
    onToggleFavoriteEntity: (RadioStationEntity) -> Unit,
    onAddCustomRadio: (name: String, url: String, tags: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = InkTheme.spacing
    val initialIndex = remember(defaultSection) {
        RadioTabMode.entries.indexOf(
            when (defaultSection) {
                RadioDefaultSection.SPAIN -> RadioTabMode.SPAIN
                RadioDefaultSection.EXPLORE -> RadioTabMode.EXPLORE
                RadioDefaultSection.FAVORITES -> RadioTabMode.FAVORITES
                RadioDefaultSection.RECENT -> RadioTabMode.RECENT
            }
        ).coerceAtLeast(0)
    }
    var selectedTabIndex by rememberSaveable(initialIndex) { mutableIntStateOf(initialIndex) }

    LaunchedEffect(selectedTabIndex) {
        when (RadioTabMode.entries[selectedTabIndex]) {
            RadioTabMode.SPAIN -> onEnsureSpainLoaded()
            RadioTabMode.EXPLORE -> onEnsureExploreLoaded()
            RadioTabMode.FAVORITES, RadioTabMode.RECENT -> Unit
        }
    }

    var spainQuery by remember { mutableStateOf("") }
    var selectedSpainFilter by remember { mutableStateOf("Todas") }
    var spainTag by remember { mutableStateOf("") }
    var globalQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("Top") }
    var globalFilterVal by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val favoriteIds = remember(favorites) { favorites.map { it.stationUuid }.toSet() }

    val radioTabLabels = remember(favorites.size) {
        RadioTabMode.entries.map { mode ->
            if (mode == RadioTabMode.FAVORITES && favorites.isNotEmpty()) "${mode.label} (${favorites.size})" else mode.label
        }
    }

    val refreshExplore: () -> Unit = {
        when {
            globalFilterVal.isBlank() && globalQuery.isBlank() -> onLoadTop()
            globalFilterVal.startsWith("country:") -> onSearch(globalQuery, "", globalFilterVal.removePrefix("country:"))
            else -> onSearch(globalQuery, globalFilterVal, "")
        }
    }

    Column(modifier = modifier.fillMaxSize().testTag("radio_screen")) {
        InkUnderlineTabs(
            tabs = radioTabLabels,
            selectedIndex = selectedTabIndex,
            onSelect = { idx -> selectedTabIndex = idx },
            trailing = {
                InkIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Añadir URL de radio personalizada",
                    bordered = false,
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("radio_add_custom_btn")
                )
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (RadioTabMode.entries[selectedTabIndex]) {
                RadioTabMode.SPAIN -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        InkSearchBar(
                            query = spainQuery,
                            onQueryChange = { spainQuery = it },
                            placeholder = "Buscar emisora española (RNE, SER, COPE, local...)",
                            onSearch = {
                                selectedSpainFilter = if (spainQuery.isBlank()) "Todas" else "Búsqueda"
                                spainTag = ""
                                onSearchSpain(spainQuery, "")
                            },
                            modifier = Modifier
                                .padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)
                                .testTag("radio_spain_search_bar")
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(spainRadioFilters) { filter ->
                                InkCompactTag(
                                    label = filter.label,
                                    selected = selectedSpainFilter == filter.label,
                                    onClick = {
                                        selectedSpainFilter = filter.label
                                        spainQuery = filter.query
                                        spainTag = filter.tag
                                        onSearchSpain(filter.query, filter.tag)
                                    }
                                )
                            }
                        }
                        RemoteRadioListContent(
                            state = spainState,
                            sectionTitle = "Radios de España ($selectedSpainFilter)",
                            emptySubtitle = "Prueba otra emisora o añade directamente su URL de stream.",
                            favoriteIds = favoriteIds,
                            activeMediaId = activeMediaId,
                            onRefresh = { onSearchSpain(spainQuery, spainTag) },
                            onAddCustom = { showAddDialog = true },
                            onPlayPreview = onPlayPreview,
                            onToggleFavoritePreview = onToggleFavoritePreview
                        )
                    }
                }

                RadioTabMode.EXPLORE -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        InkSearchBar(
                            query = globalQuery,
                            onQueryChange = { globalQuery = it },
                            placeholder = "Buscar emisora en todo el mundo...",
                            onSearch = { onSearch(globalQuery, "", "") },
                            modifier = Modifier
                                .padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)
                                .testTag("radio_search_bar")
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(radioGenreTags) { (label, filterVal) ->
                                InkCompactTag(
                                    label = label,
                                    selected = selectedGenre == label,
                                    onClick = {
                                        selectedGenre = label
                                        globalFilterVal = filterVal
                                        when {
                                            filterVal.isBlank() -> onLoadTop()
                                            filterVal.startsWith("country:") -> onSearch(globalQuery, "", filterVal.removePrefix("country:"))
                                            else -> onSearch(globalQuery, filterVal, "")
                                        }
                                    }
                                )
                            }
                        }
                        RemoteRadioListContent(
                            state = discoveryState,
                            sectionTitle = "Emisoras abiertas ($selectedGenre)",
                            emptySubtitle = "Prueba otro término, género o añade tu propia URL de stream.",
                            favoriteIds = favoriteIds,
                            activeMediaId = activeMediaId,
                            onRefresh = refreshExplore,
                            onAddCustom = { showAddDialog = true },
                            onPlayPreview = onPlayPreview,
                            onToggleFavoritePreview = onToggleFavoritePreview
                        )
                    }
                }

                RadioTabMode.FAVORITES -> {
                    if (favorites.isEmpty()) {
                        InkEmptyState(
                            title = "Sin emisoras favoritas",
                            subtitle = "Toca el icono de corazón en cualquier emisora o añade un enlace directo.",
                            icon = Icons.Rounded.FavoriteBorder,
                            actionLabel = "Ver radios de España",
                            onActionClick = {
                                selectedTabIndex = RadioTabMode.entries.indexOf(RadioTabMode.SPAIN)
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            item(contentType = "section_header") { InkSectionHeader(title = "Mis emisoras guardadas") }
                            items(favorites, key = { it.stationUuid }, contentType = { "radio_row" }) { st ->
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
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            item(contentType = "section_header") { InkSectionHeader(title = "Sintonizadas recientemente") }
                            items(recent, key = { it.stationUuid }, contentType = { "radio_row" }) { st ->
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemoteRadioListContent(
    state: AsyncLoadState<List<RadioStationPreview>>,
    sectionTitle: String,
    emptySubtitle: String,
    favoriteIds: Set<String>,
    activeMediaId: String?,
    onRefresh: () -> Unit,
    onAddCustom: () -> Unit,
    onPlayPreview: (RadioStationPreview) -> Unit,
    onToggleFavoritePreview: (RadioStationPreview) -> Unit
) {
    val colors = InkTheme.colors
    val pullState = rememberPullToRefreshState()
    val isRefreshing = state is AsyncLoadState.Loading

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullState,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = isRefreshing,
                containerColor = colors.ink,
                color = colors.paper,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = Modifier.fillMaxSize()
    ) {
        when (state) {
            is AsyncLoadState.Idle, is AsyncLoadState.Loading -> {
                InkListSkeleton(count = 7)
            }
            is AsyncLoadState.Error -> {
                InkEmptyState(
                    title = "Sin conexión con Radio Browser",
                    subtitle = state.message,
                    icon = Icons.Rounded.Radio,
                    actionLabel = "Reintentar",
                    onActionClick = onRefresh
                )
            }
            is AsyncLoadState.Success -> {
                if (state.data.isEmpty()) {
                    InkEmptyState(
                        title = "Sin resultados",
                        subtitle = emptySubtitle,
                        icon = Icons.Rounded.Radio,
                        actionLabel = "Añadir URL manual",
                        onActionClick = onAddCustom
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(contentType = "section_header") { InkSectionHeader(title = sectionTitle) }
                        items(state.data, key = { it.stationUuid }, contentType = { "radio_row" }) { station ->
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
    val colors = InkTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onPlay)
                .padding(
                    start = if (isPlayingHere) 0.dp else spacing.screenHorizontal,
                    end = spacing.screenHorizontal - 8.dp,
                    top = 11.dp,
                    bottom = 11.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isPlayingHere) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(44.dp)
                        .background(colors.ink)
                )
                Spacer(modifier = Modifier.width(spacing.screenHorizontal - 4.dp))
            }
            InkMediaArtwork(
                url = artworkUrl,
                fallbackIcon = Icons.Rounded.Radio,
                size = 46.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = InkTheme.typography.body.copy(
                        fontWeight = if (isPlayingHere) FontWeight.ExtraBold else FontWeight.SemiBold
                    ),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isPlayingHere) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Reproduciendo ahora",
                            tint = colors.ink,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "SONANDO ·",
                            style = InkTheme.typography.badge.copy(fontWeight = FontWeight.Bold),
                            color = colors.ink,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = subtitle,
                        style = InkTheme.typography.caption,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            InkIconButton(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "Quitar de favoritos" else "Guardar en favoritos",
                bordered = false,
                onClick = onToggleFavorite
            )
            InkIconButton(
                icon = if (isPlayingHere) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                contentDescription = "Sintonizar emisora",
                bordered = false,
                onClick = onPlay
            )
        }
        InkHairlineDivider(
            modifier = Modifier.padding(horizontal = spacing.screenHorizontal)
        )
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
