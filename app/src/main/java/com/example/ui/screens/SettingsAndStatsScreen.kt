package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.BookmarkEntity
import com.example.data.model.AppUpdateCheckState
import com.example.data.model.BackgroundSyncInterval
import com.example.data.model.DoctextCatalog
import com.example.data.model.InboxSwipeAction
import com.example.data.model.InkFontChoice
import com.example.data.model.ListeningSummary
import com.example.data.model.MediaFormat
import com.example.data.model.PodcastDefaultSection
import com.example.data.model.RadioDefaultSection
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkDashedDivider
import com.example.designsystem.InkDialog
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkListRow
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkPrimaryButton
import com.example.designsystem.InkScreenScaffold
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkShapeStyle
import com.example.designsystem.InkSwitchRow
import com.example.designsystem.InkTheme
import com.example.ui.components.DoctextNoteEditor
import com.example.ui.components.InkProgressBar
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatSecondsHuman

@Composable
fun SettingsAndStatsScreen(
    prefs: UserPreferences,
    doctextCatalog: DoctextCatalog = DoctextCatalog(),
    summary: ListeningSummary,
    bookmarks: List<BookmarkEntity>,
    onBack: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetShapeStyle: (InkShapeStyle) -> Unit,
    onSetFontChoice: (InkFontChoice) -> Unit,
    onSetDefaultRadioSection: (RadioDefaultSection) -> Unit,
    onSetDefaultPodcastSection: (PodcastDefaultSection) -> Unit,
    onSetRewindSeconds: (Int) -> Unit,
    onSetForwardSeconds: (Int) -> Unit,
    onSetSmartRewind: (Boolean) -> Unit,
    onSetAutoNextAudiobook: (Boolean) -> Unit,
    onSetAutoNextPodcast: (Boolean) -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onSetAutoDelete: (Boolean) -> Unit,
    onSetShakeSleep: (Boolean) -> Unit,
    onSetSleepTactileWarning: (Boolean) -> Unit,
    onSetBackgroundSyncInterval: (BackgroundSyncInterval) -> Unit,
    onSetAutoDownloadNextChapter: (Boolean) -> Unit,
    onSetSwipeDownPlayer: (Boolean) -> Unit,
    onSetMiniPlayerSwipe: (Boolean) -> Unit,
    onSetInboxSwipeRight: (InboxSwipeAction) -> Unit,
    onSetInboxSwipeLeft: (InboxSwipeAction) -> Unit,
    onSetFormatSpeed: (MediaFormat, Float) -> Unit,
    onSetFormatSkipSilence: (MediaFormat, Boolean) -> Unit,
    onSetFormatVoiceBoost: (MediaFormat, Boolean) -> Unit,
    onSetFullEpisodeTitles: (Boolean) -> Unit,
    onPickDoctextFolder: () -> Unit = {},
    onReloadDoctextFolder: () -> Unit = {},
    onClearDoctextFolder: () -> Unit = {},
    onPickExportFolder: () -> Unit,
    onResetExportFolder: () -> Unit,
    onImportOpml: () -> Unit,
    onExportOpml: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onOpenBookmark: (BookmarkEntity) -> Unit = {},
    onUpdateBookmark: (BookmarkEntity) -> Unit = {},
    onDeleteBookmark: (Long) -> Unit,
    appUpdateState: AppUpdateCheckState = AppUpdateCheckState.Idle,
    onCheckAppUpdate: () -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {}
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors
    val totalSafe = summary.totalSeconds.coerceAtLeast(1L).toFloat()
    var notesQuery by remember { mutableStateOf("") }
    var editingNotebookBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    val filteredBookmarks = remember(bookmarks, notesQuery) {
        val q = notesQuery.trim()
        if (q.isBlank()) bookmarks
        else bookmarks.filter {
            it.label.contains(q, ignoreCase = true) ||
                it.note.contains(q, ignoreCase = true) ||
                it.itemTitle.contains(q, ignoreCase = true)
        }
    }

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
                InkSwitchRow(
                    title = "Mostrar títulos de episodios completos",
                    subtitle = "Muestra el título entero en varias líneas sin recortarlo",
                    checked = prefs.fullEpisodeTitles,
                    onCheckedChange = onSetFullEpisodeTitles,
                    modifier = Modifier.testTag("settings_full_episode_titles")
                )
            }

            // Default Sections on Startup
            item { InkSectionHeader(title = "Sección inicial por defecto") }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Al abrir Radio",
                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            listOf(RadioDefaultSection.SPAIN, RadioDefaultSection.EXPLORE),
                            listOf(RadioDefaultSection.FAVORITES, RadioDefaultSection.RECENT)
                        ).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { sec ->
                                    InkFilterChip(
                                        label = sec.label,
                                        selected = prefs.defaultRadioSection == sec,
                                        onClick = { onSetDefaultRadioSection(sec) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("default_radio_${sec.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Al abrir Podcasts",
                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            listOf(PodcastDefaultSection.INBOX, PodcastDefaultSection.SUBS),
                            listOf(PodcastDefaultSection.DOWNLOADS, PodcastDefaultSection.DISCOVER)
                        ).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { sec ->
                                    InkFilterChip(
                                        label = sec.label,
                                        selected = prefs.defaultPodcastSection == sec,
                                        onClick = { onSetDefaultPodcastSection(sec) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("default_podcast_${sec.name.lowercase()}")
                                    )
                                }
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
                    title = "Siguiente capítulo automático (3s)",
                    subtitle = "En audiolibros, espera 3 segundos de silencio y pasa al siguiente capítulo",
                    checked = prefs.autoPlayNextAudiobookChapter,
                    onCheckedChange = onSetAutoNextAudiobook,
                    modifier = Modifier.testTag("settings_auto_next_audiobook")
                )
                InkSwitchRow(
                    title = "Siguiente episodio automático (3s)",
                    subtitle = "En podcasts, espera 3 segundos de silencio y reproduce el siguiente episodio",
                    checked = prefs.autoPlayNextPodcastEpisode,
                    onCheckedChange = onSetAutoNextPodcast,
                    modifier = Modifier.testTag("settings_auto_next_podcast")
                )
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
                    title = "Aviso táctil al final del temporizador",
                    subtitle = "Vibración sutil 10s antes de pausar por si quieres agitar y extender",
                    checked = prefs.sleepTimerTactileWarning,
                    onCheckedChange = onSetSleepTactileWarning,
                    modifier = Modifier.testTag("settings_sleep_tactile")
                )
                InkSwitchRow(
                    title = "Descargar solo con Wi-Fi",
                    subtitle = "Ahorra datos móviles en episodios y audiolibros públicos",
                    checked = prefs.wifiOnlyDownloads,
                    onCheckedChange = onSetWifiOnly
                )
                InkSwitchRow(
                    title = "Autodescargar siguiente capítulo",
                    subtitle = "En audiolibros online, precarga el siguiente capítulo en segundo plano",
                    checked = prefs.autoDownloadNextAudiobookChapter,
                    onCheckedChange = onSetAutoDownloadNextChapter,
                    modifier = Modifier.testTag("settings_prefetch_chapter")
                )
                InkSwitchRow(
                    title = "Autolimpieza tras escuchar",
                    subtitle = "Elimina el archivo offline cuando terminas un episodio",
                    checked = prefs.autoDeletePlayed,
                    onCheckedChange = onSetAutoDelete
                )
            }

            // Background Sync Schedule
            item { InkSectionHeader(title = "Sincronización periódica (WorkManager)") }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Actualizar feeds de podcasts automáticamente en segundo plano:",
                        style = InkTheme.typography.subtitle,
                        color = colors.inkSecondary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            listOf(BackgroundSyncInterval.OFF, BackgroundSyncInterval.H6),
                            listOf(BackgroundSyncInterval.H12, BackgroundSyncInterval.H24)
                        ).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { interval ->
                                    InkFilterChip(
                                        label = interval.label,
                                        selected = prefs.backgroundSyncInterval == interval,
                                        onClick = { onSetBackgroundSyncInterval(interval) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("sync_interval_${interval.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Independent Per-Format Audio Profiles
            item { InkSectionHeader(title = "Perfiles de audio independientes") }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InkCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PODCASTS",
                                style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold)
                            )
                            InkBadge(text = formatSpeedLabel(prefs.podcastSpeed), inverted = true)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(1.0f, 1.25f, 1.5f, 1.75f).forEach { sp ->
                                InkFilterChip(
                                    label = formatSpeedLabel(sp),
                                    selected = kotlin.math.abs(prefs.podcastSpeed - sp) < 0.03f,
                                    onClick = { onSetFormatSpeed(MediaFormat.PODCAST, sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InkFilterChip(
                                label = "Recortar silencios",
                                selected = prefs.podcastSkipSilence,
                                onClick = { onSetFormatSkipSilence(MediaFormat.PODCAST, !prefs.podcastSkipSilence) },
                                modifier = Modifier.weight(1f)
                            )
                            InkFilterChip(
                                label = "Refuerzo voz",
                                selected = prefs.podcastVoiceBoost,
                                onClick = { onSetFormatVoiceBoost(MediaFormat.PODCAST, !prefs.podcastVoiceBoost) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    InkCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AUDIOLIBROS",
                                style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold)
                            )
                            InkBadge(text = formatSpeedLabel(prefs.audiobookSpeed), inverted = true)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0.9f, 1.0f, 1.15f, 1.3f).forEach { sp ->
                                InkFilterChip(
                                    label = formatSpeedLabel(sp),
                                    selected = kotlin.math.abs(prefs.audiobookSpeed - sp) < 0.03f,
                                    onClick = { onSetFormatSpeed(MediaFormat.AUDIOBOOK, sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InkFilterChip(
                                label = "Recortar silencios",
                                selected = prefs.audiobookSkipSilence,
                                onClick = { onSetFormatSkipSilence(MediaFormat.AUDIOBOOK, !prefs.audiobookSkipSilence) },
                                modifier = Modifier.weight(1f)
                            )
                            InkFilterChip(
                                label = "Refuerzo voz",
                                selected = prefs.audiobookVoiceBoost,
                                onClick = { onSetFormatVoiceBoost(MediaFormat.AUDIOBOOK, !prefs.audiobookVoiceBoost) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Configurable Quick Gestures
            item { InkSectionHeader(title = "Gestos configurables") }
            item {
                InkSwitchRow(
                    title = "Deslizar abajo en reproductor",
                    subtitle = "Arrastra hacia abajo en la portada o cabecera para minimizar",
                    checked = prefs.swipeDownToMinimizePlayer,
                    onCheckedChange = onSetSwipeDownPlayer,
                    modifier = Modifier.testTag("settings_swipe_down_player")
                )
                InkSwitchRow(
                    title = "Gestos en mini-reproductor",
                    subtitle = "Deslizar izquierda: avanzar • Deslizar derecha: pausar",
                    checked = prefs.miniPlayerHorizontalSwipe,
                    onCheckedChange = onSetMiniPlayerSwipe,
                    modifier = Modifier.testTag("settings_mini_player_swipe")
                )
                Column(
                    modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Bandeja de podcasts: deslizar a la derecha",
                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            listOf(InboxSwipeAction.QUEUE, InboxSwipeAction.MARK_PLAYED, InboxSwipeAction.DOWNLOAD),
                            listOf(InboxSwipeAction.ARCHIVE, InboxSwipeAction.NONE)
                        ).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { action ->
                                    InkFilterChip(
                                        label = action.label,
                                        selected = prefs.inboxSwipeRightAction == action,
                                        onClick = { onSetInboxSwipeRight(action) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("swipe_right_${action.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Bandeja de podcasts: deslizar a la izquierda",
                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            listOf(InboxSwipeAction.ARCHIVE, InboxSwipeAction.MARK_PLAYED, InboxSwipeAction.QUEUE),
                            listOf(InboxSwipeAction.DOWNLOAD, InboxSwipeAction.NONE)
                        ).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { action ->
                                    InkFilterChip(
                                        label = action.label,
                                        selected = prefs.inboxSwipeLeftAction == action,
                                        onClick = { onSetInboxSwipeLeft(action) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("swipe_left_${action.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // .doctext Quick-Insert Catalog Directory (# etiquetas, @ personas, / snippets)
            item { InkSectionHeader(title = "Notas rápidas (.doctext)") }
            item {
                val hasDoctextFolder = prefs.doctextFolderUri.isNotBlank()
                val doctextFolderLabel = prefs.doctextFolderName.ifBlank { ".doctext" }
                val doctextSubtitle = when {
                    !hasDoctextFolder ->
                        "Sin configurar — elige tu carpeta .doctext para insertar # etiquetas, @ personas y / snippets"
                    doctextCatalog.hasAnyItems ->
                        "$doctextFolderLabel · ${doctextCatalog.tags.size} #etiquetas · ${doctextCatalog.people.size} @personas · ${doctextCatalog.snippets.size} /snippets"
                    else ->
                        "$doctextFolderLabel · No se detectaron etiquetas.md, personas.md o snippets.md"
                }
                InkListRow(
                    title = "Directorio .doctext",
                    subtitle = doctextSubtitle,
                    leadingIcon = Icons.Rounded.FolderOpen,
                    onClick = onPickDoctextFolder,
                    modifier = Modifier.testTag("settings_doctext_folder"),
                    trailing = if (hasDoctextFolder) {
                        {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InkIconButton(
                                    icon = Icons.Rounded.Refresh,
                                    contentDescription = "Recargar archivos .doctext",
                                    bordered = false,
                                    onClick = onReloadDoctextFolder,
                                    modifier = Modifier.testTag("settings_doctext_reload")
                                )
                                InkIconButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Desvincular carpeta .doctext",
                                    bordered = false,
                                    onClick = onClearDoctextFolder,
                                    modifier = Modifier.testTag("settings_doctext_clear")
                                )
                            }
                        }
                    } else null
                )
            }

            // OPML, Audio Export Folder & Manual Local JSON Backup
            item { InkSectionHeader(title = "Exportación de audio y respaldo local") }
            item {
                val hasCustomFolder = prefs.podcastExportFolderUri.isNotBlank()
                val folderLabel = if (hasCustomFolder) {
                    prefs.podcastExportFolderName.ifBlank { "Carpeta personalizada" }
                } else {
                    "Automática (Música/DOCListen)"
                }
                InkListRow(
                    title = "Carpeta al exportar podcasts",
                    subtitle = folderLabel,
                    leadingIcon = Icons.Rounded.FolderOpen,
                    onClick = onPickExportFolder,
                    modifier = Modifier.testTag("settings_export_folder"),
                    trailing = if (hasCustomFolder) {
                        {
                            InkIconButton(
                                icon = Icons.Rounded.Restore,
                                contentDescription = "Volver a carpeta automática",
                                bordered = false,
                                onClick = onResetExportFolder
                            )
                        }
                    } else null
                )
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

            // Searchable Study Notebook Vault (Tap any note to jump straight to that audio & MM:SS)
            if (bookmarks.isNotEmpty()) {
                item { InkSectionHeader(title = "Cuaderno de estudio (${bookmarks.size})") }
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Toca cualquier nota para abrir el audio directamente en su minuto y segundo exacto.",
                            style = InkTheme.typography.caption,
                            color = colors.inkMuted
                        )
                        InkSearchBar(
                            query = notesQuery,
                            onQueryChange = { notesQuery = it },
                            placeholder = "Buscar en tus notas de estudio...",
                            modifier = Modifier.testTag("settings_notes_search_bar")
                        )
                    }
                }
                if (filteredBookmarks.isEmpty()) {
                    item {
                        Text(
                            text = "Ninguna nota coincide con \"$notesQuery\".",
                            style = InkTheme.typography.subtitle,
                            color = colors.inkMuted,
                            modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
                        )
                    }
                } else {
                    items(filteredBookmarks, key = { "all_bm_${it.id}" }) { bm ->
                        InkListRow(
                            title = "${formatDurationMs(bm.positionMs)} — ${bm.label}",
                            subtitle = "${bm.itemTitle}${if (bm.note.isNotBlank()) "\n${bm.note}" else ""}",
                            leadingIcon = Icons.Rounded.EditNote,
                            onClick = { onOpenBookmark(bm) },
                            modifier = Modifier.testTag("notebook_bm_row_${bm.id}"),
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    InkIconButton(
                                        icon = Icons.Rounded.Edit,
                                        contentDescription = "Editar nota de estudio",
                                        bordered = false,
                                        onClick = { editingNotebookBookmark = bm }
                                    )
                                    InkIconButton(
                                        icon = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Borrar nota de estudio",
                                        bordered = false,
                                        onClick = { onDeleteBookmark(bm.id) }
                                    )
                                }
                            }
                        )
                    }
                }
            }

            // Exact App Version, Build Info & GitHub Rolling Release Updater
            item { InkSectionHeader(title = "Acerca de DOCListen") }
            item {
                InkCard(
                    modifier = Modifier
                        .padding(horizontal = spacing.screenHorizontal)
                        .testTag("settings_build_info_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DOCListen v${BuildConfig.VERSION_NAME}",
                            style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                            color = colors.ink
                        )
                        InkBadge(
                            text = "BUILD #${BuildConfig.VERSION_CODE}",
                            inverted = true
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Compilación: ${BuildConfig.BUILD_TIME} · ${BuildConfig.BUILD_TYPE}",
                        style = InkTheme.typography.caption,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "ID: ${BuildConfig.APPLICATION_ID}",
                        style = InkTheme.typography.caption,
                        color = colors.inkMuted
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    InkDashedDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    when (val upd = appUpdateState) {
                        AppUpdateCheckState.Idle -> {
                            Text(
                                text = "Actualizaciones desde GitHub Releases (daviddoc/DOCListen).",
                                style = InkTheme.typography.caption,
                                color = colors.inkSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            InkOutlinedButton(
                                text = "Comprobar actualización",
                                onClick = onCheckAppUpdate,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_check_update_btn")
                            )
                        }

                        AppUpdateCheckState.Checking -> {
                            Text(
                                text = "Consultando última compilación en GitHub...",
                                style = InkTheme.typography.body,
                                color = colors.inkSecondary
                            )
                        }

                        is AppUpdateCheckState.Result -> {
                            val info = upd.info
                            if (info.isUpdateAvailable) {
                                Text(
                                    text = "Nueva compilación disponible: v${info.latestVersionName} (Build #${info.latestVersionCode})",
                                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                    color = colors.ink
                                )
                                if (info.publishedAt.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Publicada: ${info.publishedAt}",
                                        style = InkTheme.typography.caption,
                                        color = colors.inkMuted
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    InkPrimaryButton(
                                        text = "Descargar APK",
                                        onClick = { onOpenExternalUrl(info.apkDownloadUrl) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_download_apk_btn")
                                    )
                                    InkOutlinedButton(
                                        text = "Ver Release",
                                        onClick = { onOpenExternalUrl(info.releasePageUrl) },
                                        modifier = Modifier.testTag("settings_open_release_btn")
                                    )
                                }
                            } else {
                                Text(
                                    text = if (info.latestVersionCode > 0) {
                                        "Estás al día · Última en GitHub: v${info.latestVersionName} (Build #${info.latestVersionCode})"
                                    } else {
                                        "Release detectada: ${info.releaseTitle}"
                                    },
                                    style = InkTheme.typography.body,
                                    color = colors.ink
                                )
                                if (info.publishedAt.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Publicada: ${info.publishedAt}",
                                        style = InkTheme.typography.caption,
                                        color = colors.inkMuted
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    InkOutlinedButton(
                                        text = "Comprobar",
                                        onClick = onCheckAppUpdate,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_check_update_btn")
                                    )
                                    InkOutlinedButton(
                                        text = "Descargar APK",
                                        onClick = { onOpenExternalUrl(info.apkDownloadUrl) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_download_apk_btn")
                                    )
                                }
                            }
                        }

                        is AppUpdateCheckState.Error -> {
                            Text(
                                text = upd.message,
                                style = InkTheme.typography.caption,
                                color = colors.inkSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InkOutlinedButton(
                                    text = "Reintentar",
                                    onClick = onCheckAppUpdate,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_check_update_btn")
                                )
                                InkOutlinedButton(
                                    text = "Abrir GitHub",
                                    onClick = { onOpenExternalUrl(upd.fallbackUrl) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_open_release_btn")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val editBm = editingNotebookBookmark
    if (editBm != null) {
        var timestampText by remember(editBm.id) { mutableStateOf(formatDurationMs(editBm.positionMs)) }
        var titleText by remember(editBm.id) { mutableStateOf(editBm.label) }
        var noteValue by remember(editBm.id) {
            mutableStateOf(TextFieldValue(text = editBm.note, selection = TextRange(editBm.note.length)))
        }
        InkDialog(
            title = "Editar nota de estudio",
            onDismissRequest = { editingNotebookBookmark = null },
            dismissText = "Cancelar",
            confirmText = "Actualizar",
            onConfirm = {
                val targetMs = parseTimestampToMs(timestampText) ?: editBm.positionMs
                val finalTitle = titleText.trim().ifBlank { "Apunte ${formatDurationMs(targetMs)}" }
                onUpdateBookmark(
                    editBm.copy(
                        positionMs = targetMs,
                        label = finalTitle,
                        note = noteValue.text.trim()
                    )
                )
                editingNotebookBookmark = null
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = editBm.itemTitle,
                    style = InkTheme.typography.caption,
                    color = colors.inkMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                InkSearchBar(
                    query = timestampText,
                    onQueryChange = { timestampText = it },
                    placeholder = "MM:SS o HH:MM:SS"
                )
                Spacer(modifier = Modifier.height(8.dp))
                InkSearchBar(
                    query = titleText,
                    onQueryChange = { titleText = it },
                    placeholder = "Título o concepto clave"
                )
                Spacer(modifier = Modifier.height(8.dp))
                DoctextNoteEditor(
                    value = noteValue,
                    onValueChange = { noteValue = it },
                    catalog = doctextCatalog,
                    placeholder = "Escribe tu nota (# etiqueta, @ persona, / snippet)...",
                    inputTestTag = "settings_edit_note_body_input"
                )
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
