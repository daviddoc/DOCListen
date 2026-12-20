package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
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

private val MonochromeColorFilter: ColorFilter =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * Editorial E-Ink framed artwork container: monochrome-compatible crisp border + fallback emblem.
 * Decodes remote images directly at target pixel size to avoid 3000x3000 RSS artwork RAM spikes.
 */
@Composable
fun InkMediaArtwork(
    url: String?,
    fallbackIcon: ImageVector,
    size: Dp = 54.dp,
    monochromeFilter: Boolean = false,
    inverted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control(roundedRadius = 8.dp, pillRadius = 16.dp)
    val bg = if (inverted) colors.ink else colors.paper
    val border = if (inverted) colors.paper.copy(alpha = 0.65f) else colors.borderStrong
    val tint = if (inverted) colors.paper else colors.inkMuted
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(48) }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg, shape)
            .border(InkTheme.spacing.strokeDefault, border, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.48f)
        )
        if (!url.isNullOrBlank()) {
            val request = remember(url, sizePx, context) {
                ImageRequest.Builder(context)
                    .data(url)
                    .size(sizePx, sizePx)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (monochromeFilter) MonochromeColorFilter else null,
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
    height: Dp = 4.dp,
    inverted: Boolean = false
) {
    val clamped = progress.coerceIn(0f, 1f)
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.badge(roundedRadius = 2.dp)
    val trackColor = if (inverted) colors.paper.copy(alpha = 0.25f) else colors.hairline
    val fillColor = if (inverted) colors.paper else colors.ink
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor, shape)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .background(fillColor, shape)
            )
        }
    }
}

/**
 * High-contrast INVERTED Ink Mini-Player Dock anchored cleanly above the bottom navigation bar.
 * Visually unmistakable from the flat hairline-divided lists behind it.
 */
@Composable
fun InkMiniPlayer(
    state: PlaybackUiState,
    horizontalSwipeEnabled: Boolean = true,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onFastForward: () -> Unit,
    onSwipePause: () -> Unit = onTogglePlayPause,
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val item = state.currentItem ?: return
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val shape = InkTheme.shapes.container(roundedRadius = 14.dp, pillRadius = 22.dp)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val swipeHorizontalPx = with(density) { 68.dp.toPx() }
    val swipeUpPx = with(density) { 34.dp.toPx() }
    val swipeDownPx = with(density) { 44.dp.toPx() }

    var rawDragX by remember(item.mediaId) { mutableFloatStateOf(0f) }
    var rawDragY by remember(item.mediaId) { mutableFloatStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mini_player_drag_x"
    )
    val animatedOffsetY by animateFloatAsState(
        targetValue = rawDragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mini_player_drag_y"
    )
    val dismissAlpha = (1f - (animatedOffsetY / (swipeDownPx * 2.2f)).coerceIn(0f, 0.45f))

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

    val swipeMod = Modifier.pointerInput(item.mediaId, item.format, horizontalSwipeEnabled) {
        var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
        detectDragGestures(
            onDragStart = {
                lockedAxis = 0
                rawDragX = 0f
                rawDragY = 0f
            },
            onDragEnd = {
                when (lockedAxis) {
                    2 -> {
                        when {
                            rawDragY < -swipeUpPx -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onExpand()
                            }
                            rawDragY > swipeDownPx -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDismiss()
                            }
                        }
                    }
                    1 -> if (horizontalSwipeEnabled) {
                        when {
                            rawDragX < -swipeHorizontalPx -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onFastForward()
                            }
                            rawDragX > swipeHorizontalPx -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwipePause()
                            }
                        }
                    }
                }
                lockedAxis = 0
                rawDragX = 0f
                rawDragY = 0f
            },
            onDragCancel = {
                lockedAxis = 0
                rawDragX = 0f
                rawDragY = 0f
            },
            onDrag = { change, dragAmount ->
                if (lockedAxis == 0) {
                    if (kotlin.math.abs(dragAmount.y) >= kotlin.math.abs(dragAmount.x) * 0.9f) {
                        lockedAxis = 2
                    } else if (horizontalSwipeEnabled) {
                        lockedAxis = 1
                    } else {
                        lockedAxis = 2
                    }
                }
                change.consume()
                if (lockedAxis == 2) {
                    rawDragY = (rawDragY + dragAmount.y).coerceIn(-swipeUpPx * 1.4f, swipeDownPx * 1.7f)
                } else if (lockedAxis == 1 && horizontalSwipeEnabled) {
                    rawDragX = (rawDragX + dragAmount.x).coerceIn(-swipeHorizontalPx * 1.4f, swipeHorizontalPx * 1.4f)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.md, vertical = 6.dp)
            .graphicsLayer {
                translationX = animatedOffsetX
                translationY = animatedOffsetY
                alpha = dismissAlpha
            }
            .clip(shape)
            .background(colors.ink, shape)
            .then(swipeMod)
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar")
    ) {
        // Subtle drag affordance pill (swipe up to expand, swipe down to close)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(2.5.dp)
                    .background(colors.paper.copy(alpha = 0.35f), CircleShape)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 5.dp,
                    bottom = if (item.format != MediaFormat.RADIO) 6.dp else 9.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkMediaArtwork(
                url = item.artworkUrl,
                fallbackIcon = icon,
                size = 44.dp,
                inverted = true
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tagShape = InkTheme.shapes.badge(roundedRadius = 4.dp)
                    Box(
                        modifier = Modifier
                            .background(colors.paper, tagShape)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (item.format == MediaFormat.RADIO) "EN VIVO" else item.format.label,
                            style = InkTheme.typography.badge,
                            color = colors.ink,
                            maxLines = 1
                        )
                    }
                    if (state.speed != 1.0f && item.format != MediaFormat.RADIO) {
                        Text(
                            text = String.format(Locale.US, "%.2fx", state.speed).replace(".00", ""),
                            style = InkTheme.typography.badge,
                            color = colors.paper.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.title,
                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                    color = colors.paper,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.liveIcyTitle ?: item.subtitle,
                    style = InkTheme.typography.caption,
                    color = colors.paper.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            if (state.isBuffering) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = colors.paper,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("mini_player_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.paper, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                            tint = colors.ink,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            if (item.format != MediaFormat.RADIO) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onFastForward)
                        .testTag("mini_player_forward"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward30,
                        contentDescription = "Avanzar",
                        tint = colors.paper,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
        if (item.format != MediaFormat.RADIO) {
            InkProgressBar(
                progress = progress,
                height = 3.dp,
                inverted = true,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 7.dp)
            )
        }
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

/**
 * Monochrome editorial loading skeleton with gentle ink pulse, replacing bare spinners.
 */
@Composable
fun InkListSkeleton(
    count: Int = 6,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val shape = InkTheme.shapes.control(roundedRadius = 8.dp, pillRadius = 14.dp)
    val barShape = InkTheme.shapes.badge(roundedRadius = 4.dp)
    val transition = rememberInfiniteTransition(label = "ink_skeleton_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.19f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ink_skeleton_alpha"
    )
    val fill = colors.ink.copy(alpha = pulseAlpha)
    val secondaryFill = colors.ink.copy(alpha = pulseAlpha * 0.72f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("ink_list_skeleton")
    ) {
        repeat(count) { idx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(shape)
                        .background(fill, shape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (idx % 2 == 0) 0.78f else 0.64f)
                            .height(14.dp)
                            .clip(barShape)
                            .background(fill, barShape)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (idx % 2 == 0) 0.48f else 0.56f)
                            .height(10.dp)
                            .clip(barShape)
                            .background(secondaryFill, barShape)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(secondaryFill, CircleShape)
                )
            }
            InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
        }
    }
}

