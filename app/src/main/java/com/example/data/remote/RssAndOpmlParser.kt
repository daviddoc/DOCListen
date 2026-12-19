package com.example.data.remote

import android.util.Xml
import androidx.core.text.HtmlCompat
import com.example.data.local.AudiobookChapterEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.PodcastEntity
import com.example.data.model.ChapterItem
import com.example.data.model.TranscriptCue
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale

data class ParsedPodcastFeed(
    val podcast: PodcastEntity,
    val episodes: List<EpisodeEntity>
)

data class OpmlFeedEntry(
    val title: String,
    val feedUrl: String
)

object RssAndOpmlParser {

    fun parsePodcastRss(feedUrl: String, xmlContent: String): ParsedPodcastFeed {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlContent.trimStart('\uFEFF')))

        var channelTitle = ""
        var channelAuthor = ""
        var channelDesc = ""
        var channelArtwork = ""
        var channelLink = ""

        val episodes = mutableListOf<EpisodeEntity>()
        var insideItem = false
        var insideImage = false

        var itemGuid = ""
        var itemTitle = ""
        var itemDesc = ""
        var itemContentEncoded = ""
        var itemAudioUrl = ""
        var itemArtwork = ""
        var itemPubDate = 0L
        var itemDurationMs = 0L
        var itemChaptersUrl: String? = null
        var itemTranscriptUrl: String? = null
        val itemPscChapters = mutableListOf<ChapterItem>()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase(Locale.ROOT)
                    when {
                        tag == "item" || tag == "entry" -> {
                            insideItem = true
                            itemGuid = ""
                            itemTitle = ""
                            itemDesc = ""
                            itemContentEncoded = ""
                            itemAudioUrl = ""
                            itemArtwork = ""
                            itemPubDate = 0L
                            itemDurationMs = 0L
                            itemChaptersUrl = null
                            itemTranscriptUrl = null
                            itemPscChapters.clear()
                        }
                        tag == "image" && !insideItem -> insideImage = true
                        insideItem -> {
                            when (tag) {
                                "title" -> itemTitle = safeNextText(parser).trim()
                                "guid", "id" -> itemGuid = safeNextText(parser).trim()
                                "description", "summary" -> itemDesc = safeNextText(parser).trim()
                                "content:encoded" -> itemContentEncoded = safeNextText(parser).trim()
                                "pubdate", "published", "updated" -> itemPubDate = parseRssDate(safeNextText(parser))
                                "itunes:duration", "duration" -> itemDurationMs = parseDurationMs(safeNextText(parser))
                                "enclosure" -> {
                                    val url = parser.getAttributeValue(null, "url").orEmpty().trim()
                                    val type = parser.getAttributeValue(null, "type").orEmpty().lowercase(Locale.ROOT)
                                    if (url.isNotBlank() && (type.isBlank() || type.contains("audio") || type.contains("mpeg") || type.contains("mp4") || type.contains("ogg") || type.contains("octet-stream"))) {
                                        itemAudioUrl = url
                                    }
                                }
                                "link" -> {
                                    val rel = parser.getAttributeValue(null, "rel").orEmpty().lowercase(Locale.ROOT)
                                    val href = parser.getAttributeValue(null, "href").orEmpty().trim()
                                    val type = parser.getAttributeValue(null, "type").orEmpty().lowercase(Locale.ROOT)
                                    if (itemAudioUrl.isBlank() && rel == "enclosure" && href.isNotBlank() && (type.isBlank() || type.contains("audio") || type.contains("mpeg"))) {
                                        itemAudioUrl = href
                                    }
                                }
                                "itunes:image" -> {
                                    val href = parser.getAttributeValue(null, "href").orEmpty().trim()
                                    if (href.isNotBlank()) itemArtwork = href
                                }
                                "podcast:chapters" -> {
                                    val url = parser.getAttributeValue(null, "url").orEmpty().trim()
                                    if (url.isNotBlank()) itemChaptersUrl = url
                                }
                                "podcast:transcript" -> {
                                    val url = parser.getAttributeValue(null, "url").orEmpty().trim()
                                    val type = parser.getAttributeValue(null, "type").orEmpty().lowercase(Locale.ROOT)
                                    if (url.isNotBlank() && (itemTranscriptUrl == null || type.contains("vtt") || type.contains("srt") || type.contains("json"))) {
                                        itemTranscriptUrl = url
                                    }
                                }
                                "psc:chapter" -> {
                                    val startStr = parser.getAttributeValue(null, "start").orEmpty()
                                    val title = parser.getAttributeValue(null, "title").orEmpty().trim()
                                    val img = parser.getAttributeValue(null, "image")?.trim()
                                    if (title.isNotBlank()) {
                                        itemPscChapters.add(
                                            ChapterItem(
                                                index = itemPscChapters.size,
                                                title = title,
                                                startMs = parseDurationMs(startStr),
                                                imageUrl = img
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        !insideItem -> {
                            when (tag) {
                                "title" -> if (!insideImage && channelTitle.isBlank()) channelTitle = safeNextText(parser).trim()
                                "itunes:author", "author", "dc:creator" -> if (channelAuthor.isBlank()) channelAuthor = safeNextText(parser).trim()
                                "description", "itunes:summary", "subtitle" -> if (channelDesc.isBlank()) channelDesc = safeNextText(parser).trim()
                                "link" -> if (!insideImage && channelLink.isBlank()) channelLink = safeNextText(parser).trim()
                                "url" -> if (insideImage && channelArtwork.isBlank()) channelArtwork = safeNextText(parser).trim()
                                "itunes:image" -> {
                                    val href = parser.getAttributeValue(null, "href").orEmpty().trim()
                                    if (href.isNotBlank()) channelArtwork = href
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase(Locale.ROOT)
                    if (tag == "image") insideImage = false
                    if ((tag == "item" || tag == "entry") && insideItem) {
                        insideItem = false
                        if (itemAudioUrl.isNotBlank() && itemTitle.isNotBlank()) {
                            val resolvedGuid = itemGuid.ifBlank { "$feedUrl::$itemAudioUrl" }
                            val notes = itemContentEncoded.ifBlank { itemDesc }
                            episodes.add(
                                EpisodeEntity(
                                    guid = resolvedGuid,
                                    podcastFeedUrl = feedUrl,
                                    podcastTitle = channelTitle.ifBlank { "Podcast" },
                                    title = itemTitle,
                                    descriptionHtml = notes,
                                    audioUrl = itemAudioUrl,
                                    artworkUrl = itemArtwork.ifBlank { channelArtwork },
                                    publishedAt = itemPubDate,
                                    durationMs = itemDurationMs,
                                    chaptersUrl = itemChaptersUrl,
                                    embeddedChaptersJson = encodeChaptersJson(itemPscChapters),
                                    transcriptUrl = itemTranscriptUrl
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        val podcast = PodcastEntity(
            feedUrl = feedUrl,
            title = channelTitle.ifBlank { feedUrl },
            author = channelAuthor,
            description = stripHtml(channelDesc),
            artworkUrl = channelArtwork,
            websiteUrl = channelLink
        )
        return ParsedPodcastFeed(podcast = podcast, episodes = episodes)
    }

    fun parseLibriVoxRssChapters(bookId: String, xmlContent: String): Pair<String, List<AudiobookChapterEntity>> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlContent.trimStart('\uFEFF')))

        var artwork = ""
        val chapters = mutableListOf<AudiobookChapterEntity>()
        var insideItem = false
        var title = ""
        var audioUrl = ""
        var durationMs = 0L

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase(Locale.ROOT)
                    when {
                        tag == "item" -> {
                            insideItem = true
                            title = ""
                            audioUrl = ""
                            durationMs = 0L
                        }
                        !insideItem && tag == "itunes:image" -> {
                            val href = parser.getAttributeValue(null, "href").orEmpty().trim()
                            if (href.isNotBlank()) artwork = href
                        }
                        insideItem -> when (tag) {
                            "title" -> title = safeNextText(parser).trim()
                            "itunes:duration" -> durationMs = parseDurationMs(safeNextText(parser))
                            "enclosure" -> {
                                val u = parser.getAttributeValue(null, "url").orEmpty().trim()
                                if (u.isNotBlank()) audioUrl = u
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && insideItem) {
                        insideItem = false
                        if (audioUrl.isNotBlank()) {
                            val idx = chapters.size
                            chapters.add(
                                AudiobookChapterEntity(
                                    chapterId = "${bookId}_ch_$idx",
                                    audiobookId = bookId,
                                    chapterIndex = idx,
                                    title = title.ifBlank { "Capítulo ${idx + 1}" },
                                    audioUri = audioUrl,
                                    durationMs = durationMs
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return artwork to chapters
    }

    fun parseOpml(xmlContent: String): List<OpmlFeedEntry> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlContent.trimStart('\uFEFF')))
        val feeds = mutableListOf<OpmlFeedEntry>()
        val seen = HashSet<String>()
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name.equals("outline", ignoreCase = true)) {
                val xmlUrl = parser.getAttributeValue(null, "xmlUrl")
                    ?: parser.getAttributeValue(null, "xmlurl")
                    ?: ""
                val title = parser.getAttributeValue(null, "text")
                    ?: parser.getAttributeValue(null, "title")
                    ?: xmlUrl
                if (xmlUrl.isNotBlank() && seen.add(xmlUrl.trim())) {
                    feeds.add(OpmlFeedEntry(title = title.trim(), feedUrl = xmlUrl.trim()))
                }
            }
            eventType = parser.next()
        }
        return feeds
    }

    fun generateOpml(podcasts: List<PodcastEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.appendLine("""<opml version="2.0">""")
        sb.appendLine("  <head><title>DOCListen Subscriptions</title></head>")
        sb.appendLine("  <body>")
        podcasts.forEach { p ->
            val safeTitle = escapeXml(p.title)
            val safeUrl = escapeXml(p.feedUrl)
            sb.appendLine("""    <outline type="rss" text="$safeTitle" title="$safeTitle" xmlUrl="$safeUrl" />""")
        }
        sb.appendLine("  </body>")
        sb.appendLine("</opml>")
        return sb.toString()
    }

    fun parseJsonChapters(json: String): List<ChapterItem> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = if (json.trimStart().startsWith("[")) {
                JSONArray(json)
            } else {
                JSONObject(json).optJSONArray("chapters") ?: JSONArray()
            }
            val list = mutableListOf<ChapterItem>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val startSec = obj.optDouble("startTime", obj.optDouble("startMs", 0.0) / 1000.0)
                val title = obj.optString("title").ifBlank { "Capítulo ${i + 1}" }
                list.add(
                    ChapterItem(
                        index = i,
                        title = title,
                        startMs = (startSec * 1000.0).toLong().coerceAtLeast(0L),
                        imageUrl = obj.optString("img").ifBlank { null }
                    )
                )
            }
            list.sortedBy { it.startMs }
        }.getOrDefault(emptyList())
    }

    fun encodeChaptersJson(chapters: List<ChapterItem>): String? {
        if (chapters.isEmpty()) return null
        val arr = JSONArray()
        chapters.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("startTime", c.startMs / 1000.0)
                    put("title", c.title)
                    if (!c.imageUrl.isNullOrBlank()) put("img", c.imageUrl)
                }
            )
        }
        return arr.toString()
    }

    fun parseTranscript(raw: String): List<TranscriptCue> {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return emptyList()
        // Podcasting 2.0 JSON transcript
        if (trimmed.startsWith("{")) {
            return runCatching {
                val root = JSONObject(trimmed)
                val segments = root.optJSONArray("segments") ?: return emptyList()
                val out = mutableListOf<TranscriptCue>()
                for (i in 0 until segments.length()) {
                    val seg = segments.optJSONObject(i) ?: continue
                    val startMs = (seg.optDouble("startTime", 0.0) * 1000.0).toLong()
                    val endMs = (seg.optDouble("endTime", 0.0) * 1000.0).toLong()
                    val body = seg.optString("body").trim()
                    if (body.isNotBlank()) {
                        out.add(
                            TranscriptCue(
                                startMs = startMs,
                                endMs = endMs.coerceAtLeast(startMs + 1000L),
                                text = body,
                                speaker = seg.optString("speaker").ifBlank { null }
                            )
                        )
                    }
                }
                out
            }.getOrDefault(emptyList())
        }
        // WebVTT / SRT transcript
        val cues = mutableListOf<TranscriptCue>()
        val blocks = trimmed.replace("\r\n", "\n").split(Regex("\n{2,}"))
        val timeRegex = Regex("""(\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}\s*-->\s*(\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}""")
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotBlank() }
            val timeLineIndex = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (timeLineIndex == -1) continue
            val times = lines[timeLineIndex].split("-->")
            if (times.size < 2) continue
            val startMs = parseDurationMs(times[0].trim().substringBefore(" "))
            val endMs = parseDurationMs(times[1].trim().substringBefore(" "))
            val text = lines.drop(timeLineIndex + 1).joinToString(" ").replace(Regex("<[^>]*>"), "").trim()
            if (text.isNotBlank()) {
                cues.add(TranscriptCue(startMs = startMs, endMs = endMs, text = text))
            }
        }
        if (cues.isNotEmpty()) return cues

        // Fallback: plain text or HTML transcript without timestamps
        val plain = stripHtml(trimmed)
        if (plain.isBlank()) return emptyList()
        return plain
            .split(Regex("\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(400)
            .map { para ->
                TranscriptCue(startMs = 0L, endMs = 0L, text = para)
            }
    }

    fun parseDurationMs(raw: String): Long {
        val clean = raw.trim().replace(",", ".")
        if (clean.isBlank()) return 0L
        clean.toDoubleOrNull()?.let { return (it * 1000.0).toLong().coerceAtLeast(0L) }
        val parts = clean.split(":")
        return when (parts.size) {
            3 -> {
                val h = parts[0].toLongOrNull() ?: 0L
                val m = parts[1].toLongOrNull() ?: 0L
                val s = parts[2].toDoubleOrNull() ?: 0.0
                ((h * 3600 + m * 60) * 1000L) + (s * 1000.0).toLong()
            }
            2 -> {
                val m = parts[0].toLongOrNull() ?: 0L
                val s = parts[1].toDoubleOrNull() ?: 0.0
                (m * 60 * 1000L) + (s * 1000.0).toLong()
            }
            else -> 0L
        }.coerceAtLeast(0L)
    }

    fun extractTimestampsFromNotes(text: String): List<Pair<String, Long>> {
        val regex = Regex("""\b(\d{1,2}:\d{2}(?::\d{2})?)\b""")
        val found = mutableListOf<Pair<String, Long>>()
        val seen = HashSet<String>()
        regex.findAll(text).forEach { match ->
            val label = match.groupValues[1]
            if (seen.add(label)) {
                found.add(label to parseDurationMs(label))
            }
        }
        return found.take(20)
    }

    fun stripHtml(html: String): String {
        if (html.isBlank()) return ""
        val decoded = runCatching {
            HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        }.getOrElse {
            html.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n\n")
                .replace(Regex("<[^>]*>"), "")
        }
        return decoded
            .replace('\u00A0', ' ')
            .replace(Regex("[ \\t]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun parseRssDate(raw: String): Long {
        val clean = raw.trim()
        if (clean.isBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss z",
            "dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (pattern in formats) {
            runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(clean)?.time
            }.getOrNull()?.let { return it }
        }
        return System.currentTimeMillis()
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return runCatching {
            if (parser.next() == XmlPullParser.TEXT) {
                val res = parser.text.orEmpty()
                parser.nextTag()
                res
            } else {
                ""
            }
        }.getOrDefault("")
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("'", "&apos;")
}
