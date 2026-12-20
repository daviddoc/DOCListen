package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BackgroundSyncInterval
import com.example.data.model.InboxSwipeAction
import com.example.data.model.InkFontChoice
import com.example.data.model.MediaFormat
import com.example.data.model.PodcastDefaultSection
import com.example.data.model.RadioDefaultSection
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.designsystem.InkShapeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.docListenDataStore: DataStore<Preferences> by preferencesDataStore(name = "doclisten_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHAPE_STYLE = stringPreferencesKey("shape_style")
        val FONT_CHOICE = stringPreferencesKey("font_choice")
        val DEFAULT_RADIO_SECTION = stringPreferencesKey("default_radio_section")
        val DEFAULT_PODCAST_SECTION = stringPreferencesKey("default_podcast_section")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val VOICE_BOOST = booleanPreferencesKey("voice_boost")
        val PODCAST_SPEED = floatPreferencesKey("podcast_speed")
        val PODCAST_SKIP_SILENCE = booleanPreferencesKey("podcast_skip_silence")
        val PODCAST_VOICE_BOOST = booleanPreferencesKey("podcast_voice_boost")
        val AUDIOBOOK_SPEED = floatPreferencesKey("audiobook_speed")
        val AUDIOBOOK_SKIP_SILENCE = booleanPreferencesKey("audiobook_skip_silence")
        val AUDIOBOOK_VOICE_BOOST = booleanPreferencesKey("audiobook_voice_boost")
        val RADIO_VOICE_BOOST = booleanPreferencesKey("radio_voice_boost")
        val REWIND_SECONDS = intPreferencesKey("rewind_seconds")
        val FORWARD_SECONDS = intPreferencesKey("forward_seconds")
        val SMART_REWIND = booleanPreferencesKey("smart_rewind")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val AUTO_DELETE = booleanPreferencesKey("auto_delete_played")
        val SHAKE_SLEEP = booleanPreferencesKey("shake_to_reset_sleep")
        val SLEEP_TACTILE_WARN = booleanPreferencesKey("sleep_tactile_warning")
        val DEFAULT_SLEEP_MIN = intPreferencesKey("default_sleep_minutes")
        val AUTO_NEXT_AUDIOBOOK = booleanPreferencesKey("auto_next_audiobook_chapter")
        val AUTO_NEXT_PODCAST = booleanPreferencesKey("auto_next_podcast_episode")
        val BG_SYNC_INTERVAL = stringPreferencesKey("background_sync_interval")
        val AUTO_DL_NEXT_CHAPTER = booleanPreferencesKey("auto_dl_next_audiobook_chapter")
        val SWIPE_DOWN_PLAYER = booleanPreferencesKey("swipe_down_minimize_player")
        val MINI_PLAYER_SWIPE = booleanPreferencesKey("mini_player_horizontal_swipe")
        val INBOX_SWIPE_RIGHT = stringPreferencesKey("inbox_swipe_right_action")
        val INBOX_SWIPE_LEFT = stringPreferencesKey("inbox_swipe_left_action")
        val FULL_EPISODE_TITLES = booleanPreferencesKey("full_episode_titles")
        val EXPORT_FOLDER_URI = stringPreferencesKey("podcast_export_folder_uri")
        val EXPORT_FOLDER_NAME = stringPreferencesKey("podcast_export_folder_name")
        val DOCTEXT_FOLDER_URI = stringPreferencesKey("doctext_folder_uri")
        val DOCTEXT_FOLDER_NAME = stringPreferencesKey("doctext_folder_name")
    }

    val preferencesFlow: Flow<UserPreferences> = context.docListenDataStore.data.map { prefs ->
        val legacySpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f
        val legacySkip = prefs[Keys.SKIP_SILENCE] ?: false
        val legacyVoice = prefs[Keys.VOICE_BOOST] ?: false
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            shapeStyle = prefs[Keys.SHAPE_STYLE]?.let { runCatching { InkShapeStyle.valueOf(it) }.getOrNull() } ?: InkShapeStyle.ROUNDED,
            fontChoice = prefs[Keys.FONT_CHOICE]?.let { runCatching { InkFontChoice.valueOf(it) }.getOrNull() } ?: InkFontChoice.PUBLIC_SANS,
            defaultRadioSection = prefs[Keys.DEFAULT_RADIO_SECTION]?.let { runCatching { RadioDefaultSection.valueOf(it) }.getOrNull() } ?: RadioDefaultSection.SPAIN,
            defaultPodcastSection = prefs[Keys.DEFAULT_PODCAST_SECTION]?.let { runCatching { PodcastDefaultSection.valueOf(it) }.getOrNull() } ?: PodcastDefaultSection.INBOX,
            defaultSpeed = legacySpeed,
            skipSilence = legacySkip,
            voiceBoost = legacyVoice,
            podcastSpeed = prefs[Keys.PODCAST_SPEED] ?: legacySpeed,
            podcastSkipSilence = prefs[Keys.PODCAST_SKIP_SILENCE] ?: legacySkip,
            podcastVoiceBoost = prefs[Keys.PODCAST_VOICE_BOOST] ?: legacyVoice,
            audiobookSpeed = prefs[Keys.AUDIOBOOK_SPEED] ?: legacySpeed,
            audiobookSkipSilence = prefs[Keys.AUDIOBOOK_SKIP_SILENCE] ?: false,
            audiobookVoiceBoost = prefs[Keys.AUDIOBOOK_VOICE_BOOST] ?: legacyVoice,
            radioVoiceBoost = prefs[Keys.RADIO_VOICE_BOOST] ?: legacyVoice,
            rewindSeconds = prefs[Keys.REWIND_SECONDS] ?: 15,
            forwardSeconds = prefs[Keys.FORWARD_SECONDS] ?: 30,
            smartRewind = prefs[Keys.SMART_REWIND] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: true,
            autoDeletePlayed = prefs[Keys.AUTO_DELETE] ?: true,
            shakeToResetSleepTimer = prefs[Keys.SHAKE_SLEEP] ?: true,
            sleepTimerTactileWarning = prefs[Keys.SLEEP_TACTILE_WARN] ?: true,
            defaultSleepMinutes = prefs[Keys.DEFAULT_SLEEP_MIN] ?: 30,
            autoPlayNextAudiobookChapter = prefs[Keys.AUTO_NEXT_AUDIOBOOK] ?: true,
            autoPlayNextPodcastEpisode = prefs[Keys.AUTO_NEXT_PODCAST] ?: true,
            backgroundSyncInterval = prefs[Keys.BG_SYNC_INTERVAL]?.let { runCatching { BackgroundSyncInterval.valueOf(it) }.getOrNull() } ?: BackgroundSyncInterval.H12,
            autoDownloadNextAudiobookChapter = prefs[Keys.AUTO_DL_NEXT_CHAPTER] ?: true,
            swipeDownToMinimizePlayer = prefs[Keys.SWIPE_DOWN_PLAYER] ?: true,
            miniPlayerHorizontalSwipe = prefs[Keys.MINI_PLAYER_SWIPE] ?: true,
            inboxSwipeRightAction = prefs[Keys.INBOX_SWIPE_RIGHT]?.let { runCatching { InboxSwipeAction.valueOf(it) }.getOrNull() } ?: InboxSwipeAction.QUEUE,
            inboxSwipeLeftAction = prefs[Keys.INBOX_SWIPE_LEFT]?.let { runCatching { InboxSwipeAction.valueOf(it) }.getOrNull() } ?: InboxSwipeAction.ARCHIVE,
            fullEpisodeTitles = prefs[Keys.FULL_EPISODE_TITLES] ?: false,
            podcastExportFolderUri = prefs[Keys.EXPORT_FOLDER_URI] ?: "",
            podcastExportFolderName = prefs[Keys.EXPORT_FOLDER_NAME] ?: "",
            doctextFolderUri = prefs[Keys.DOCTEXT_FOLDER_URI] ?: "",
            doctextFolderName = prefs[Keys.DOCTEXT_FOLDER_NAME] ?: ""
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.docListenDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setShapeStyle(style: InkShapeStyle) {
        context.docListenDataStore.edit { it[Keys.SHAPE_STYLE] = style.name }
    }

    suspend fun setFontChoice(font: InkFontChoice) {
        context.docListenDataStore.edit { it[Keys.FONT_CHOICE] = font.name }
    }

    suspend fun setDefaultSpeed(speed: Float) {
        context.docListenDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.5f, 3.0f) }
    }

    suspend fun setSkipSilence(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun setVoiceBoost(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.VOICE_BOOST] = enabled }
    }

    suspend fun setSpeedForFormat(format: MediaFormat, speed: Float) {
        val clamped = speed.coerceIn(0.5f, 3.0f)
        context.docListenDataStore.edit {
            when (format) {
                MediaFormat.PODCAST -> it[Keys.PODCAST_SPEED] = clamped
                MediaFormat.AUDIOBOOK -> it[Keys.AUDIOBOOK_SPEED] = clamped
                MediaFormat.RADIO -> Unit
            }
            it[Keys.DEFAULT_SPEED] = clamped
        }
    }

    suspend fun setSkipSilenceForFormat(format: MediaFormat, enabled: Boolean) {
        context.docListenDataStore.edit {
            when (format) {
                MediaFormat.PODCAST -> it[Keys.PODCAST_SKIP_SILENCE] = enabled
                MediaFormat.AUDIOBOOK -> it[Keys.AUDIOBOOK_SKIP_SILENCE] = enabled
                MediaFormat.RADIO -> Unit
            }
        }
    }

    suspend fun setVoiceBoostForFormat(format: MediaFormat, enabled: Boolean) {
        context.docListenDataStore.edit {
            when (format) {
                MediaFormat.PODCAST -> it[Keys.PODCAST_VOICE_BOOST] = enabled
                MediaFormat.AUDIOBOOK -> it[Keys.AUDIOBOOK_VOICE_BOOST] = enabled
                MediaFormat.RADIO -> it[Keys.RADIO_VOICE_BOOST] = enabled
            }
        }
    }

    suspend fun setRewindSeconds(sec: Int) {
        context.docListenDataStore.edit { it[Keys.REWIND_SECONDS] = sec }
    }

    suspend fun setForwardSeconds(sec: Int) {
        context.docListenDataStore.edit { it[Keys.FORWARD_SECONDS] = sec }
    }

    suspend fun setSmartRewind(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.SMART_REWIND] = enabled }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setAutoDeletePlayed(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.AUTO_DELETE] = enabled }
    }

    suspend fun setShakeToResetSleep(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.SHAKE_SLEEP] = enabled }
    }

    suspend fun setSleepTimerTactileWarning(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.SLEEP_TACTILE_WARN] = enabled }
    }

    suspend fun setDefaultSleepMinutes(minutes: Int) {
        context.docListenDataStore.edit { it[Keys.DEFAULT_SLEEP_MIN] = minutes }
    }

    suspend fun setDefaultRadioSection(section: RadioDefaultSection) {
        context.docListenDataStore.edit { it[Keys.DEFAULT_RADIO_SECTION] = section.name }
    }

    suspend fun setDefaultPodcastSection(section: PodcastDefaultSection) {
        context.docListenDataStore.edit { it[Keys.DEFAULT_PODCAST_SECTION] = section.name }
    }

    suspend fun setAutoPlayNextAudiobookChapter(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.AUTO_NEXT_AUDIOBOOK] = enabled }
    }

    suspend fun setAutoPlayNextPodcastEpisode(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.AUTO_NEXT_PODCAST] = enabled }
    }

    suspend fun setBackgroundSyncInterval(interval: BackgroundSyncInterval) {
        context.docListenDataStore.edit { it[Keys.BG_SYNC_INTERVAL] = interval.name }
    }

    suspend fun setAutoDownloadNextAudiobookChapter(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.AUTO_DL_NEXT_CHAPTER] = enabled }
    }

    suspend fun setSwipeDownToMinimizePlayer(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.SWIPE_DOWN_PLAYER] = enabled }
    }

    suspend fun setMiniPlayerHorizontalSwipe(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.MINI_PLAYER_SWIPE] = enabled }
    }

    suspend fun setInboxSwipeRightAction(action: InboxSwipeAction) {
        context.docListenDataStore.edit { it[Keys.INBOX_SWIPE_RIGHT] = action.name }
    }

    suspend fun setInboxSwipeLeftAction(action: InboxSwipeAction) {
        context.docListenDataStore.edit { it[Keys.INBOX_SWIPE_LEFT] = action.name }
    }

    suspend fun setFullEpisodeTitles(enabled: Boolean) {
        context.docListenDataStore.edit { it[Keys.FULL_EPISODE_TITLES] = enabled }
    }

    suspend fun setPodcastExportFolder(uri: String, displayName: String) {
        context.docListenDataStore.edit {
            it[Keys.EXPORT_FOLDER_URI] = uri
            it[Keys.EXPORT_FOLDER_NAME] = displayName
        }
    }

    suspend fun setDoctextFolder(uri: String, displayName: String) {
        context.docListenDataStore.edit {
            it[Keys.DOCTEXT_FOLDER_URI] = uri
            it[Keys.DOCTEXT_FOLDER_NAME] = displayName
        }
    }
}
