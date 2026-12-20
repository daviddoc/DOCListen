package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.EpisodeEntity
import com.example.data.model.InkFontChoice
import com.example.data.model.ThemeMode
import com.example.data.repository.StudyExportSelection
import com.example.designsystem.InkBadge
import com.example.designsystem.InkDesignTheme
import com.example.designsystem.InkDialog
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkHairlineDivider
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkPrimaryButton
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkTheme
import com.example.ui.components.InkBottomNavigationBar
import com.example.ui.components.InkMiniPlayer
import com.example.ui.components.InkNavigationRail
import com.example.ui.components.RootTab
import com.example.ui.screens.AudiobookDetailScreen
import com.example.ui.screens.AudiobooksScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PodcastDetailScreen
import com.example.ui.screens.PodcastsScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsAndStatsScreen
import com.example.ui.viewmodel.DOCListenViewModel
import kotlinx.coroutines.delay
import java.net.URLDecoder
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DOCListenApp).container
        setContent {
            val vm: DOCListenViewModel = viewModel(factory = DOCListenViewModel.factory(container))
            DOCListenRoot(vm = vm)
        }
    }
}

private const val ROUTE_PODCAST_DETAIL = "podcast_detail?url={url}"
private const val ROUTE_AUDIOBOOK_DETAIL = "audiobook_detail?id={id}"
private const val ROUTE_QUEUE = "queue"
private const val ROUTE_SEARCH = "search"
private const val ROUTE_SETTINGS = "settings"

@Composable
private fun DOCListenRoot(vm: DOCListenViewModel) {
    val context = LocalContext.current
    val prefs by vm.preferences.collectAsStateWithLifecycle()

    // Request POST_NOTIFICATIONS cleanly on Android 13+ for foreground playback/download notifications
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val darkTheme = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val activity = context as? ComponentActivity
    DisposableEffect(darkTheme) {
        activity?.enableEdgeToEdge(
            statusBarStyle = if (darkTheme) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            },
            navigationBarStyle = if (darkTheme) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
        )
        onDispose {}
    }

    val selectedFont = remember(prefs.fontChoice) {
        when (prefs.fontChoice) {
            InkFontChoice.PUBLIC_SANS -> FontFamily(Font(R.font.publicsans))
            InkFontChoice.SPACE_GROTESK -> FontFamily(Font(R.font.spacegrotesk))
            InkFontChoice.MERRIWEATHER -> FontFamily(Font(R.font.merriweather))
            InkFontChoice.IOSEVKA -> FontFamily(Font(R.font.iosevka))
        }
    }

    InkDesignTheme(
        darkTheme = darkTheme,
        fontFamily = selectedFont,
        shapeStyle = prefs.shapeStyle
    ) {
        DOCListenAppScaffold(vm = vm)
    }
}

@Composable
private fun DOCListenAppScaffold(vm: DOCListenViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: RootTab.HOME.route

    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val hasActivePlayback by vm.hasActivePlayback.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val opmlCandidates by vm.opmlImportCandidates.collectAsStateWithLifecycle()

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showAddPodcastRssDialog by rememberSaveable { mutableStateOf(false) }
    var episodeToExport by remember { mutableStateOf<EpisodeEntity?>(null) }
    var pendingExportAfterFolderPick by remember { mutableStateOf<EpisodeEntity?>(null) }
    var showStudyBundleExportDialog by rememberSaveable { mutableStateOf(false) }
    var pendingStudyBundleFolderPick by remember { mutableStateOf(false) }
    var pendingStudyFolderIsZip by remember { mutableStateOf(false) }
    var pendingStudyExportSelection by remember {
        mutableStateOf(
            StudyExportSelection(
                includeAudio = true,
                includeMarkdown = true,
                includeTranscriptVtt = true
            )
        )
    }

    // Auto-dismiss editorial status banner (longer window when Undo is available)
    LaunchedEffect(statusBanner) {
        val current = statusBanner
        if (current != null) {
            delay(if (current.onUndo != null) 5200L else 3600L)
            vm.clearStatusBanner()
        }
    }

    // SAF Launchers (Zero broad storage permissions)
    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.importLocalAudiobookFolder(uri)
        }
    }

    val singleAudioPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.importSingleLocalAudiobookFile(uri)
        }
    }

    val opmlImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.inspectOpmlFile(uri)
    }

    val opmlExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/x-opml")
    ) { uri ->
        if (uri != null) vm.exportOpml(uri)
    }

    val jsonBackupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportJsonBackup(uri)
    }

    val jsonBackupImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.importJsonBackup(uri)
    }

    val studyMarkdownExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) vm.exportCurrentStudyNotesMarkdown(uri)
    }

    val studyVttExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri ->
        if (uri != null) vm.exportCurrentStudyTranscriptVtt(uri)
    }

    val studyZipExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) vm.exportCurrentStudyZipToUri(uri, pendingStudyExportSelection)
    }

    val exportFolderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val folderName = DocumentFile.fromTreeUri(context, uri)?.name
                ?.takeIf { it.isNotBlank() }
                ?: "Carpeta personalizada"
            vm.setPodcastExportFolder(uri, folderName)
            val queuedEpisode = pendingExportAfterFolderPick
            if (queuedEpisode != null) {
                pendingExportAfterFolderPick = null
                vm.exportEpisodeToCustomFolder(queuedEpisode, uri)
            } else if (pendingStudyBundleFolderPick) {
                pendingStudyBundleFolderPick = false
                if (pendingStudyFolderIsZip) {
                    vm.exportCurrentStudyZipToFolder(uri, pendingStudyExportSelection)
                } else {
                    vm.exportCurrentStudyFilesToFolder(uri, pendingStudyExportSelection)
                }
            }
        } else {
            pendingExportAfterFolderPick = null
            pendingStudyBundleFolderPick = false
        }
    }

    val doctextFolderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val folderName = DocumentFile.fromTreeUri(context, uri)?.name
                ?.takeIf { it.isNotBlank() }
                ?: ".doctext"
            vm.setDoctextFolder(uri, folderName)
        }
    }

    val activeRootTab = RootTab.entries.firstOrNull { it.route == currentRoute }
    val isRootDestination = activeRootTab != null

    val navigateToTab: (RootTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            popUpTo(RootTab.HOME.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openPodcastDetail: (String) -> Unit = { feedUrl ->
        val encoded = URLEncoder.encode(feedUrl, "UTF-8")
        navController.navigate("podcast_detail?url=$encoded")
    }

    val openAudiobookDetail: (String) -> Unit = { bookId ->
        val encoded = URLEncoder.encode(bookId, "UTF-8")
        navController.navigate("audiobook_detail?id=$encoded")
    }

    Box(modifier = Modifier.fillMaxSize().background(InkTheme.colors.paper)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && isRootDestination) {
                    InkNavigationRail(
                        currentTab = activeRootTab ?: RootTab.HOME,
                        onSelectTab = navigateToTab
                    )
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    containerColor = InkTheme.colors.paper,
                    contentColor = InkTheme.colors.ink,
                    contentWindowInsets = WindowInsets.navigationBars,
                    topBar = {
                        if (isRootDestination) {
                            Column {
                                InkPageHeader(
                                    title = when (activeRootTab) {
                                        RootTab.HOME -> "DOCListen"
                                        RootTab.RADIO -> "Radio"
                                        RootTab.PODCASTS -> "Podcasts"
                                        RootTab.AUDIOBOOKS -> "Audiolibros"
                                        null -> "DOCListen"
                                    },
                                    trailing = {
                                        if (activeRootTab == RootTab.PODCASTS) {
                                            InkIconButton(
                                                icon = Icons.Rounded.Add,
                                                contentDescription = "Añadir podcast por URL RSS",
                                                bordered = false,
                                                onClick = { showAddPodcastRssDialog = true },
                                                modifier = Modifier.testTag("top_add_rss_btn")
                                            )
                                        }
                                        InkIconButton(
                                            icon = Icons.Rounded.Search,
                                            contentDescription = "Búsqueda unificada",
                                            bordered = false,
                                            onClick = { navController.navigate(ROUTE_SEARCH) },
                                            modifier = Modifier.testTag("top_search_btn")
                                        )
                                        InkIconButton(
                                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                            contentDescription = "Cola de reproducción",
                                            bordered = false,
                                            onClick = { navController.navigate(ROUTE_QUEUE) },
                                            modifier = Modifier.testTag("top_queue_btn")
                                        )
                                        InkIconButton(
                                            icon = Icons.Rounded.Tune,
                                            contentDescription = "Ajustes y estadísticas",
                                            bordered = false,
                                            onClick = { navController.navigate(ROUTE_SETTINGS) },
                                            modifier = Modifier.testTag("top_settings_btn")
                                        )
                                    }
                                )
                                InkHairlineDivider()
                            }
                        }
                    },
                    bottomBar = {
                        val showBottomNav = isRootDestination && !useRail
                        val showMini = hasActivePlayback
                        if (showBottomNav || showMini) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(InkTheme.colors.paper)
                                    .then(if (!showBottomNav) Modifier.navigationBarsPadding() else Modifier)
                            ) {
                                if (showMini) {
                                    MiniPlayerHost(
                                        vm = vm,
                                        horizontalSwipeEnabled = prefs.miniPlayerHorizontalSwipe,
                                        onExpand = { showNowPlaying = true }
                                    )
                                }
                                if (showBottomNav) {
                                    InkBottomNavigationBar(
                                        currentTab = activeRootTab ?: RootTab.HOME,
                                        onSelectTab = navigateToTab
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = RootTab.HOME.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                        ) {
                            composable(RootTab.HOME.route) {
                                val inProgressEpisodes by vm.inProgressEpisodes.collectAsStateWithLifecycle()
                                val audiobooks by vm.audiobooks.collectAsStateWithLifecycle()
                                val favoriteRadios by vm.favoriteRadios.collectAsStateWithLifecycle()
                                val recentRadios by vm.recentRadios.collectAsStateWithLifecycle()
                                val queueItems by vm.queueItems.collectAsStateWithLifecycle()
                                val inboxEpisodes by vm.inboxEpisodes.collectAsStateWithLifecycle()
                                val summary by vm.listeningSummary.collectAsStateWithLifecycle()
                                HomeScreen(
                                    inProgressEpisodes = inProgressEpisodes,
                                    audiobooks = audiobooks,
                                    favoriteRadios = favoriteRadios,
                                    recentRadios = recentRadios,
                                    queueItems = queueItems,
                                    inboxEpisodes = inboxEpisodes,
                                    summary = summary,
                                    fullEpisodeTitles = prefs.fullEpisodeTitles,
                                    onPlayEpisode = { vm.playEpisode(it) },
                                    onOpenAudiobook = openAudiobookDetail,
                                    onPlayRadio = { vm.playRadioEntity(it) },
                                    onPlayQueueItem = { vm.playQueueItem(it) },
                                    onNavigateTab = navigateToTab,
                                    onOpenQueue = { navController.navigate(ROUTE_QUEUE) },
                                    onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                                    onTriggerOpmlImport = { opmlImportLauncher.launch(arrayOf("*/*")) },
                                    onTriggerLocalFolderImport = { folderPickerLauncher.launch(null) }
                                )
                            }

                            composable(RootTab.RADIO.route) {
                                val spainRadios by vm.spainRadios.collectAsStateWithLifecycle()
                                val radioDiscovery by vm.radioDiscovery.collectAsStateWithLifecycle()
                                val favoriteRadios by vm.favoriteRadios.collectAsStateWithLifecycle()
                                val recentRadios by vm.recentRadios.collectAsStateWithLifecycle()
                                val activeMediaId by vm.activeMediaId.collectAsStateWithLifecycle()
                                RadioScreen(
                                    defaultSection = prefs.defaultRadioSection,
                                    spainState = spainRadios,
                                    discoveryState = radioDiscovery,
                                    favorites = favoriteRadios,
                                    recent = recentRadios,
                                    activeMediaId = activeMediaId,
                                    onEnsureSpainLoaded = { vm.ensureSpainRadiosLoaded() },
                                    onEnsureExploreLoaded = { vm.ensureTopRadiosLoaded() },
                                    onSearchSpain = { q, tag -> vm.loadSpainRadios(q, tag) },
                                    onSearch = { q, tag, cc -> vm.searchRadios(q, tag, cc) },
                                    onLoadTop = { vm.loadTopRadios() },
                                    onPlayPreview = { vm.playRadio(it) },
                                    onPlayEntity = { vm.playRadioEntity(it) },
                                    onToggleFavoritePreview = { vm.toggleRadioFavorite(it) },
                                    onToggleFavoriteEntity = { vm.toggleRadioFavoriteEntity(it) },
                                    onAddCustomRadio = { n, u, t -> vm.addCustomRadio(n, u, t) }
                                )
                            }

                            composable(RootTab.PODCASTS.route) {
                                val selectedPodcastDirectory by vm.selectedPodcastDirectory.collectAsStateWithLifecycle()
                                val subscribedPodcasts by vm.subscribedPodcasts.collectAsStateWithLifecycle()
                                val inboxEpisodes by vm.inboxEpisodes.collectAsStateWithLifecycle()
                                val downloadedEpisodes by vm.downloadedEpisodes.collectAsStateWithLifecycle()
                                val podcastDiscovery by vm.podcastDiscovery.collectAsStateWithLifecycle()
                                val activeMediaId by vm.activeMediaId.collectAsStateWithLifecycle()
                                val noteCountsByMedia by vm.noteCountsByMedia.collectAsStateWithLifecycle()
                                val isBusy by vm.isBusy.collectAsStateWithLifecycle()
                                PodcastsScreen(
                                    defaultSection = prefs.defaultPodcastSection,
                                    selectedDirectory = selectedPodcastDirectory,
                                    inboxSwipeRightAction = prefs.inboxSwipeRightAction,
                                    inboxSwipeLeftAction = prefs.inboxSwipeLeftAction,
                                    fullEpisodeTitles = prefs.fullEpisodeTitles,
                                    subscriptions = subscribedPodcasts,
                                    inboxEpisodes = inboxEpisodes,
                                    downloadedEpisodes = downloadedEpisodes,
                                    discoveryState = podcastDiscovery,
                                    activeMediaId = activeMediaId,
                                    noteCounts = noteCountsByMedia,
                                    isBusy = isBusy,
                                    onEnsureDiscoverLoaded = { vm.ensurePodcastDiscoveryLoaded() },
                                    onSearchPodcasts = { query, dir -> vm.searchPodcasts(query, dir) },
                                    onSubscribeRss = { vm.subscribePodcast(it) },
                                    onRefreshAll = { vm.refreshAllPodcasts() },
                                    onOpenPodcastDetail = openPodcastDetail,
                                    onPlayEpisode = { vm.playEpisode(it) },
                                    onEnqueueEpisode = { ep, next -> vm.enqueueEpisode(ep, next) },
                                    onDownloadEpisode = { vm.downloadEpisode(it) },
                                    onDeleteDownload = { vm.deleteEpisodeDownload(it) },
                                    onExportEpisode = { episodeToExport = it },
                                    onToggleEpisodePlayed = { ep -> vm.markEpisodePlayed(ep.guid, !ep.isPlayed) },
                                    onArchiveInbox = { vm.archiveInboxEpisode(it) },
                                    onMarkInboxPlayed = { vm.markInboxEpisodePlayed(it) },
                                    onBatchMarkPlayed = { guids, played, fromInbox ->
                                        vm.batchMarkEpisodesPlayed(guids, played, fromInbox)
                                    },
                                    onBatchArchive = { vm.batchArchiveInboxEpisodes(it) },
                                    onBatchEnqueue = { vm.batchEnqueueEpisodes(it) },
                                    onBatchDownload = { vm.batchDownloadEpisodes(it) },
                                    onBatchDeleteDownloads = { vm.batchDeleteEpisodeDownloads(it) }
                                )
                            }

                            composable(RootTab.AUDIOBOOKS.route) {
                                val audiobooks by vm.audiobooks.collectAsStateWithLifecycle()
                                val noteCountsByAudiobook by vm.noteCountsByAudiobook.collectAsStateWithLifecycle()
                                val selectedAudiobookCatalog by vm.selectedAudiobookCatalog.collectAsStateWithLifecycle()
                                val libriVoxDiscovery by vm.libriVoxDiscovery.collectAsStateWithLifecycle()
                                AudiobooksScreen(
                                    shelfBooks = audiobooks,
                                    audiobookNoteCounts = noteCountsByAudiobook,
                                    selectedCatalog = selectedAudiobookCatalog,
                                    libriVoxState = libriVoxDiscovery,
                                    onEnsureCatalogLoaded = { vm.ensureAudiobooksCatalogLoaded() },
                                    onOpenBookDetail = openAudiobookDetail,
                                    onPickLocalFolder = { folderPickerLauncher.launch(null) },
                                    onPickLocalFile = { singleAudioPickerLauncher.launch(arrayOf("audio/*")) },
                                    onSearchLibriVox = { query, cat -> vm.loadLibriVoxCatalog(query, cat) },
                                    onImportLibriVoxBook = { preview ->
                                        vm.importLibriVoxBook(preview) { bookId ->
                                            openAudiobookDetail(bookId)
                                        }
                                    }
                                )
                            }

                            composable(
                                route = ROUTE_PODCAST_DETAIL,
                                arguments = listOf(navArgument("url") { type = NavType.StringType; defaultValue = "" })
                            ) { entry ->
                                val raw = entry.arguments?.getString("url").orEmpty()
                                val feedUrl = remember(raw) { URLDecoder.decode(raw, "UTF-8") }
                                val podcast by vm.observePodcast(feedUrl).collectAsStateWithLifecycle(initialValue = null)
                                val episodes by vm.observeEpisodes(feedUrl).collectAsStateWithLifecycle(initialValue = emptyList())
                                val activeMediaId by vm.activeMediaId.collectAsStateWithLifecycle()
                                val noteCountsByMedia by vm.noteCountsByMedia.collectAsStateWithLifecycle()
                                PodcastDetailScreen(
                                    podcast = podcast,
                                    episodes = episodes,
                                    activeMediaId = activeMediaId,
                                    noteCounts = noteCountsByMedia,
                                    fullEpisodeTitles = prefs.fullEpisodeTitles,
                                    onBack = { navController.popBackStack() },
                                    onPlayEpisode = { vm.playEpisode(it) },
                                    onEnqueueEpisode = { ep, next -> vm.enqueueEpisode(ep, next) },
                                    onDownloadEpisode = { vm.downloadEpisode(it) },
                                    onDeleteDownload = { vm.deleteEpisodeDownload(it) },
                                    onExportEpisode = { episodeToExport = it },
                                    onToggleEpisodePlayed = { ep -> vm.markEpisodePlayed(ep.guid, !ep.isPlayed) },
                                    onBatchMarkPlayed = { guids, played ->
                                        vm.batchMarkEpisodesPlayed(guids, played, false)
                                    },
                                    onBatchEnqueue = { vm.batchEnqueueEpisodes(it) },
                                    onBatchDownload = { vm.batchDownloadEpisodes(it) },
                                    onBatchDeleteDownloads = { vm.batchDeleteEpisodeDownloads(it) },
                                    onUpdateSettings = { sp, skip, autoDl, autoQ ->
                                        vm.updatePodcastSettings(feedUrl, sp, skip, autoDl, autoQ)
                                    },
                                    onUnsubscribe = { vm.unsubscribePodcast(feedUrl) }
                                )
                            }

                            composable(
                                route = ROUTE_AUDIOBOOK_DETAIL,
                                arguments = listOf(navArgument("id") { type = NavType.StringType; defaultValue = "" })
                            ) { entry ->
                                val raw = entry.arguments?.getString("id").orEmpty()
                                val bookId = remember(raw) { URLDecoder.decode(raw, "UTF-8") }
                                val book by vm.observeAudiobook(bookId).collectAsStateWithLifecycle(initialValue = null)
                                val chapters by vm.observeAudiobookChapters(bookId).collectAsStateWithLifecycle(initialValue = emptyList())
                                val activeMediaId by vm.activeMediaId.collectAsStateWithLifecycle()
                                val noteCountsByMedia by vm.noteCountsByMedia.collectAsStateWithLifecycle()
                                AudiobookDetailScreen(
                                    book = book,
                                    chapters = chapters,
                                    activeMediaId = activeMediaId,
                                    noteCounts = noteCountsByMedia,
                                    onBack = { navController.popBackStack() },
                                    onPlayBook = { b, chs, idx ->
                                        vm.playAudiobook(b, chs, idx)
                                        showNowPlaying = true
                                    },
                                    onDownloadAll = { vm.downloadAudiobookOffline(it) },
                                    onDeleteBook = { vm.deleteAudiobook(it) }
                                )
                            }

                            composable(ROUTE_QUEUE) {
                                val queueItems by vm.queueItems.collectAsStateWithLifecycle()
                                val currentSpeed by vm.playbackSpeed.collectAsStateWithLifecycle()
                                QueueScreen(
                                    queueItems = queueItems,
                                    currentSpeed = currentSpeed,
                                    fullEpisodeTitles = prefs.fullEpisodeTitles,
                                    onBack = { navController.popBackStack() },
                                    onPlayItem = {
                                        vm.playQueueItem(it)
                                        showNowPlaying = true
                                    },
                                    onMoveItem = { from, to -> vm.moveQueueItem(from, to) },
                                    onRemoveItem = { vm.removeFromQueue(it) },
                                    onClearQueue = { vm.clearQueue() }
                                )
                            }

                            composable(ROUTE_SEARCH) {
                                val searchState by vm.searchState.collectAsStateWithLifecycle()
                                SearchScreen(
                                    state = searchState,
                                    onBack = { navController.popBackStack() },
                                    onSearch = { vm.performUnifiedSearch(it) },
                                    onPlayLocalRadio = { vm.playRadioEntity(it) },
                                    onPlayRemoteRadio = { vm.playRadio(it) },
                                    onPlayLocalEpisode = { vm.playEpisode(it) },
                                    onSubscribePodcast = { vm.subscribePodcast(it.feedUrl) },
                                    onOpenLocalBook = openAudiobookDetail,
                                    onImportLibriVox = { preview ->
                                        vm.importLibriVoxBook(preview) { bookId -> openAudiobookDetail(bookId) }
                                    },
                                    onOpenNote = { bm ->
                                        vm.playBookmark(bm) {
                                            navController.popBackStack()
                                            showNowPlaying = true
                                        }
                                    }
                                )
                            }

                            composable(ROUTE_SETTINGS) {
                                val doctextCatalog by vm.doctextCatalog.collectAsStateWithLifecycle()
                                val summary by vm.listeningSummary.collectAsStateWithLifecycle()
                                val allBookmarks by vm.allBookmarks.collectAsStateWithLifecycle()
                                val appUpdateState by vm.appUpdateState.collectAsStateWithLifecycle()
                                SettingsAndStatsScreen(
                                    prefs = prefs,
                                    doctextCatalog = doctextCatalog,
                                    summary = summary,
                                    bookmarks = allBookmarks,
                                    onBack = { navController.popBackStack() },
                                    onSetThemeMode = { vm.setThemeMode(it) },
                                    onSetShapeStyle = { vm.setShapeStyle(it) },
                                    onSetFontChoice = { vm.setFontChoice(it) },
                                    onSetDefaultRadioSection = { vm.setDefaultRadioSection(it) },
                                    onSetDefaultPodcastSection = { vm.setDefaultPodcastSection(it) },
                                    onSetRewindSeconds = { vm.setRewindSeconds(it) },
                                    onSetForwardSeconds = { vm.setForwardSeconds(it) },
                                    onSetSmartRewind = { vm.setSmartRewind(it) },
                                    onSetAutoNextAudiobook = { vm.setAutoPlayNextAudiobookChapter(it) },
                                    onSetAutoNextPodcast = { vm.setAutoPlayNextPodcastEpisode(it) },
                                    onSetWifiOnly = { vm.setWifiOnlyDownloads(it, context) },
                                    onSetAutoDelete = { vm.setAutoDeletePlayed(it) },
                                    onSetShakeSleep = { vm.setShakeToResetSleep(it) },
                                    onSetSleepTactileWarning = { vm.setSleepTimerTactileWarning(it) },
                                    onSetBackgroundSyncInterval = { vm.setBackgroundSyncInterval(it, context) },
                                    onSetAutoDownloadNextChapter = { vm.setAutoDownloadNextAudiobookChapter(it) },
                                    onSetSwipeDownPlayer = { vm.setSwipeDownToMinimizePlayer(it) },
                                    onSetMiniPlayerSwipe = { vm.setMiniPlayerHorizontalSwipe(it) },
                                    onSetInboxSwipeRight = { vm.setInboxSwipeRightAction(it) },
                                    onSetInboxSwipeLeft = { vm.setInboxSwipeLeftAction(it) },
                                    onSetFormatSpeed = { format, sp -> vm.setSpeedForFormat(format, sp) },
                                    onSetFormatSkipSilence = { format, en -> vm.setSkipSilenceForFormat(format, en) },
                                    onSetFormatVoiceBoost = { format, en -> vm.setVoiceBoostForFormat(format, en) },
                                    onSetFullEpisodeTitles = { vm.setFullEpisodeTitles(it) },
                                    onPickDoctextFolder = { doctextFolderPickerLauncher.launch(null) },
                                    onReloadDoctextFolder = { vm.reloadDoctextCatalog() },
                                    onClearDoctextFolder = { vm.clearDoctextFolder() },
                                    onPickExportFolder = {
                                        pendingExportAfterFolderPick = null
                                        exportFolderPickerLauncher.launch(null)
                                    },
                                    onResetExportFolder = { vm.clearPodcastExportFolder() },
                                    onImportOpml = { opmlImportLauncher.launch(arrayOf("*/*")) },
                                    onExportOpml = { opmlExportLauncher.launch("doclisten_podcasts.opml") },
                                    onExportJsonBackup = { jsonBackupExportLauncher.launch("doclisten_backup.json") },
                                    onImportJsonBackup = { jsonBackupImportLauncher.launch(arrayOf("application/json", "*/*")) },
                                    onOpenBookmark = { bm ->
                                        vm.playBookmark(bm) {
                                            navController.popBackStack()
                                            showNowPlaying = true
                                        }
                                    },
                                    onUpdateBookmark = { vm.updateStudyNote(it) },
                                    onDeleteBookmark = { vm.deleteBookmark(it) },
                                    appUpdateState = appUpdateState,
                                    onCheckAppUpdate = { vm.checkForAppUpdate() },
                                    onOpenExternalUrl = { url ->
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                        }.onFailure {
                                            vm.showStatus("No se pudo abrir el enlace de descarga")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Now Playing Sheet Overlay with fluid vertical slide motion
        AnimatedVisibility(
            visible = showNowPlaying,
            enter = slideInVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it / 3 }
            ) + fadeIn(),
            exit = slideOutVertically(
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                targetOffsetY = { it / 3 }
            ) + fadeOut()
        ) {
            NowPlayingOverlayHost(
                vm = vm,
                prefs = prefs,
                onClose = { showNowPlaying = false },
                onOpenPodcastSubscription = { feedUrl ->
                    showNowPlaying = false
                    openPodcastDetail(feedUrl)
                },
                onRequestEpisodeExport = { ep -> episodeToExport = ep },
                onLaunchStudyMarkdownExport = { filename -> studyMarkdownExportLauncher.launch(filename) },
                onOpenStudyBundleExport = { showStudyBundleExportDialog = true }
            )
        }

        // Monochrome Editorial Status Toast Banner (with optional Undo action)
        AnimatedVisibility(
            visible = statusBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val banner = statusBanner
            if (banner != null) {
                val shape = InkTheme.shapes.control()
                val undoShape = InkTheme.shapes.badge(roundedRadius = 6.dp)
                Row(
                    modifier = Modifier
                        .clip(shape)
                        .background(InkTheme.colors.ink, shape)
                        .border(InkTheme.spacing.strokeStrong, InkTheme.colors.paper, shape)
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = banner.text,
                        style = InkTheme.typography.button,
                        color = InkTheme.colors.paper,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!banner.undoLabel.isNullOrBlank() && banner.onUndo != null) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clickable { banner.onUndo.invoke() }
                                .testTag("status_banner_undo_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(undoShape)
                                    .background(InkTheme.colors.paper, undoShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = banner.undoLabel.uppercase(),
                                    style = InkTheme.typography.badge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = InkTheme.colors.ink,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    InkIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Cerrar aviso",
                        bordered = false,
                        inverted = true,
                        onClick = { vm.clearStatusBanner() }
                    )
                }
            }
        }

        // OPML Preview & Batch Confirm Dialog
        val candidates = opmlCandidates
        if (candidates != null) {
            InkDialog(
                title = "Importar OPML (${candidates.size})",
                onDismissRequest = { vm.dismissOpmlImport() },
                dismissText = "Cancelar",
                confirmText = "Importar todos",
                onConfirm = { vm.confirmOpmlImport(candidates) }
            ) {
                Text(
                    text = "Se encontraron ${candidates.size} suscripciones RSS en el archivo OPML:",
                    style = InkTheme.typography.subtitle
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(200.dp)) {
                    items(candidates, key = { it.feedUrl }) { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InkBadge(text = "RSS", inverted = false)
                            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                            Text(
                                text = entry.title,
                                style = InkTheme.typography.body,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Top-bar '+' Dialog to subscribe by RSS URL
        if (showAddPodcastRssDialog) {
            var rssUrl by remember { mutableStateOf("") }
            InkDialog(
                title = "Suscribir por URL RSS",
                onDismissRequest = { showAddPodcastRssDialog = false },
                dismissText = "Cancelar",
                confirmText = "Suscribir",
                onConfirm = {
                    vm.subscribePodcast(rssUrl)
                    showAddPodcastRssDialog = false
                }
            ) {
                Text(
                    text = "Pega cualquier enlace RSS 2.0, Atom o compatible con Podcasting 2.0 (capítulos y transcripciones).",
                    style = InkTheme.typography.subtitle
                )
                Spacer(modifier = Modifier.height(10.dp))
                InkSearchBar(
                    query = rssUrl,
                    onQueryChange = { rssUrl = it },
                    placeholder = "https://ejemplo.com/feed.xml"
                )
            }
        }

        // Podcast Episode Audio Export Dialog (Automatic Music/DOCListen or Custom Folder)
        val exportEp = episodeToExport
        if (exportEp != null) {
            val savedFolderUri = prefs.podcastExportFolderUri
            val savedFolderName = prefs.podcastExportFolderName.ifBlank { "Carpeta elegida" }
            InkDialog(
                title = "Exportar archivo de audio",
                onDismissRequest = { episodeToExport = null },
                dismissText = "Cerrar"
            ) {
                Text(
                    text = exportEp.title,
                    style = InkTheme.typography.body,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (exportEp.localFilePath != null) {
                        "Se copiará el archivo offline directamente al almacenamiento del dispositivo."
                    } else {
                        "Se descargará y guardará como archivo de audio reproducible en cualquier app."
                    },
                    style = InkTheme.typography.caption,
                    color = InkTheme.colors.inkMuted
                )
                Spacer(modifier = Modifier.height(12.dp))
                InkPrimaryButton(
                    text = "Automática (Música/DOCListen)",
                    icon = Icons.Rounded.MusicNote,
                    onClick = {
                        episodeToExport = null
                        vm.exportEpisodeAuto(exportEp)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_audio_auto_btn")
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (savedFolderUri.isNotBlank()) {
                    InkOutlinedButton(
                        text = "Guardar en $savedFolderName",
                        icon = Icons.Rounded.FolderOpen,
                        onClick = {
                            episodeToExport = null
                            vm.exportEpisodeToCustomFolder(exportEp, Uri.parse(savedFolderUri))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_audio_saved_folder_btn")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    InkOutlinedButton(
                        text = "Elegir otra carpeta...",
                        onClick = {
                            pendingExportAfterFolderPick = exportEp
                            episodeToExport = null
                            exportFolderPickerLauncher.launch(null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_audio_change_folder_btn")
                    )
                } else {
                    InkOutlinedButton(
                        text = "Elegir carpeta en el dispositivo...",
                        icon = Icons.Rounded.FolderOpen,
                        onClick = {
                            pendingExportAfterFolderPick = exportEp
                            episodeToExport = null
                            exportFolderPickerLauncher.launch(null)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_audio_pick_folder_btn")
                    )
                }
            }
        }

        // Customizable Study Export Dialog: Separate files (.md / .vtt / audio) OR All-in-one ZIP
        val currentStudyItem = remember(showStudyBundleExportDialog) {
            if (showStudyBundleExportDialog) vm.playbackState.value.currentItem else null
        }
        if (showStudyBundleExportDialog && currentStudyItem != null) {
            val savedFolderUri = prefs.podcastExportFolderUri
            val savedFolderName = prefs.podcastExportFolderName.ifBlank { "Carpeta elegida" }
            val safeTitle = remember(currentStudyItem.title) {
                currentStudyItem.title
                    .replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ _-]"), "_")
                    .trim()
                    .take(48)
                    .ifBlank { "estudio" }
            }
            var asZip by remember { mutableStateOf(true) }
            var includeAudio by remember { mutableStateOf(true) }
            var includeMarkdown by remember { mutableStateOf(true) }
            var includeVtt by remember { mutableStateOf(true) }

            val selection = StudyExportSelection(
                includeAudio = includeAudio,
                includeMarkdown = includeMarkdown,
                includeTranscriptVtt = includeVtt
            )
            val anySelected = includeAudio || includeMarkdown || includeVtt
            val onlyMarkdown = !includeAudio && includeMarkdown && !includeVtt
            val onlyVtt = !includeAudio && !includeMarkdown && includeVtt

            val selectedSummary = buildList {
                if (includeAudio) add("Audio")
                if (includeMarkdown) add("Notas (.md)")
                if (includeVtt) add("Transcript (.vtt)")
            }.joinToString(" + ").ifBlank { "Selecciona al menos un archivo" }

            InkDialog(
                title = "Exportar estudio",
                onDismissRequest = { showStudyBundleExportDialog = false },
                dismissText = "Cerrar"
            ) {
                Text(
                    text = currentStudyItem.title,
                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "FORMATO DE EXPORTACIÓN",
                    style = InkTheme.typography.badge,
                    color = InkTheme.colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InkFilterChip(
                        label = "ZIP todo en uno",
                        selected = asZip,
                        onClick = { asZip = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_mode_zip")
                    )
                    InkFilterChip(
                        label = "Archivos sueltos",
                        selected = !asZip,
                        onClick = { asZip = false },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_mode_separate")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "QUÉ INCLUIR",
                    style = InkTheme.typography.badge,
                    color = InkTheme.colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InkFilterChip(
                        label = "Audio",
                        selected = includeAudio,
                        onClick = { includeAudio = !includeAudio },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_toggle_audio")
                    )
                    InkFilterChip(
                        label = "Notas .md",
                        selected = includeMarkdown,
                        onClick = { includeMarkdown = !includeMarkdown },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_toggle_md")
                    )
                    InkFilterChip(
                        label = "VTT",
                        selected = includeVtt,
                        onClick = { includeVtt = !includeVtt },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_toggle_vtt")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (asZip) {
                        "Se empaquetará en un único .zip: $selectedSummary"
                    } else {
                        "Se guardarán por separado: $selectedSummary"
                    },
                    style = InkTheme.typography.caption,
                    color = InkTheme.colors.inkMuted
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (asZip) {
                    InkPrimaryButton(
                        text = "Guardar ZIP (Descargas/DOCListen)",
                        icon = Icons.Rounded.FolderZip,
                        enabled = anySelected,
                        onClick = {
                            showStudyBundleExportDialog = false
                            vm.exportCurrentStudyZipAuto(selection)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_study_zip_auto_btn")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    InkOutlinedButton(
                        text = "Elegir ubicación del ZIP...",
                        icon = Icons.Rounded.IosShare,
                        enabled = anySelected,
                        onClick = {
                            pendingStudyExportSelection = selection
                            showStudyBundleExportDialog = false
                            studyZipExportLauncher.launch("${safeTitle}_estudio.zip")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_study_zip_saf_btn")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (savedFolderUri.isNotBlank()) {
                        InkOutlinedButton(
                            text = "ZIP en $savedFolderName",
                            icon = Icons.Rounded.FolderOpen,
                            enabled = anySelected,
                            onClick = {
                                showStudyBundleExportDialog = false
                                vm.exportCurrentStudyZipToFolder(Uri.parse(savedFolderUri), selection)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_study_zip_saved_folder_btn")
                        )
                    } else {
                        InkOutlinedButton(
                            text = "Elegir carpeta para el ZIP...",
                            icon = Icons.Rounded.FolderOpen,
                            enabled = anySelected,
                            onClick = {
                                pendingExportAfterFolderPick = null
                                pendingStudyExportSelection = selection
                                pendingStudyFolderIsZip = true
                                pendingStudyBundleFolderPick = true
                                showStudyBundleExportDialog = false
                                exportFolderPickerLauncher.launch(null)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_study_zip_pick_folder_btn")
                        )
                    }
                } else {
                    if (onlyMarkdown) {
                        InkPrimaryButton(
                            text = "Elegir dónde guardar .md...",
                            icon = Icons.Rounded.Description,
                            onClick = {
                                showStudyBundleExportDialog = false
                                studyMarkdownExportLauncher.launch("${safeTitle}_notas.md")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_study_md_only_btn")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        InkOutlinedButton(
                            text = "Guardar .md en Descargas/DOCListen",
                            icon = Icons.Rounded.IosShare,
                            onClick = {
                                showStudyBundleExportDialog = false
                                vm.exportCurrentStudyFilesAuto(selection)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_study_md_auto_btn")
                        )
                    } else if (onlyVtt) {
                        InkPrimaryButton(
                            text = "Elegir dónde guardar transcript .vtt...",
                            icon = Icons.Rounded.Subtitles,
                            onClick = {
                                showStudyBundleExportDialog = false
                                studyVttExportLauncher.launch("${safeTitle}_transcript.vtt")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_study_vtt_only_btn")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        InkOutlinedButton(
                            text = "Guardar .vtt en Descargas/DOCListen",
                            icon = Icons.Rounded.IosShare,
                            onClick = {
                                showStudyBundleExportDialog = false
                                vm.exportCurrentStudyFilesAuto(selection)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_study_vtt_auto_btn")
                        )
                    } else {
                        InkPrimaryButton(
                            text = "Guardar en Descargas/DOCListen",
                            icon = Icons.Rounded.IosShare,
                            enabled = anySelected,
                            onClick = {
                                showStudyBundleExportDialog = false
                                vm.exportCurrentStudyFilesAuto(selection)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_study_bundle_auto_btn")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (savedFolderUri.isNotBlank()) {
                            InkOutlinedButton(
                                text = "Guardar en $savedFolderName",
                                icon = Icons.Rounded.FolderOpen,
                                enabled = anySelected,
                                onClick = {
                                    showStudyBundleExportDialog = false
                                    vm.exportCurrentStudyFilesToFolder(Uri.parse(savedFolderUri), selection)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_study_bundle_saved_folder_btn")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            InkOutlinedButton(
                                text = "Elegir otra carpeta...",
                                enabled = anySelected,
                                onClick = {
                                    pendingExportAfterFolderPick = null
                                    pendingStudyExportSelection = selection
                                    pendingStudyFolderIsZip = false
                                    pendingStudyBundleFolderPick = true
                                    showStudyBundleExportDialog = false
                                    exportFolderPickerLauncher.launch(null)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_study_bundle_change_folder_btn")
                            )
                        } else {
                            InkOutlinedButton(
                                text = "Elegir carpeta en el dispositivo...",
                                icon = Icons.Rounded.FolderOpen,
                                enabled = anySelected,
                                onClick = {
                                    pendingExportAfterFolderPick = null
                                    pendingStudyExportSelection = selection
                                    pendingStudyFolderIsZip = false
                                    pendingStudyBundleFolderPick = true
                                    showStudyBundleExportDialog = false
                                    exportFolderPickerLauncher.launch(null)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_study_bundle_pick_folder_btn")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerHost(
    vm: DOCListenViewModel,
    horizontalSwipeEnabled: Boolean,
    onExpand: () -> Unit
) {
    val playbackState by vm.playbackState.collectAsStateWithLifecycle()
    if (playbackState.currentItem != null) {
        InkMiniPlayer(
            state = playbackState,
            horizontalSwipeEnabled = horizontalSwipeEnabled,
            onExpand = onExpand,
            onTogglePlayPause = { vm.engine.togglePlayPause() },
            onFastForward = { vm.engine.fastForward() },
            onSwipePause = { vm.engine.pause() },
            onDismiss = { vm.engine.stopAndDismiss() }
        )
    }
}

@Composable
private fun NowPlayingOverlayHost(
    vm: DOCListenViewModel,
    prefs: com.example.data.model.UserPreferences,
    onClose: () -> Unit,
    onOpenPodcastSubscription: (String) -> Unit,
    onRequestEpisodeExport: (EpisodeEntity) -> Unit,
    onLaunchStudyMarkdownExport: (String) -> Unit,
    onOpenStudyBundleExport: () -> Unit
) {
    val playbackState by vm.playbackState.collectAsStateWithLifecycle()
    val sleepTimerState by vm.sleepTimerState.collectAsStateWithLifecycle()
    val downloadedEpisodes by vm.downloadedEpisodes.collectAsStateWithLifecycle()
    val favoriteRadios by vm.favoriteRadios.collectAsStateWithLifecycle()
    val doctextCatalog by vm.doctextCatalog.collectAsStateWithLifecycle()
    val queueItems by vm.queueItems.collectAsStateWithLifecycle()
    val activeId = playbackState.currentItem?.mediaId.orEmpty()
    val itemBookmarks by vm.observeBookmarks(activeId).collectAsStateWithLifecycle(initialValue = emptyList())
    val isEpisodeDownloaded = remember(downloadedEpisodes, activeId) {
        downloadedEpisodes.any { it.guid == activeId }
    }
    val isRadioFav = remember(favoriteRadios, activeId) {
        favoriteRadios.any { it.stationUuid == activeId }
    }
    NowPlayingScreen(
        playbackState = playbackState,
        sleepState = sleepTimerState,
        prefs = prefs,
        doctextCatalog = doctextCatalog,
        bookmarks = itemBookmarks,
        queueItems = queueItems,
        isCurrentEpisodeDownloaded = isEpisodeDownloaded,
        isCurrentRadioFavorite = isRadioFav,
        onClose = onClose,
        onOpenPodcastSubscription = onOpenPodcastSubscription,
        onTogglePlayPause = { vm.engine.togglePlayPause() },
        onPrevious = { vm.engine.previousTrackOrChapter() },
        onNext = { vm.engine.nextTrackOrChapter() },
        onRewind = { vm.engine.rewind() },
        onForward = { vm.engine.fastForward() },
        onRetry = { vm.engine.retryCurrent() },
        onSeekTo = { vm.engine.seekTo(it) },
        onToggleDownload = { vm.toggleCurrentEpisodeDownload() },
        onExportCurrentPodcast = {
            if (activeId.isNotBlank()) {
                vm.findEpisodeForExport(activeId) { ep ->
                    if (ep != null) onRequestEpisodeExport(ep)
                }
            }
        },
        onToggleRadioFavorite = { vm.toggleCurrentRadioFavorite() },
        onSetSpeed = { vm.engine.setSpeed(it) },
        onSetSkipSilence = { vm.engine.setSkipSilence(it) },
        onSetVoiceBoost = { vm.engine.setVoiceBoost(it) },
        onStartSleepMinutes = { vm.engine.sleepTimer.startMinutes(it) },
        onStartSleepEndOfItem = { count -> vm.engine.sleepTimer.startEndOfItem(count) },
        onExtendSleep = { vm.engine.sleepTimer.extendMinutes(10) },
        onCancelSleep = { vm.engine.sleepTimer.cancel() },
        onSelectChapter = { vm.engine.selectChapter(it) },
        onAddBookmark = { label, note -> vm.addCurrentBookmark(label, note) },
        onAddStudyNote = { posMs, label, note -> vm.addStudyNoteAt(posMs, label, note) },
        onUpdateStudyNote = { vm.updateStudyNote(it) },
        onDeleteBookmark = { vm.deleteBookmark(it) },
        onExportStudyNotesMd = {
            val safeTitle = (playbackState.currentItem?.title ?: "notas")
                .replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ _-]"), "_")
                .trim()
                .take(48)
                .ifBlank { "notas" }
            onLaunchStudyMarkdownExport("${safeTitle}_notas.md")
        },
        onExportStudyBundle = onOpenStudyBundleExport,
        onPlayQueueItem = { vm.playQueueItem(it) },
        onCancelAutoNext = { vm.engine.cancelAutoNext() },
        onPlayAutoNextNow = { vm.engine.playPendingAutoNextNow() }
    )
}
