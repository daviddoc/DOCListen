package com.example

import android.app.Application
import com.example.data.local.DOCListenDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.OpenAudioApis
import com.example.data.repository.DOCListenRepository
import com.example.player.AudioEngineController

class DOCListenContainer(application: Application) {
    val database: DOCListenDatabase = DOCListenDatabase.getInstance(application)
    val preferences: PreferencesRepository = PreferencesRepository(application)
    val apis: OpenAudioApis = OpenAudioApis()
    val repository: DOCListenRepository = DOCListenRepository(application, database, apis)
    val audioEngine: AudioEngineController = AudioEngineController(application, repository, preferences)
}

class DOCListenApp : Application() {
    lateinit var container: DOCListenContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DOCListenContainer(this)
    }
}
