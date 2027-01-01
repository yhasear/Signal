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
    private val ytVideoIdRegex = Regex("""(?:v=|youtu\.be/|shorts/)([a-zA-Z0-9_-]{11})""")
    private val urlRegex = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)
    private val promoKeywords = listOf(
        "subscribe", "discord", "telegram", "instagram", "twitter", "tiktok",
        "follow me", "link in bio", "sponsor", "discount", "promo code",
        "use code", "join my", "mentorship", "course", "business inquiries",
        "not financial advice", "disclaimer", "sign up", "free trial"
    )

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
        return when (source.type.uppercase()) {
            "YOUTUBE" -> {
                val resolvedId = resolveYouTubeChannelId(raw) ?: return emptyList()
                val playlistId = when {
                    resolvedId.startsWith("UULF") -> resolvedId
                    resolvedId.startsWith("UC") -> "UULF" + resolvedId.removePrefix("UC")
                    else -> resolvedId
                }
                listOf("https://www.youtube.com/feeds/videos.xml?playlist_id=$playlistId")
            }
            "X", "X_MENTOR" -> {
                val handle = raw.removePrefix("@").trim()
                listOf(
                    "https://xcancel.com/$handle/rss",
                    "https://nitter.poast.org/$handle/rss",
                    "https://nitter.privacydev.net/$handle/rss"
                )
            }
            else -> listOf(raw)
        }
    }

    fun fetchAndParse(source: FeedSourceEntity): List<FeedEntryEntity> {
        for (url in candidateUrls(source)) {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) SignalApp/1.2")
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
                        "description", "summary", "media:description", "content", "content:encoded" -> {
                            if (insideItem) {
                                val text = cleanHtml(safeNextText(parser))
                                if (text.length > description.length) {
                                    description = text
                                }
                            }
                        }
                        "pubdate", "published", "updated" -> {
                            if (insideItem && pubDate.isBlank()) {
                                pubDate = safeNextText(parser)
                            }
                        }
                        "media:thumbnail", "media:content", "enclosure" -> {
                            if (insideItem && thumbnail == null) {
                                val url = parser.getAttributeValue(null, "url")
                                if (!url.isNullOrBlank()) thumbnail = url
                            }
                        }
                        "yt:videoid" -> {
                            if (insideItem) videoId = safeNextText(parser).trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        insideItem = false
                        if (title.isNotBlank() && link.isNotBlank()) {
                            val extractedYtId = videoId?.takeIf { it.isNotBlank() }
                                ?: ytVideoIdRegex.find(link)?.groupValues?.getOrNull(1)

                            val isYouTube = source.type.equals("YOUTUBE", ignoreCase = true) || extractedYtId != null
                            val resolvedThumb = when {
                                extractedYtId != null -> "https://i.ytimg.com/vi/$extractedYtId/mqdefault.jpg"
                                !thumbnail.isNullOrBlank() -> thumbnail
                                else -> null
                            }

                            val finalPreview = if (isYouTube) {
                                cleanVideoDescription(description)
                            } else {
                                description
                            }

                            entries += FeedEntryEntity(
                                id = "${source.id}_${link.hashCode()}",
                                sourceId = source.id,
                                sourceName = source.name,
                                category = source.category,
                                headline = cleanHtml(title),
                                preview = finalPreview,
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

    private fun cleanVideoDescription(raw: String): String {
        if (raw.isBlank()) return ""
        val keptLines = raw.lines()
            .map { line -> urlRegex.replace(line, "").trim() }
            .filter { line ->
                if (line.length < 18) return@filter false
                val lower = line.lowercase()
                if (promoKeywords.any { lower.contains(it) }) return@filter false
                if (line.startsWith("#") || line.startsWith("@")) return@filter false
                if (Regex("""^\d{1,2}:\d{2}""").containsMatchIn(line)) return@filter false
                true
            }
        val joined = keptLines.joinToString("\n").trim()
        return if (joined.length < 24) "" else joined.take(2000)
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return runCatching { parser.nextText() }.getOrDefault("")
    }

    private fun cleanHtml(raw: String): String {
        return raw
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n\n")
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
            .take(4000)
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
