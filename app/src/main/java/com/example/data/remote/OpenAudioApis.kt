package com.example.data.remote

import com.example.data.local.AudiobookChapterEntity
import com.example.data.model.AppUpdateInfo
import com.example.data.model.AudiobookCatalogSource
import com.example.data.model.AudiobookSource
import com.example.data.model.LibriVoxBookPreview
import com.example.data.model.PodcastDirectorySource
import com.example.data.model.PodcastSearchResult
import com.example.data.model.RadioStationPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

class OpenAudioApis {

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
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

    // ==================== RADIO BROWSER ====================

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

    // ==================== OPEN PODCAST DIRECTORIES ====================

    suspend fun searchPodcasts(
        query: String,
        source: PodcastDirectorySource = PodcastDirectorySource.FYYD,
        limit: Int = 30
    ): List<PodcastSearchResult> = when (source) {
        PodcastDirectorySource.FYYD -> searchFyydPodcasts(query, limit)
        PodcastDirectorySource.GPODDER -> searchGPodderPodcasts(query, limit)
        PodcastDirectorySource.APPLE -> searchApplePodcasts(query, limit)
    }

    private suspend fun searchFyydPodcasts(query: String, limit: Int): List<PodcastSearchResult> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            val url = if (q.isBlank()) {
                "https://api.fyyd.de/0.2/feature/podcast/hot?count=$limit"
            } else {
                "https://api.fyyd.de/0.2/search/podcast?title=${encode(q)}&count=$limit"
            }
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("fyyd HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@withContext emptyList()
                val root = JSONObject(body)
                val data = root.optJSONArray("data") ?: return@withContext emptyList()
                val out = ArrayList<PodcastSearchResult>(data.length())
                for (i in 0 until data.length()) {
                    val obj = data.optJSONObject(i) ?: continue
                    val feedUrl = obj.optString("xmlURL").ifBlank { obj.optString("xmlurl") }.trim()
                    val title = obj.optString("title").trim()
                    if (feedUrl.isBlank() || title.isBlank()) continue
                    val artwork = obj.optString("thumbImageURL")
                        .ifBlank { obj.optString("imgURL") }
                        .ifBlank { obj.optString("smallImageURL") }
                        .trim()
                    out.add(
                        PodcastSearchResult(
                            feedUrl = feedUrl,
                            title = title,
                            author = obj.optString("author").ifBlank { obj.optString("language").uppercase(Locale.ROOT) }.trim(),
                            artworkUrl = artwork,
                            genre = "fyyd",
                            trackCount = obj.optInt("episode_count", 0),
                            source = PodcastDirectorySource.FYYD
                        )
                    )
                }
                out
            }
        }

    private suspend fun searchGPodderPodcasts(query: String, limit: Int): List<PodcastSearchResult> =
        withContext(Dispatchers.IO) {
            val q = query.trim()
            val url = if (q.isBlank()) {
                "https://gpodder.net/toplist/$limit.json"
            } else {
                "https://gpodder.net/search.json?q=${encode(q)}"
            }
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("gPodder HTTP ${resp.code}")
                val body = resp.body?.string().orEmpty()
                if (body.isBlank() || !body.trimStart().startsWith("[")) return@withContext emptyList()
                val arr = JSONArray(body)
                val out = ArrayList<PodcastSearchResult>(minOf(arr.length(), limit))
                for (i in 0 until minOf(arr.length(), limit)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val feedUrl = obj.optString("url").trim()
                    val title = obj.optString("title").trim()
                    if (feedUrl.isBlank() || title.isBlank()) continue
                    val artwork = obj.optString("scaled_logo_url")
                        .ifBlank { obj.optString("logo_url") }
                        .trim()
                    val subs = obj.optInt("subscribers", 0)
                    out.add(
                        PodcastSearchResult(
                            feedUrl = feedUrl,
                            title = title,
                            author = obj.optString("author")
                                .ifBlank { if (subs > 0) "$subs suscriptores en gPodder" else "gPodder.net" }
                                .trim(),
                            artworkUrl = artwork,
                            genre = "gPodder",
                            trackCount = subs,
                            source = PodcastDirectorySource.GPODDER
                        )
                    )
                }
                out
            }
        }

    private suspend fun searchApplePodcasts(query: String, limit: Int): List<PodcastSearchResult> =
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
                            trackCount = obj.optInt("trackCount", 0),
                            source = PodcastDirectorySource.APPLE
                        )
                    )
                }
                out
            }
        }

    // ==================== OPEN PUBLIC AUDIOBOOK CATALOGS ====================

    suspend fun fetchPublicAudiobooks(
        query: String = "",
        source: AudiobookCatalogSource = AudiobookCatalogSource.LIBRIVOX,
        offset: Int = 0,
        limit: Int = 25
    ): List<LibriVoxBookPreview> = when (source) {
        AudiobookCatalogSource.LIBRIVOX -> fetchLibriVoxBooks(query, offset, limit)
        AudiobookCatalogSource.ARCHIVE_ES -> fetchInternetArchiveAudiobooks(
            query = query,
            baseFilter = "(collection:librivoxaudio OR collection:audio_bookspoetry) AND (language:Spanish OR language:spa OR language:Español)",
            defaultLanguage = "Español",
            limit = limit
        )
        AudiobookCatalogSource.ARCHIVE_BOOKS -> fetchInternetArchiveAudiobooks(
            query = query,
            baseFilter = "collection:audio_bookspoetry",
            defaultLanguage = "Archive",
            limit = limit
        )
        AudiobookCatalogSource.ARCHIVE_SPOKEN -> fetchInternetArchiveAudiobooks(
            query = query,
            baseFilter = "collection:(opensource_audio OR oldtimeradio) AND mediatype:audio",
            defaultLanguage = "Audio libre",
            limit = limit
        )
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
                        numSections = obj.optString("num_sections").toIntOrNull() ?: 0,
                        source = AudiobookSource.LIBRIVOX
                    )
                )
            }
            return out
        }
    }

    private suspend fun fetchInternetArchiveAudiobooks(
        query: String,
        baseFilter: String,
        defaultLanguage: String,
        limit: Int
    ): List<LibriVoxBookPreview> = withContext(Dispatchers.IO) {
        val qTrim = query.trim().replace("\"", "")
        val luceneQuery = if (qTrim.isBlank()) {
            baseFilter
        } else {
            "$baseFilter AND (title:($qTrim) OR creator:($qTrim) OR subject:($qTrim))"
        }
        val url = "https://archive.org/advancedsearch.php" +
            "?q=${encode(luceneQuery)}" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=description&fl[]=language&fl[]=runtime" +
            "&sort[]=downloads+desc&rows=$limit&page=1&output=json"
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Internet Archive HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) return@withContext emptyList()
            val root = JSONObject(body)
            val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return@withContext emptyList()
            val out = ArrayList<LibriVoxBookPreview>(docs.length())
            for (i in 0 until docs.length()) {
                val obj = docs.optJSONObject(i) ?: continue
                val identifier = obj.optString("identifier").trim()
                val title = readStringOrArrayFirst(obj, "title").trim()
                if (identifier.isBlank() || title.isBlank()) continue
                val creator = readStringOrArrayFirst(obj, "creator").trim().ifBlank { "Dominio público" }
                val desc = stripHtmlSimple(readStringOrArrayFirst(obj, "description"))
                val lang = readStringOrArrayFirst(obj, "language").trim().ifBlank { defaultLanguage }
                val runtime = readStringOrArrayFirst(obj, "runtime").trim()
                out.add(
                    LibriVoxBookPreview(
                        id = "archive_$identifier",
                        title = title,
                        author = creator,
                        description = desc,
                        language = lang,
                        totalTime = runtime,
                        totalTimeSecs = 0L,
                        rssUrl = "https://archive.org/metadata/$identifier",
                        archiveUrl = "https://archive.org/details/$identifier",
                        numSections = 0,
                        source = AudiobookSource.INTERNET_ARCHIVE,
                        archiveIdentifier = identifier,
                        artworkUrl = "https://archive.org/services/img/$identifier"
                    )
                )
            }
            out
        }
    }

    /**
     * Fetches playable audio chapters (MP3/OGG/M4B) for any Internet Archive item via its Metadata API.
     */
    suspend fun fetchInternetArchiveChapters(
        bookId: String,
        identifier: String
    ): Pair<String, List<AudiobookChapterEntity>> = withContext(Dispatchers.IO) {
        val url = "https://archive.org/metadata/${encode(identifier)}"
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Archive.org HTTP ${resp.code}")
            val root = JSONObject(resp.body?.string().orEmpty())
            val files = root.optJSONArray("files") ?: return@withContext Pair("", emptyList())
            val rawAudio = mutableListOf<JSONObject>()
            val preferredFormats = setOf("vbr mp3", "128kbps mp3", "64kbps mp3", "mp3", "ogg vorbis", "m4b")

            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name").trim()
                val format = f.optString("format").trim().lowercase(Locale.ROOT)
                if (name.isBlank()) continue
                val lowerName = name.lowercase(Locale.ROOT)
                val isAudioExt = lowerName.endsWith(".mp3") || lowerName.endsWith(".ogg") || lowerName.endsWith(".m4b")
                if (!isAudioExt) continue
                // Skip preview/64kb duplicates when higher quality VBR MP3 exists
                if (format in preferredFormats || isAudioExt) {
                    rawAudio.add(f)
                }
            }

            // Prefer VBR MP3 / 128kbps MP3 over 64kbps duplicates if both exist
            val vbrOr128 = rawAudio.filter {
                val fmt = it.optString("format").lowercase(Locale.ROOT)
                fmt.contains("vbr mp3") || fmt.contains("128kbps") || it.optString("name").lowercase(Locale.ROOT).endsWith(".m4b")
            }
            val chosen = (if (vbrOr128.isNotEmpty()) vbrOr128 else rawAudio)
                .distinctBy { it.optString("name").substringBeforeLast('_').lowercase(Locale.ROOT) + "|" + it.optString("track") }
                .sortedWith(
                    compareBy<JSONObject> {
                        it.optString("track").substringBefore('/').toIntOrNull() ?: Int.MAX_VALUE
                    }.thenBy { it.optString("name").lowercase(Locale.ROOT) }
                )

            val chapters = chosen.mapIndexed { idx, f ->
                val name = f.optString("name").trim()
                val title = f.optString("title").trim()
                    .ifBlank { name.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ') }
                val lengthSec = f.optString("length").trim().toDoubleOrNull()
                    ?: parseClockToSeconds(f.optString("length").trim())
                val encodedPath = name.split("/").joinToString("/") { segment ->
                    URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
                }
                AudiobookChapterEntity(
                    chapterId = "${bookId}_ch_$idx",
                    audiobookId = bookId,
                    chapterIndex = idx,
                    title = title.ifBlank { "Capítulo ${idx + 1}" },
                    audioUri = "https://archive.org/download/$identifier/$encodedPath",
                    durationMs = (lengthSec * 1000.0).toLong().coerceAtLeast(0L)
                )
            }
            Pair("https://archive.org/services/img/$identifier", chapters)
        }
    }

    suspend fun fetchRawText(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
    }

    // ==================== GITHUB ROLLING RELEASE CHECKER ====================

    suspend fun checkLatestGitHubRelease(
        owner: String = "daviddoc",
        repo: String = "DOCListen",
        currentVersionCode: Int
    ): AppUpdateInfo = withContext(Dispatchers.IO) {
        val tagUrl = "https://api.github.com/repos/$owner/$repo/releases/tags/latest"
        val latestUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"

        fun fetchReleaseJson(url: String): Pair<Int, String> {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                return resp.code to resp.body?.string().orEmpty()
            }
        }

        var (code, body) = fetchReleaseJson(tagUrl)
        if (code == 404) {
            val fallback = fetchReleaseJson(latestUrl)
            code = fallback.first
            body = fallback.second
        }

        when {
            code == 404 -> throw IllegalStateException(
                "Aún no hay ninguna Release publicada en GitHub (o el repositorio es privado)."
            )
            code !in 200..299 -> throw IllegalStateException("GitHub respondió HTTP $code.")
            body.isBlank() -> throw IllegalStateException("Respuesta vacía de GitHub.")
        }

        val root = JSONObject(body)
        val releaseTitle = root.optString("name").trim().ifBlank { "Última compilación" }
        val releaseBody = root.optString("body").orEmpty()
        val releasePageUrl = root.optString("html_url").trim()
            .ifBlank { "https://github.com/$owner/$repo/releases/tag/latest" }

        val versionCodeFromBody = Regex("VERSION_CODE\\s*:\\s*(\\d+)", RegexOption.IGNORE_CASE)
            .find(releaseBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val versionCodeFromTitle = Regex("Build\\s*#?(\\d+)", RegexOption.IGNORE_CASE)
            .find(releaseTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val latestVersionCode = versionCodeFromBody ?: versionCodeFromTitle ?: 0

        val versionNameFromBody = Regex("VERSION_NAME\\s*:\\s*([^\\s]+)", RegexOption.IGNORE_CASE)
            .find(releaseBody)?.groupValues?.getOrNull(1)?.trim()
        val versionNameFromTitle = Regex("v(\\d+(?:\\.\\d+)*)", RegexOption.IGNORE_CASE)
            .find(releaseTitle)?.groupValues?.getOrNull(1)?.trim()
        val latestVersionName = versionNameFromBody
            ?: versionNameFromTitle
            ?: root.optString("tag_name").trim().ifBlank { "latest" }

        val assets = root.optJSONArray("assets")
        var apkDownloadUrl = ""
        var assetUpdatedAt = ""
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name").lowercase(Locale.ROOT)
                if (assetName.endsWith(".apk")) {
                    apkDownloadUrl = asset.optString("browser_download_url").trim()
                    assetUpdatedAt = asset.optString("updated_at").trim()
                    break
                }
            }
        }
        if (apkDownloadUrl.isBlank()) {
            apkDownloadUrl = "https://github.com/$owner/$repo/releases/download/latest/DOCListen-latest.apk"
        }

        val buildTimeFromBody = Regex("BUILD_TIME\\s*:\\s*(.+)", RegexOption.IGNORE_CASE)
            .find(releaseBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val publishedRaw = buildTimeFromBody
            .ifBlank { assetUpdatedAt }
            .ifBlank { root.optString("published_at").trim() }
            .replace("T", " ")
            .replace("Z", " UTC")

        AppUpdateInfo(
            latestVersionCode = latestVersionCode,
            latestVersionName = latestVersionName,
            releaseTitle = releaseTitle,
            publishedAt = publishedRaw,
            apkDownloadUrl = apkDownloadUrl,
            releasePageUrl = releasePageUrl,
            isUpdateAvailable = latestVersionCode > currentVersionCode
        )
    }

    private fun readStringOrArrayFirst(obj: JSONObject, key: String): String {
        val raw = obj.opt(key) ?: return ""
        return when (raw) {
            is String -> raw
            is JSONArray -> raw.optString(0, "")
            else -> raw.toString()
        }
    }

    private fun parseClockToSeconds(raw: String): Double {
        if (raw.isBlank()) return 0.0
        val parts = raw.split(":").mapNotNull { it.trim().toDoubleOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 0.0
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
