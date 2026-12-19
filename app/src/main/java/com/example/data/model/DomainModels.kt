package com.example.data.model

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
    LIBRIVOX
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

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val shapeStyle: InkShapeStyle = InkShapeStyle.ROUNDED,
    val fontChoice: InkFontChoice = InkFontChoice.PUBLIC_SANS,
    val defaultSpeed: Float = 1.0f,
    val skipSilence: Boolean = false,
    val voiceBoost: Boolean = false,
    val rewindSeconds: Int = 15,
    val forwardSeconds: Int = 30,
    val smartRewind: Boolean = true,
    val wifiOnlyDownloads: Boolean = true,
    val autoDeletePlayed: Boolean = true,
    val shakeToResetSleepTimer: Boolean = true,
    val defaultSleepMinutes: Int = 30
)

data class ChapterItem(
    val index: Int,
    val title: String,
    val startMs: Long,
    val durationMs: Long = 0L,
    val audioUrl: String? = null,
    val imageUrl: String? = null
)

data class TranscriptCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val speaker: String? = null
)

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

data class PodcastSearchResult(
    val feedUrl: String,
    val title: String,
    val author: String,
    val artworkUrl: String,
    val genre: String,
    val trackCount: Int
)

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
    val numSections: Int
)

data class ListeningSummary(
    val totalSeconds: Long = 0L,
    val savedSeconds: Long = 0L,
    val radioSeconds: Long = 0L,
    val podcastSeconds: Long = 0L,
    val audiobookSeconds: Long = 0L,
    val activeDays: Int = 0
)
