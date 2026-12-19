package com.example.data.repository

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.DOCListenDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class AudioDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val mediaId = inputData.getString(KEY_MEDIA_ID) ?: return@withContext Result.failure()
        val audioUrl = inputData.getString(KEY_AUDIO_URL) ?: return@withContext Result.failure()
        val targetType = inputData.getString(KEY_TARGET_TYPE) ?: TYPE_EPISODE

        val db = DOCListenDatabase.getInstance(applicationContext)
        val downloadsDir = File(applicationContext.filesDir, "offline_audio").apply { mkdirs() }
        val safeName = mediaId.hashCode().toUInt().toString(16) + ".audio"
        val outFile = File(downloadsDir, safeName)

        try {
            if (targetType == TYPE_EPISODE) {
                db.episodeDao().updateDownload(mediaId, "DOWNLOADING", 0, null)
            } else {
                db.audiobookDao().updateChapterDownload(mediaId, "DOWNLOADING", null)
            }

            val client = OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()

            val req = Request.Builder()
                .url(audioUrl)
                .header("User-Agent", "DOCListen/1.0 (Android; FOSS Audio App)")
                .build()

            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) {
                    markFailed(db, targetType, mediaId)
                    return@withContext Result.retry()
                }
                val body = response.body ?: run {
                    markFailed(db, targetType, mediaId)
                    return@withContext Result.failure()
                }
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0 && targetType == TYPE_EPISODE) {
                                val pct = ((downloaded * 100) / totalBytes).toInt().coerceIn(0, 99)
                                if (pct >= lastPct + 5) {
                                    lastPct = pct
                                    db.episodeDao().updateDownload(mediaId, "DOWNLOADING", pct, null)
                                }
                            }
                        }
                    }
                }
            }

            if (targetType == TYPE_EPISODE) {
                db.episodeDao().updateDownload(mediaId, "COMPLETED", 100, outFile.absolutePath)
            } else {
                db.audiobookDao().updateChapterDownload(mediaId, "COMPLETED", outFile.absolutePath)
            }
            Result.success()
        } catch (_: Throwable) {
            if (outFile.exists()) outFile.delete()
            markFailed(db, targetType, mediaId)
            Result.failure()
        }
    }

    private suspend fun markFailed(db: DOCListenDatabase, targetType: String, mediaId: String) {
        if (targetType == TYPE_EPISODE) {
            db.episodeDao().updateDownload(mediaId, "FAILED", 0, null)
        } else {
            db.audiobookDao().updateChapterDownload(mediaId, "FAILED", null)
        }
    }

    companion object {
        const val KEY_MEDIA_ID = "media_id"
        const val KEY_AUDIO_URL = "audio_url"
        const val KEY_TARGET_TYPE = "target_type"
        const val TYPE_EPISODE = "EPISODE"
        const val TYPE_CHAPTER = "CHAPTER"
    }
}
