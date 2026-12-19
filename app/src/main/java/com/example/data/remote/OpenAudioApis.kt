package com.example.data.remote

import com.example.data.model.LibriVoxBookPreview
import com.example.data.model.PodcastSearchResult
import com.example.data.model.RadioStationPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class OpenAudioApis {

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", "DOCListen/1.0 (Android; FOSS Audio App)")
                .build()
            chain.proceed(req)
        }
        .build()

    private val radioMirrors = listOf(
        "https://de1.api.radio-browser.info",
        "https://fr1.api.radio-browser.info",
        "https://nl1.api.radio-browser.info",
        "https://at1.api.radio-browser.info"
    )

    suspend fun fetchTopRadioStations(limit: Int = 35): List<RadioStationPreview> =
        fetchRadioFromMirrors("/json/stations/topvote/$limit?hidebroken=true")

    suspend fun searchRadioStations(
        query: String = "",
        tag: String = "",
        countryCode: String = "",
        limit: Int = 40
    ): List<RadioStationPreview> {
        val params = buildList {
            if (query.isNotBlank()) add("name=${encode(query.trim())}")
            if (tag.isNotBlank()) add("tag=${encode(tag.trim())}")
            if (countryCode.isNotBlank()) add("countrycode=${encode(countryCode.trim())}")
            add("hidebroken=true")
            add("order=votes")
            add("reverse=true")
            add("limit=$limit")
        }.joinToString("&")
        return fetchRadioFromMirrors("/json/stations/search?$params")
    }

    suspend fun registerRadioClick(stationUuid: String) = withContext(Dispatchers.IO) {
        if (stationUuid.startsWith("custom_")) return@withContext
        runCatching {
            val req = Request.Builder()
                .url("${radioMirrors.first()}/json/url/$stationUuid")
                .build()
            httpClient.newCall(req).execute().close()
        }
    }

    private suspend fun fetchRadioFromMirrors(path: String): List<RadioStationPreview> =
        withContext(Dispatchers.IO) {
            var lastError: Throwable? = null
            for (mirror in radioMirrors) {
                try {
                    val req = Request.Builder().url("$mirror$path").build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) continue
                        val body = resp.body?.string().orEmpty()
                        return@withContext parseRadioStations(body)
                    }
                } catch (e: Throwable) {
                    lastError = e
                }
            }
            if (lastError != null) throw lastError
            emptyList()
        }

    private fun parseRadioStations(json: String): List<RadioStationPreview> {
        if (json.isBlank()) return emptyList()
        val array = JSONArray(json)
        val out = ArrayList<RadioStationPreview>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val stream = obj.optString("url_resolved").ifBlank { obj.optString("url") }.trim()
            val name = obj.optString("name").trim()
            if (stream.isBlank() || name.isBlank()) continue
            out.add(
                RadioStationPreview(
                    stationUuid = obj.optString("stationuuid").ifBlank { stream.hashCode().toString() },
                    name = name,
                    streamUrl = stream,
                    country = obj.optString("country").trim(),
                    language = obj.optString("language").trim(),
                    tags = obj.optString("tags").trim(),
                    faviconUrl = obj.optString("favicon").trim(),
                    bitrate = obj.optInt("bitrate", 0),
                    codec = obj.optString("codec").trim(),
                    votes = obj.optInt("votes", 0)
                )
            )
        }
        return out
    }

    suspend fun searchPodcasts(query: String, limit: Int = 30): List<PodcastSearchResult> =
        withContext(Dispatchers.IO) {
            val term = query.trim().ifBlank { "podcast español" }
            val url = "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=$limit&term=${encode(term)}"
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val root = JSONObject(resp.body?.string().orEmpty())
                val results = root.optJSONArray("results") ?: return@withContext emptyList()
                val out = ArrayList<PodcastSearchResult>(results.length())
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val feedUrl = obj.optString("feedUrl").trim()
                    val title = obj.optString("collectionName").trim()
                    if (feedUrl.isBlank() || title.isBlank()) continue
                    out.add(
                        PodcastSearchResult(
                            feedUrl = feedUrl,
                            title = title,
                            author = obj.optString("artistName").trim(),
                            artworkUrl = obj.optString("artworkUrl600").ifBlank { obj.optString("artworkUrl100") },
                            genre = obj.optString("primaryGenreName").trim(),
                            trackCount = obj.optInt("trackCount", 0)
                        )
                    )
                }
                out
            }
        }

    suspend fun fetchLibriVoxBooks(
        query: String = "",
        offset: Int = 0,
        limit: Int = 25
    ): List<LibriVoxBookPreview> = withContext(Dispatchers.IO) {
        val url = if (query.isBlank()) {
            "https://librivox.org/api/feed/audiobooks/?format=json&limit=$limit&offset=$offset"
        } else {
            "https://librivox.org/api/feed/audiobooks/?title=^${encode(query.trim())}&format=json&limit=$limit&offset=$offset"
        }
        val primary = runCatching { executeLibriVoxQuery(url) }.getOrDefault(emptyList())
        if (primary.isNotEmpty() || query.isBlank()) return@withContext primary
        // Fallback: search by author if title prefix search returned empty
        val authorUrl = "https://librivox.org/api/feed/audiobooks/author/${encode(query.trim())}?format=json&limit=$limit"
        runCatching { executeLibriVoxQuery(authorUrl) }.getOrDefault(emptyList())
    }

    private fun executeLibriVoxQuery(url: String): List<LibriVoxBookPreview> {
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            if (body.isBlank() || !body.trimStart().startsWith("{")) return emptyList()
            val root = JSONObject(body)
            val books = root.optJSONArray("books") ?: return emptyList()
            val out = ArrayList<LibriVoxBookPreview>(books.length())
            for (i in 0 until books.length()) {
                val obj = books.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                val rssUrl = obj.optString("url_rss").trim()
                if (id.isBlank() || title.isBlank() || rssUrl.isBlank()) continue
                val authorsArray = obj.optJSONArray("authors")
                val authorName = buildString {
                    if (authorsArray != null && authorsArray.length() > 0) {
                        val a = authorsArray.optJSONObject(0)
                        if (a != null) {
                            append(a.optString("first_name").trim())
                            if (isNotEmpty()) append(" ")
                            append(a.optString("last_name").trim())
                        }
                    }
                }.trim().ifBlank { "Autor desconocido" }

                out.add(
                    LibriVoxBookPreview(
                        id = "librivox_$id",
                        title = title,
                        author = authorName,
                        description = stripHtmlSimple(obj.optString("description")),
                        language = obj.optString("language").trim(),
                        totalTime = obj.optString("totaltime").trim(),
                        totalTimeSecs = obj.optLong("totaltimesecs", 0L),
                        rssUrl = rssUrl,
                        archiveUrl = obj.optString("url_iarchive").trim(),
                        numSections = obj.optString("num_sections").toIntOrNull() ?: 0
                    )
                )
            }
            return out
        }
    }

    suspend fun fetchRawText(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun stripHtmlSimple(html: String): String =
        html.replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
}
