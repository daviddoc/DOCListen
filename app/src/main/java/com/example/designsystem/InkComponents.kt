package com.example.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun Modifier.inkPillHighlight(
    isHighlighted: Boolean,
    color: Color = InkTheme.colors.ink,
    inset: Dp = 6.dp,
    outerHorizontal: Dp = 12.dp,
    outerVertical: Dp = 8.dp
): Modifier {
    val density = LocalDensity.current
    val shapes = InkTheme.shapes
    val insetPx = with(density) { inset.toPx() }
    val outerPxH = with(density) { outerHorizontal.toPx() }
    val outerPxV = with(density) { outerVertical.toPx() }

    return this
        .graphicsLayer(clip = false)
        .drawBehind {
            if (isHighlighted) {
                val drawW = (size.width + outerPxH * 2 - insetPx * 2).coerceAtLeast(0f)
                val drawH = (size.height + outerPxV * 2 - insetPx * 2).coerceAtLeast(0f)
                val topLeft = Offset(-outerPxH + insetPx, -outerPxV + insetPx)
                val cornerRadius = shapes.highlightCornerRadius(drawH, density)
                drawRoundRect(
                    color = color,
                    topLeft = topLeft,
                    size = Size(drawW, drawH),
                    cornerRadius = cornerRadius
                )
            }
        }
}

@Composable
fun InkScreenScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    maxContentWidth: Dp = 640.dp,
    content: @Composable (Modifier) -> Unit
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = InkTheme.colors.paper,
        contentColor = InkTheme.colors.ink,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = topBar,
        bottomBar = bottomBar
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            content(
                Modifier
                    .fillMaxSize()
                    .widthIn(max = maxContentWidth)
            )
        }
    }
}

@Composable
fun InkPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
    backContentDescription: String = "Volver",
    applyStatusBarPadding: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val scale = InkTheme.screenScale

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.paper)
            .then(
                if (applyStatusBarPadding) {
                    Modifier.statusBarsPadding().displayCutoutPadding()
                } else {
                    Modifier
                }
            )
            .padding(
                start = if (onBackClick != null) (spacing.screenHorizontal - 12.dp).coerceAtLeast(8.dp) else spacing.screenHorizontal,
                end = spacing.screenHorizontal,
                top = 8.dp.inkScaled(scale),
                bottom = 8.dp.inkScaled(scale)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBackClick != null) {
            InkIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = backContentDescription,
                bordered = false,
                onClick = onBackClick,
                modifier = Modifier.testTag("ink_header_back_button")
            )
            Spacer(modifier = Modifier.width(4.dp.inkScaled(scale)))
        }

        Text(
            text = title.uppercase(Locale.getDefault()),
            style = InkTheme.typography.pageTitle,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp.inkScaled(scale)))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                content = trailing
            )
        }
    }
}

@Composable
fun InkDashedDivider(
    modifier: Modifier = Modifier,
    color: Color = InkTheme.colors.ink,
    alpha: Float = 0.85f,
    thickness: Dp = 1.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .alpha(alpha)
    ) {
        val dashWidth = 4.dp.toPx()
        val gapWidth = 4.dp.toPx()
        var x = 0f
        val y = size.height / 2f
        while (x < size.width) {
            drawLine(
                color = color,
                start = Offset(x, y),
                end = Offset((x + dashWidth).coerceAtMost(size.width), y),
                strokeWidth = size.height
            )
            x += dashWidth + gapWidth
        }
    }
}

@Composable
fun InkHairlineDivider(
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    HorizontalDivider(
        modifier = modifier,
        thickness = if (emphasized) spacing.strokeStrong else spacing.strokeHairline,
        color = if (emphasized) colors.borderStrong else colors.hairline
    )
}

@Composable
fun InkSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = InkTheme.spacing.screenHorizontal
) {
    val scale = InkTheme.screenScale
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 12.dp.inkScaled(scale),
                bottom = 6.dp.inkScaled(scale)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "• ${title.uppercase(Locale.getDefault())}",
            style = InkTheme.typography.sectionHeader,
            color = InkTheme.colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(10.dp.inkScaled(scale)))
        InkDashedDivider(
            modifier = Modifier.weight(1f),
            color = InkTheme.colors.ink
        )
    }
}

@Composable
fun InkCard(
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    emphasized: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val shape = InkTheme.shapes.container()

    val backgroundColor = if (inverted) colors.ink else colors.paper
    val borderColor = when {
        inverted -> colors.ink
        emphasized -> colors.borderStrong
        else -> colors.border
    }
    val borderWidth = if (emphasized) spacing.strokeStrong else spacing.strokeDefault

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor, shape)
            .border(borderWidth, borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun InkToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = InkTheme.colors.ink
) {
    val scale = InkTheme.screenScale
    val circleDiameter = 12.dp.inkScaled(scale)
    val circleBorder = 2.5.dp.inkScaled(scale)
    val lineWidth = 12.dp.inkScaled(scale)
    val lineHeight = 2.5.dp.inkScaled(scale)
    val effectiveTint = if (enabled) tint else tint.copy(alpha = 0.4f)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(InkTheme.shapes.control())
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!checked) {
                Box(
                    modifier = Modifier
                        .size(circleDiameter)
                        .border(circleBorder, effectiveTint, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .width(lineWidth)
                        .height(lineHeight)
                        .background(effectiveTint)
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(lineWidth)
                        .height(lineHeight)
                        .background(effectiveTint)
                )
                Box(
                    modifier = Modifier
                        .size(circleDiameter)
                        .background(effectiveTint, CircleShape)
                )
            }
        }
    }
}

@Composable
fun InkListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    accentBar: Boolean = false,
    titleMaxLines: Int = 2,
    horizontalPadding: Dp = InkTheme.spacing.screenHorizontal,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val colors = InkTheme.colors
    val scale = InkTheme.screenScale

    val titleColor = when {
        !enabled -> colors.inkDisabled
        isFocused -> colors.paper
        else -> colors.ink
    }
    val subtitleColor = when {
        !enabled -> colors.inkDisabled
        isFocused -> colors.paper.copy(alpha = 0.85f)
        else -> colors.inkSecondary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .then(
                if (accentBar) {
                    Modifier.drawBehind {
                        val barW = 2.dp.toPx()
                        drawLine(
                            color = colors.ink,
                            start = Offset(horizontalPadding.toPx() - 8.dp.toPx(), 8.dp.toPx()),
                            end = Offset(horizontalPadding.toPx() - 8.dp.toPx(), size.height - 8.dp.toPx()),
                            strokeWidth = barW
                        )
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = horizontalPadding, vertical = 8.dp.inkScaled(scale))
            .inkPillHighlight(isHighlighted = isFocused, color = colors.ink)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = titleColor,
                modifier = Modifier.size(22.dp.inkScaled(scale))
            )
            Spacer(modifier = Modifier.width(14.dp.inkScaled(scale)))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = InkTheme.typography.title,
                color = titleColor,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = InkTheme.typography.subtitle,
                    color = subtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp.inkScaled(scale)))
            trailing()
        }
    }
}

@Composable
fun InkSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    InkListRow(
        title = title,
        subtitle = subtitle,
        leadingIcon = leadingIcon,
        enabled = enabled,
        onClick = { onCheckedChange(!checked) },
        modifier = modifier,
        trailing = {
            InkToggleSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    )
}

@Composable
fun InkSelectRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true
) {
    InkListRow(
        title = title,
        subtitle = subtitle,
        leadingIcon = leadingIcon,
        enabled = enabled,
        onClick = onClick,
        modifier = modifier,
        trailing = {
            Text(
                text = value,
                style = InkTheme.typography.body,
                color = if (enabled) InkTheme.colors.inkSecondary else InkTheme.colors.inkDisabled,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

@Composable
fun InkPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control()
    val bg = if (enabled) colors.ink else colors.inkDisabled
    val fg = colors.paper

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .background(bg, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = InkTheme.typography.button,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun InkOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control()
    val fg = if (enabled) colors.ink else colors.inkDisabled
    val borderColor = if (enabled) colors.borderStrong else colors.hairline

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .background(colors.paper, shape)
            .border(InkTheme.spacing.strokeStrong, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = if (enabled) InkTheme.typography.button else InkTheme.typography.buttonDisabled,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun InkIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bordered: Boolean = true,
    inverted: Boolean = false,
    enabled: Boolean = true
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.iconFrame()
    val fg = when {
        !enabled -> colors.inkDisabled
        inverted -> colors.paper
        else -> colors.ink
    }
    val bg = if (inverted) colors.ink else colors.paper

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .then(
                    if (bordered || inverted) {
                        Modifier
                            .background(bg, shape)
                            .border(
                                width = InkTheme.spacing.strokeStrong,
                                color = if (enabled) colors.borderStrong else colors.hairline,
                                shape = shape
                            )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun InkBadge(
    text: String,
    modifier: Modifier = Modifier,
    inverted: Boolean = true
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.badge()
    val bg = if (inverted) colors.ink else colors.paper
    val fg = if (inverted) colors.paper else colors.ink

    Box(
        modifier = modifier
            .background(bg, shape)
            .then(
                if (!inverted) Modifier.border(InkTheme.spacing.strokeDefault, colors.borderStrong, shape)
                else Modifier
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(Locale.getDefault()),
            style = InkTheme.typography.badge,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun InkFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control(roundedRadius = 8.dp, pillRadius = 50.dp)
    val bg = if (selected) colors.ink else colors.paper
    val fg = if (selected) colors.paper else colors.ink

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .background(bg, shape)
            .border(
                width = if (selected) InkTheme.spacing.strokeStrong else InkTheme.spacing.strokeDefault,
                color = if (selected) colors.ink else colors.border,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = InkTheme.typography.button,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun InkUnderlineTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val listState = rememberLazyListState()

    LaunchedEffect(selectedIndex) {
        if (selectedIndex in tabs.indices) {
            listState.animateScrollToItem(selectedIndex)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacing.screenHorizontal, end = if (trailing != null) (spacing.screenHorizontal - 8.dp).coerceAtLeast(8.dp) else spacing.screenHorizontal),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                state = listState,
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(tabs) { index, label ->
                    val selected = index == selectedIndex
                    Column(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onSelect(index) }
                            .padding(vertical = 8.dp)
                            .testTag("ink_tab_$index"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = label,
                            style = InkTheme.typography.body.copy(
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            ),
                            color = if (selected) colors.ink else colors.inkMuted,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(if (selected) 26.dp else 0.dp)
                                .height(2.5.dp)
                                .background(if (selected) colors.ink else Color.Transparent)
                        )
                    }
                }
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(6.dp))
                trailing()
            }
        }
        InkHairlineDivider()
    }
}

@Composable
fun InkSourceSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    prefixLabel: String? = null
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!prefixLabel.isNullOrBlank()) {
            item {
                Text(
                    text = prefixLabel.uppercase(Locale.getDefault()),
                    style = InkTheme.typography.badge,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
        itemsIndexed(options) { index, label ->
            val selected = index == selectedIndex
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("ink_source_$index")
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(colors.ink, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                }
                Text(
                    text = label,
                    style = InkTheme.typography.caption.copy(
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                    ),
                    color = if (selected) colors.ink else colors.inkMuted,
                    maxLines = 1
                )
                if (index < options.lastIndex) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "/",
                        style = InkTheme.typography.caption,
                        color = colors.hairline
                    )
                }
            }
        }
    }
}

@Composable
fun InkCompactTag(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.badge(roundedRadius = 6.dp)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = 32.dp)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(colors.ink, shape)
                } else {
                    Modifier.background(colors.ink.copy(alpha = 0.08f), shape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = InkTheme.typography.caption.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) colors.paper else colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun InkSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    clearContentDescription: String = "Limpiar",
    onSearch: (() -> Unit)? = null
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control(roundedRadius = 10.dp, pillRadius = 50.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(colors.ink.copy(alpha = if (isFocused) 0.03f else 0.06f), shape)
            .border(
                width = if (isFocused) InkTheme.spacing.strokeStrong else InkTheme.spacing.strokeDefault,
                color = if (isFocused) colors.borderStrong else colors.hairline,
                shape = shape
            )
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = if (isFocused) colors.ink else colors.inkMuted,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = InkTheme.typography.body,
                    color = colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                interactionSource = interactionSource,
                textStyle = InkTheme.typography.body.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ink_search_input")
            )
        }
        if (query.isNotEmpty()) {
            InkIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = clearContentDescription,
                bordered = false,
                onClick = { onQueryChange("") },
                modifier = Modifier.testTag("ink_search_clear_button")
            )
        }
    }
}

@Composable
fun InkEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val colors = InkTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = InkTheme.spacing.lg, vertical = InkTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        Text(
            text = title,
            style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
            color = colors.ink,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = InkTheme.typography.subtitle,
            color = colors.inkMuted,
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            InkOutlinedButton(
                text = actionLabel,
                onClick = onActionClick
            )
        }
    }
}

@Composable
fun InkBottomActionBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(InkTheme.colors.paper)
            .navigationBarsPadding()
    ) {
        InkHairlineDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = InkTheme.spacing.screenHorizontal, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}
