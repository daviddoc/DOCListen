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
import com.example.data.model.InkFontChoice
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
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val VOICE_BOOST = booleanPreferencesKey("voice_boost")
        val REWIND_SECONDS = intPreferencesKey("rewind_seconds")
        val FORWARD_SECONDS = intPreferencesKey("forward_seconds")
        val SMART_REWIND = booleanPreferencesKey("smart_rewind")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val AUTO_DELETE = booleanPreferencesKey("auto_delete_played")
        val SHAKE_SLEEP = booleanPreferencesKey("shake_to_reset_sleep")
        val DEFAULT_SLEEP_MIN = intPreferencesKey("default_sleep_minutes")
    }

    val preferencesFlow: Flow<UserPreferences> = context.docListenDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            shapeStyle = prefs[Keys.SHAPE_STYLE]?.let { runCatching { InkShapeStyle.valueOf(it) }.getOrNull() } ?: InkShapeStyle.ROUNDED,
            fontChoice = prefs[Keys.FONT_CHOICE]?.let { runCatching { InkFontChoice.valueOf(it) }.getOrNull() } ?: InkFontChoice.PUBLIC_SANS,
            defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
            voiceBoost = prefs[Keys.VOICE_BOOST] ?: false,
            rewindSeconds = prefs[Keys.REWIND_SECONDS] ?: 15,
            forwardSeconds = prefs[Keys.FORWARD_SECONDS] ?: 30,
            smartRewind = prefs[Keys.SMART_REWIND] ?: true,
            wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: true,
            autoDeletePlayed = prefs[Keys.AUTO_DELETE] ?: true,
            shakeToResetSleepTimer = prefs[Keys.SHAKE_SLEEP] ?: true,
            defaultSleepMinutes = prefs[Keys.DEFAULT_SLEEP_MIN] ?: 30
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

    suspend fun setDefaultSleepMinutes(minutes: Int) {
        context.docListenDataStore.edit { it[Keys.DEFAULT_SLEEP_MIN] = minutes }
    }
}
