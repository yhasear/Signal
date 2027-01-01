package com.yasir.signal.data.remote

import android.util.Xml
import com.yasir.signal.data.local.FeedEntryEntity
import com.yasir.signal.data.local.FeedSourceEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class FeedParser {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val channelIdRegex = Regex("""(?:channelId|externalId|browseId)":"(UC[a-zA-Z0-9_-]{22})"""")

    private fun resolveYouTubeChannelId(handleOrId: String): String? {
        val clean = handleOrId.trim()
        if (clean.startsWith("UC") || clean.startsWith("UULF")) return clean

        val handle = if (clean.startsWith("@")) clean else "@$clean"
        val request = Request.Builder()
            .url("https://www.youtube.com/$handle")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            .header("Cookie", "CONSENT=YES+cb.20210328-17-p0.en+FX+471")
            .build()

        val html = runCatching {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        }.getOrNull() ?: return null

        return channelIdRegex.find(html)?.groupValues?.getOrNull(1)
    }

    private fun candidateUrls(source: FeedSourceEntity): List<String> {
        val raw = source.identifier.trim()
        return when (source.type) {
            "YOUTUBE" -> {
                val resolvedId = resolveYouTubeChannelId(raw) ?: return emptyList()
                val playlistId = when {
                    resolvedId.startsWith("UULF") -> resolvedId
                    resolvedId.startsWith("UC") -> "UULF" + resolvedId.removePrefix("UC")
                    else -> resolvedId
                }
                listOf("https://www.youtube.com/feeds/videos.xml?playlist_id=$playlistId")
            }
            "X_MENTOR" -> {
                val handle = raw.removePrefix("@").trim()
                listOf(
                    "https://xcancel.com/$handle/rss",
                    "https://nitter.poast.org/$handle/rss",
                    "https://fxtwitter.com/$handle/feed.xml"
                )
            }
            else -> listOf(raw)
        }
    }

    fun fetchAndParse(source: FeedSourceEntity): List<FeedEntryEntity> {
        for (url in candidateUrls(source)) {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "SignalAndroid/1.1 (Personal Command Center)")
                .build()

            val bodyText = runCatching {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) null else response.body?.string()
                }
            }.getOrNull()

            if (!bodyText.isNullOrBlank()) {
                val parsed = runCatching { parseXml(bodyText, source) }.getOrDefault(emptyList())
                if (parsed.isNotEmpty()) return parsed
            }
        }
        return emptyList()
    }

    private fun parseXml(xml: String, source: FeedSourceEntity): List<FeedEntryEntity> {
        val entries = mutableListOf<FeedEntryEntity>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideItem = false
        var title = ""
        var link = ""
        var description = ""
        var pubDate = ""
        var thumbnail: String? = null
        var videoId: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && entries.size < 10) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase()
                    when (tag) {
                        "item", "entry" -> {
                            insideItem = true
                            title = ""
                            link = ""
                            description = ""
                            pubDate = ""
                            thumbnail = null
                            videoId = null
                        }
                        "title" -> if (insideItem) title = safeNextText(parser)
                        "link" -> if (insideItem) {
                            val href = parser.getAttributeValue(null, "href")
                            link = if (!href.isNullOrBlank()) href else safeNextText(parser)
                        }
                        "description", "summary", "media:description", "content" -> {
                            if (insideItem && description.isBlank()) {
                                description = cleanHtml(safeNextText(parser))
                            }
                        }
                        "pubdate", "published", "updated" -> {
                            if (insideItem && pubDate.isBlank()) {
                                pubDate = safeNextText(parser)
                            }
                        }
                        "media:thumbnail", "media:content" -> {
                            if (insideItem && thumbnail == null) {
                                thumbnail = parser.getAttributeValue(null, "url")
                            }
                        }
                        "yt:videoid" -> {
                            if (insideItem) videoId = safeNextText(parser)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        insideItem = false
                        if (title.isNotBlank() && link.isNotBlank()) {
                            val resolvedThumb = thumbnail ?: videoId?.let {
                                "https://i.ytimg.com/vi/$it/hqdefault.jpg"
                            }
                            entries += FeedEntryEntity(
                                id = "${source.id}_${link.hashCode()}",
                                sourceId = source.id,
                                sourceName = source.name,
                                category = source.category,
                                headline = title.trim(),
                                preview = description.ifBlank { "Tap to open full update in Chrome." },
                                url = link.trim(),
                                thumbnailUrl = resolvedThumb,
                                publishedAt = parseTimestamp(pubDate)
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return entries
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return runCatching { parser.nextText() }.getOrDefault("")
    }

    private fun cleanHtml(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(180)
    }

    private fun parseTimestamp(dateStr: String): Long {
        if (dateStr.isBlank()) return System.currentTimeMillis()
        val formatters = listOf(
            DateTimeFormatter.RFC_1123_DATE_TIME,
            DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            DateTimeFormatter.ISO_ZONED_DATE_TIME
        )
        for (fmt in formatters) {
            runCatching {
                return ZonedDateTime.parse(dateStr.trim(), fmt).toInstant().toEpochMilli()
            }
        }
        return System.currentTimeMillis()
    }
}
