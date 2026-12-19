package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.MediaFormat
import com.example.designsystem.InkBadge
import com.example.designsystem.InkHairlineDivider
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkTheme
import com.example.player.PlaybackUiState
import java.util.Locale

enum class RootTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Inicio", Icons.Rounded.Home),
    RADIO("radio", "Radio", Icons.Rounded.Radio),
    PODCASTS("podcasts", "Podcasts", Icons.Rounded.Podcasts),
    AUDIOBOOKS("audiobooks", "Libros", Icons.AutoMirrored.Rounded.MenuBook)
}

fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun formatSecondsHuman(totalSeconds: Long): String {
    if (totalSeconds < 60) return "${totalSeconds}s"
    val mins = totalSeconds / 60
    val hours = mins / 60
    val remMins = mins % 60
    return if (hours > 0) "${hours}h ${remMins}m" else "${mins}m"
}

/**
 * Editorial E-Ink framed artwork container: monochrome-compatible crisp border + fallback emblem.
 */
@Composable
fun InkMediaArtwork(
    url: String?,
    fallbackIcon: ImageVector,
    size: Dp = 54.dp,
    monochromeFilter: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control(roundedRadius = 8.dp, pillRadius = 16.dp)
    val grayscale = ColorMatrix().apply { setToSaturation(0f) }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colors.paper, shape)
            .border(InkTheme.spacing.strokeDefault, colors.borderStrong, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(size * 0.48f)
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (monochromeFilter) ColorFilter.colorMatrix(grayscale) else null,
                modifier = Modifier
                    .size(size)
                    .clip(shape)
            )
        }
    }
}

/**
 * Crisp linear ink progress bar (pure monochrome, zero elevation).
 */
@Composable
fun InkProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.badge(roundedRadius = 2.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(colors.hairline, shape)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(colors.ink, shape)
            )
        }
    }
}

/**
 * Persistent Ink Mini-Player anchored cleanly above the bottom navigation bar.
 */
@Composable
fun InkMiniPlayer(
    state: PlaybackUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onFastForward: () -> Unit,
    modifier: Modifier = Modifier
) {
    val item = state.currentItem ?: return
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val shape = InkTheme.shapes.container(roundedRadius = 10.dp, pillRadius = 18.dp)
    val progress = if (item.format == MediaFormat.RADIO) {
        1f
    } else if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val icon = when (item.format) {
        MediaFormat.RADIO -> Icons.Rounded.Radio
        MediaFormat.PODCAST -> Icons.Rounded.Podcasts
        MediaFormat.AUDIOBOOK -> Icons.AutoMirrored.Rounded.MenuBook
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = 6.dp)
            .clip(shape)
            .background(colors.paper, shape)
            .border(spacing.strokeStrong, colors.borderStrong, shape)
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkMediaArtwork(
                url = item.artworkUrl,
                fallbackIcon = icon,
                size = 44.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InkBadge(
                        text = if (item.format == MediaFormat.RADIO) "EN VIVO" else item.format.label,
                        inverted = item.format == MediaFormat.RADIO
                    )
                    if (state.speed != 1.0f && item.format != MediaFormat.RADIO) {
                        InkBadge(
                            text = String.format(Locale.US, "%.2fx", state.speed).replace(".00", ""),
                            inverted = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.title,
                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.liveIcyTitle ?: item.subtitle,
                    style = InkTheme.typography.caption,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.isBuffering) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = colors.ink,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                InkIconButton(
                    icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                    inverted = true,
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("mini_player_play_pause")
                )
            }
            if (item.format != MediaFormat.RADIO) {
                InkIconButton(
                    icon = Icons.Rounded.Forward30,
                    contentDescription = "Avanzar",
                    bordered = false,
                    onClick = onFastForward,
                    modifier = Modifier.testTag("mini_player_forward")
                )
            }
        }
        InkProgressBar(
            progress = progress,
            height = 3.dp
        )
    }
}

/**
 * Pure monochrome Ink Bottom Navigation Bar respecting navigation bar insets and 48dp touch targets.
 */
@Composable
fun InkBottomNavigationBar(
    currentTab: RootTab,
    onSelectTab: (RootTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control(roundedRadius = 8.dp, pillRadius = 50.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.paper)
            .navigationBarsPadding()
    ) {
        InkHairlineDivider(emphasized = true)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RootTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(shape)
                        .background(if (selected) colors.ink else colors.paper, shape)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag("nav_tab_${tab.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) colors.paper else colors.ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label.uppercase(Locale.getDefault()),
                        style = InkTheme.typography.badge,
                        color = if (selected) colors.paper else colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Adaptive Ink Navigation Rail for medium/expanded screens (tablets and foldables).
 */
@Composable
fun InkNavigationRail(
    currentTab: RootTab,
    onSelectTab: (RootTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control(roundedRadius = 8.dp, pillRadius = 50.dp)

    Row(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(88.dp)
                .fillMaxHeight()
                .background(colors.paper)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "DOCListen",
                tint = colors.ink,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            RootTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(shape)
                        .background(if (selected) colors.ink else colors.paper, shape)
                        .border(
                            width = if (selected) InkTheme.spacing.strokeStrong else InkTheme.spacing.strokeDefault,
                            color = if (selected) colors.ink else colors.hairline,
                            shape = shape
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("rail_tab_${tab.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) colors.paper else colors.ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label.uppercase(Locale.getDefault()),
                        style = InkTheme.typography.badge,
                        color = if (selected) colors.paper else colors.inkSecondary,
                        maxLines = 1
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(InkTheme.spacing.strokeStrong)
                .fillMaxHeight()
                .background(colors.borderStrong)
        )
    }
}
