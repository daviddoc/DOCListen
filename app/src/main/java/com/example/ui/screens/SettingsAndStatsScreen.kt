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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BookmarkEntity
import com.example.data.model.InkFontChoice
import com.example.data.model.ListeningSummary
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkDashedDivider
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkListRow
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkScreenScaffold
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkShapeStyle
import com.example.designsystem.InkSwitchRow
import com.example.designsystem.InkTheme
import com.example.ui.components.InkProgressBar
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatSecondsHuman

@Composable
fun SettingsAndStatsScreen(
    prefs: UserPreferences,
    summary: ListeningSummary,
    bookmarks: List<BookmarkEntity>,
    onBack: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetShapeStyle: (InkShapeStyle) -> Unit,
    onSetFontChoice: (InkFontChoice) -> Unit,
    onSetRewindSeconds: (Int) -> Unit,
    onSetForwardSeconds: (Int) -> Unit,
    onSetSmartRewind: (Boolean) -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onSetAutoDelete: (Boolean) -> Unit,
    onSetShakeSleep: (Boolean) -> Unit,
    onImportOpml: () -> Unit,
    onExportOpml: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onDeleteBookmark: (Long) -> Unit
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors
    val totalSafe = summary.totalSeconds.coerceAtLeast(1L).toFloat()

    InkScreenScaffold(
        topBar = {
            InkPageHeader(
                title = "Ajustes y estadísticas",
                onBackClick = onBack
            )
        }
    ) { contentModifier ->
        LazyColumn(
            modifier = contentModifier.fillMaxSize().testTag("settings_stats_screen"),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Listening Statistics Section
            item { InkSectionHeader(title = "Estadísticas de escucha") }
            item {
                Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp)) {
                    InkCard(emphasized = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatBox("TOTAL", formatSecondsHuman(summary.totalSeconds), Modifier.weight(1f))
                            StatBox("AHORRADO", formatSecondsHuman(summary.savedSeconds), Modifier.weight(1f))
                            StatBox("DÍAS ACTIVOS", "${summary.activeDays}", Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        InkDashedDivider()
                        Spacer(modifier = Modifier.height(10.dp))

                        FormatStatBar("RADIO EN VIVO", summary.radioSeconds, summary.radioSeconds / totalSafe)
                        Spacer(modifier = Modifier.height(8.dp))
                        FormatStatBar("PODCASTS RSS", summary.podcastSeconds, summary.podcastSeconds / totalSafe)
                        Spacer(modifier = Modifier.height(8.dp))
                        FormatStatBar("AUDIOLIBROS", summary.audiobookSeconds, summary.audiobookSeconds / totalSafe)
                    }
                }
            }

            // Ink Design System Live Customizer
            item { InkSectionHeader(title = "Ink Design System") }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Contraste (Tinta / Papel)", style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            InkFilterChip(
                                label = mode.label,
                                selected = prefs.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Geometría de componentes", style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            InkShapeStyle.ROUNDED to "Redondeado",
                            InkShapeStyle.PILL to "Cápsula",
                            InkShapeStyle.SQUARE to "Editorial 0dp"
                        ).forEach { (style, label) ->
                            InkFilterChip(
                                label = label,
                                selected = prefs.shapeStyle == style,
                                onClick = { onSetShapeStyle(style) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Tipografía InkOS", style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(InkFontChoice.PUBLIC_SANS, InkFontChoice.SPACE_GROTESK).forEach { font ->
                                InkFilterChip(
                                    label = font.label,
                                    selected = prefs.fontChoice == font,
                                    onClick = { onSetFontChoice(font) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(InkFontChoice.MERRIWEATHER, InkFontChoice.IOSEVKA).forEach { font ->
                                InkFilterChip(
                                    label = font.label,
                                    selected = prefs.fontChoice == font,
                                    onClick = { onSetFontChoice(font) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Playback & Downloads Preferences
            item { InkSectionHeader(title = "Reproducción y descargas") }
            item {
                Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 4.dp)) {
                    Text("Salto atrás: -${prefs.rewindSeconds}s", style = InkTheme.typography.body)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 15, 30).forEach { s ->
                            InkFilterChip(
                                label = "-${s}s",
                                selected = prefs.rewindSeconds == s,
                                onClick = { onSetRewindSeconds(s) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Salto adelante: +${prefs.forwardSeconds}s", style = InkTheme.typography.body)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45, 60).forEach { s ->
                            InkFilterChip(
                                label = "+${s}s",
                                selected = prefs.forwardSeconds == s,
                                onClick = { onSetForwardSeconds(s) }
                            )
                        }
                    }
                }
            }
            item {
                InkSwitchRow(
                    title = "Retroceso inteligente (Smart Rewind)",
                    subtitle = "Retrocede 4s al reanudar tras una pausa larga",
                    checked = prefs.smartRewind,
                    onCheckedChange = onSetSmartRewind
                )
                InkSwitchRow(
                    title = "Agitar para reiniciar temporizador",
                    subtitle = "Usa el acelerómetro solo mientras el temporizador está activo",
                    checked = prefs.shakeToResetSleepTimer,
                    onCheckedChange = onSetShakeSleep
                )
                InkSwitchRow(
                    title = "Descargar solo con Wi-Fi",
                    subtitle = "Ahorra datos móviles en episodios y capítulos de LibriVox",
                    checked = prefs.wifiOnlyDownloads,
                    onCheckedChange = onSetWifiOnly
                )
                InkSwitchRow(
                    title = "Autolimpieza tras escuchar",
                    subtitle = "Elimina el archivo offline cuando terminas un episodio",
                    checked = prefs.autoDeletePlayed,
                    onCheckedChange = onSetAutoDelete
                )
            }

            // OPML & Manual Local JSON Backup
            item { InkSectionHeader(title = "Portabilidad FOSS y respaldo local") }
            item {
                InkListRow(
                    title = "Importar suscripciones OPML",
                    subtitle = "Compatible con AntennaPod, Pocket Casts y cualquier lector RSS",
                    leadingIcon = Icons.Rounded.UploadFile,
                    onClick = onImportOpml,
                    modifier = Modifier.testTag("settings_import_opml")
                )
                InkListRow(
                    title = "Exportar suscripciones OPML",
                    subtitle = "Guarda un archivo .opml estándar en tu dispositivo",
                    leadingIcon = Icons.Rounded.Download,
                    onClick = onExportOpml,
                    modifier = Modifier.testTag("settings_export_opml")
                )
                InkListRow(
                    title = "Exportar copia local (JSON)",
                    subtitle = "Respalda radios favoritas, podcasts y marcadores sin nube",
                    leadingIcon = Icons.Rounded.Backup,
                    onClick = onExportJsonBackup,
                    modifier = Modifier.testTag("settings_export_json")
                )
                InkListRow(
                    title = "Restaurar copia local (JSON)",
                    subtitle = "Recupera tu biblioteca desde un archivo .json previo",
                    leadingIcon = Icons.Rounded.Restore,
                    onClick = onImportJsonBackup,
                    modifier = Modifier.testTag("settings_import_json")
                )
            }

            // Recent Bookmarks Vault
            if (bookmarks.isNotEmpty()) {
                item { InkSectionHeader(title = "Todos tus marcadores (${bookmarks.size})") }
                items(bookmarks.take(15), key = { "all_bm_${it.id}" }) { bm ->
                    InkListRow(
                        title = "${bm.label} (${formatDurationMs(bm.positionMs)})",
                        subtitle = "${bm.itemTitle}${if (bm.note.isNotBlank()) " — ${bm.note}" else ""}",
                        leadingIcon = Icons.Rounded.BookmarkBorder,
                        trailing = {
                            InkIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Borrar marcador",
                                bordered = false,
                                onClick = { onDeleteBookmark(bm.id) }
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(text = label, style = InkTheme.typography.badge, color = InkTheme.colors.inkMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
            color = InkTheme.colors.ink
        )
    }
}

@Composable
private fun FormatStatBar(label: String, seconds: Long, ratio: Float) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkBadge(text = label, inverted = false)
            Text(
                text = formatSecondsHuman(seconds),
                style = InkTheme.typography.caption,
                color = InkTheme.colors.inkSecondary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        InkProgressBar(progress = ratio, height = 5.dp)
    }
}
