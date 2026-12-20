package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.designsystem.InkShapeStyle

enum class MediaFormat(val label: String) {
    RADIO("RADIO"),
    PODCAST("PODCAST"),
    AUDIOBOOK("AUDIOLIBRO")
}

enum class DownloadStatus {
    NONE,
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

enum class AudiobookSource {
    LOCAL_SAF,
    LIBRIVOX,
    INTERNET_ARCHIVE
}

enum class PodcastDirectorySource(val label: String) {
    FYYD("fyyd"),
    GPODDER("gPodder"),
    APPLE("Apple")
}

enum class AudiobookCatalogSource(val label: String) {
    LIBRIVOX("LibriVox"),
    ARCHIVE_ES("Archive Español"),
    ARCHIVE_BOOKS("Archive Libros"),
    ARCHIVE_SPOKEN("Clásicos Audio")
}

enum class SleepTimerMode {
    OFF,
    MINUTES,
    END_OF_ITEM
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro (Papel)"),
    DARK("Oscuro (Tinta)")
}

enum class InkFontChoice(val label: String) {
    PUBLIC_SANS("Public Sans"),
    SPACE_GROTESK("Space Grotesk"),
    MERRIWEATHER("Merriweather"),
    IOSEVKA("Iosevka Mono")
}

enum class RadioDefaultSection(val label: String) {
    SPAIN("España"),
    EXPLORE("Explorar"),
    FAVORITES("Favoritas"),
    RECENT("Recientes")
}

enum class PodcastDefaultSection(val label: String) {
    INBOX("Bandeja"),
    SUBS("Suscripciones"),
    DOWNLOADS("Descargas"),
    DISCOVER("Descubrir")
}

enum class BackgroundSyncInterval(val hours: Long, val label: String) {
    OFF(0L, "Desactivado"),
    H6(6L, "Cada 6 h"),
    H12(12L, "Cada 12 h"),
    H24(24L, "Cada 24 h")
}

enum class InboxSwipeAction(val label: String) {
    QUEUE("Encolar"),
    ARCHIVE("Archivar"),
    MARK_PLAYED("Escuchado"),
    DOWNLOAD("Descargar"),
    NONE("Desactivado")
}

@Immutable
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val shapeStyle: InkShapeStyle = InkShapeStyle.ROUNDED,
    val fontChoice: InkFontChoice = InkFontChoice.PUBLIC_SANS,
    val defaultRadioSection: RadioDefaultSection = RadioDefaultSection.SPAIN,
    val defaultPodcastSection: PodcastDefaultSection = PodcastDefaultSection.INBOX,
    // Legacy global defaults kept as fallback
    val defaultSpeed: Float = 1.0f,
    val skipSilence: Boolean = false,
    val voiceBoost: Boolean = false,
    // Independent per-format audio profiles
    val podcastSpeed: Float = 1.0f,
    val podcastSkipSilence: Boolean = false,
    val podcastVoiceBoost: Boolean = false,
    val audiobookSpeed: Float = 1.0f,
    val audiobookSkipSilence: Boolean = false,
    val audiobookVoiceBoost: Boolean = false,
    val radioVoiceBoost: Boolean = false,
    // Playback & sleep timer
    val rewindSeconds: Int = 15,
    val forwardSeconds: Int = 30,
    val smartRewind: Boolean = true,
    val wifiOnlyDownloads: Boolean = true,
    val autoDeletePlayed: Boolean = true,
    val shakeToResetSleepTimer: Boolean = true,
    val sleepTimerTactileWarning: Boolean = true,
    val defaultSleepMinutes: Int = 30,
    val autoPlayNextAudiobookChapter: Boolean = true,
    val autoPlayNextPodcastEpisode: Boolean = true,
    // Background sync & prefetch
    val backgroundSyncInterval: BackgroundSyncInterval = BackgroundSyncInterval.H12,
    val autoDownloadNextAudiobookChapter: Boolean = true,
    // Configurable gestures
    val swipeDownToMinimizePlayer: Boolean = true,
    val miniPlayerHorizontalSwipe: Boolean = true,
    val inboxSwipeRightAction: InboxSwipeAction = InboxSwipeAction.QUEUE,
    val inboxSwipeLeftAction: InboxSwipeAction = InboxSwipeAction.ARCHIVE,
    // Display preferences
    val fullEpisodeTitles: Boolean = false,
    // Podcast audio export destination (empty = automatic Music/DOCListen folder)
    val podcastExportFolderUri: String = "",
    val podcastExportFolderName: String = "",
    // Optional .doctext directory for quick-insert tags (#), people (@) and snippets (/)
    val doctextFolderUri: String = "",
    val doctextFolderName: String = ""
)

@Immutable
data class DoctextSnippet(
    val title: String,
    val content: String
)

@Immutable
data class DoctextCatalog(
    val tags: List<String> = emptyList(),
    val people: List<String> = emptyList(),
    val snippets: List<DoctextSnippet> = emptyList(),
    val normalizedTags: List<Pair<String, String>> = emptyList(),
    val normalizedPeople: List<Pair<String, String>> = emptyList(),
    val normalizedSnippets: List<Pair<DoctextSnippet, String>> = emptyList(),
    val folderName: String = "",
    val isLoaded: Boolean = false
) {
    val hasAnyItems: Boolean
        get() = tags.isNotEmpty() || people.isNotEmpty() || snippets.isNotEmpty()
}

@Immutable
data class ChapterItem(
    val index: Int,
    val title: String,
    val startMs: Long,
    val durationMs: Long = 0L,
    val audioUrl: String? = null,
    val imageUrl: String? = null
)

@Immutable
data class TranscriptCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val speaker: String? = null
)

@Immutable
data class PlayableAudio(
    val mediaId: String,
    val format: MediaFormat,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val localFilePath: String? = null,
    val artworkUrl: String? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val parentId: String = "",
    val showNotesHtml: String = "",
    val chaptersUrl: String? = null,
    val transcriptUrl: String? = null,
    val chapters: List<ChapterItem> = emptyList(),
    val preferredSpeed: Float? = null,
    val introSkipSec: Int = 0
)

@Immutable
data class PodcastSearchResult(
    val feedUrl: String,
    val title: String,
    val author: String,
    val artworkUrl: String,
    val genre: String,
    val trackCount: Int,
    val source: PodcastDirectorySource = PodcastDirectorySource.APPLE
)

@Immutable
data class RadioStationPreview(
    val stationUuid: String,
    val name: String,
    val streamUrl: String,
    val country: String,
    val language: String,
    val tags: String,
    val faviconUrl: String,
    val bitrate: Int,
    val codec: String,
    val votes: Int
)

@Immutable
data class LibriVoxBookPreview(
    val id: String,
    val title: String,
    val author: String,
    val description: String,
    val language: String,
    val totalTime: String,
    val totalTimeSecs: Long,
    val rssUrl: String,
    val archiveUrl: String,
    val numSections: Int,
    val source: AudiobookSource = AudiobookSource.LIBRIVOX,
    val archiveIdentifier: String = "",
    val artworkUrl: String = ""
)

@Immutable
data class ListeningSummary(
    val totalSeconds: Long = 0L,
    val savedSeconds: Long = 0L,
    val radioSeconds: Long = 0L,
    val podcastSeconds: Long = 0L,
    val audiobookSeconds: Long = 0L,
    val activeDays: Int = 0
)

@Immutable
data class AppUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val releaseTitle: String,
    val publishedAt: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String,
    val isUpdateAvailable: Boolean
)

@Immutable
sealed interface AppUpdateCheckState {
    data object Idle : AppUpdateCheckState
    data object Checking : AppUpdateCheckState
    data class Result(val info: AppUpdateInfo) : AppUpdateCheckState
    data class Error(val message: String, val fallbackUrl: String) : AppUpdateCheckState
}

