package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.DOCListenDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.OpenAudioApis
import com.example.data.repository.BackgroundSyncScheduler
import com.example.data.repository.DOCListenRepository
import com.example.player.AudioEngineController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DOCListenContainer(application: Application) {
    val appContext: Context = application.applicationContext
    val database: DOCListenDatabase = DOCListenDatabase.getInstance(application)
    val preferences: PreferencesRepository = PreferencesRepository(application)
    val apis: OpenAudioApis = OpenAudioApis()
    val repository: DOCListenRepository = DOCListenRepository(application, database, apis)
    val audioEngine: AudioEngineController = AudioEngineController(application, repository, preferences)
}

class DOCListenApp : Application() {
    lateinit var container: DOCListenContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = DOCListenContainer(this)
        appScope.launch {
            runCatching {
                val prefs = container.preferences.preferencesFlow.first()
                BackgroundSyncScheduler.schedule(
                    context = this@DOCListenApp,
                    interval = prefs.backgroundSyncInterval,
                    wifiOnly = prefs.wifiOnlyDownloads
                )
            }
        }
    }
}
