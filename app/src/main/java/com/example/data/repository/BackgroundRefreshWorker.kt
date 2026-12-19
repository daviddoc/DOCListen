package com.example.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.DOCListenDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.model.BackgroundSyncInterval
import com.example.data.remote.OpenAudioApis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class BackgroundRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        return@withContext runCatching {
            val prefs = PreferencesRepository(applicationContext).preferencesFlow.first()
            val db = DOCListenDatabase.getInstance(applicationContext)
            val repo = DOCListenRepository(applicationContext, db, OpenAudioApis())
            repo.refreshAllPodcasts(wifiOnly = prefs.wifiOnlyDownloads)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}

object BackgroundSyncScheduler {
    private const val UNIQUE_WORK_NAME = "doclisten_periodic_podcast_sync"

    fun schedule(context: Context, interval: BackgroundSyncInterval, wifiOnly: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (interval == BackgroundSyncInterval.OFF || interval.hours <= 0L) {
            wm.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<BackgroundRefreshWorker>(
            interval.hours,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
