package com.yasir.signal.data.remote

import android.util.Log
import android.util.Xml
import com.yasir.signal.data.local.FeedEntryEntity
import com.yasir.signal.data.local.FeedSourceEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class FeedFetchResult(
    val entries: List<FeedEntryEntity>,
    val httpCode: Int?,
    val error: String?
)

class FeedParser {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val channelIdRegex = Regex("""(?:channelId|externalId|browseId)":"(UC[a-zA-Z0-9_-]{22})"""")
    private val ytVideoIdRegex = Regex("""(?:v=|youtu\.be/|shorts/)([a-zA-Z0-9_-]{11})""")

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
                    "https://nitter.privacydev.net/$handle/rss",
                    "https://nitter.net/$handle/rss"
                )
            }
            else -> listOf(raw)
        }
    }

    fun fetchAndParse(source: FeedSourceEntity): FeedFetchResult {
        val urls = candidateUrls(source)
        if (urls.isEmpty()) {
            Log.w("SignalSync", "${source.name} [${source.type}] -> could not resolve URL")
            return FeedFetchResult(emptyList(), null, "Could not resolve handle")
        }

        var lastCode: Int? = null
        var lastError: String? = null

        for (url in urls) {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
                .build()

            val attempt = runCatching {
                client.newCall(request).execute().use { response ->
                    lastCode = response.code
                    if (!response.isSuccessful) {
                        lastError = "HTTP ${response.code}"
                        null
                    } else {
                        response.body?.string()
                    }
                }
            }.onFailure { ex ->
                lastError = ex.javaClass.simpleName
            }.getOrNull()

            if (!attempt.isNullOrBlank()) {
                val parsed = runCatching { parseXml(attempt, source) }.getOrDefault(emptyList())
                Log.d("SignalSync", "${source.name} [${source.type}] ($url) -> HTTP=$lastCode parsed=${parsed.size}")
                if (parsed.isNotEmpty()) {
                    return FeedFetchResult(parsed, lastCode, null)
                } else {
                    lastError = "Empty/unparseable RSS"
                }
            } else {
                Log.w("SignalSync", "${source.name} [${source.type}] ($url) -> HTTP=$lastCode err=$lastError")
            }
        }

        return FeedFetchResult(emptyList(), lastCode, lastError ?: "Failed")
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
                        "pubdate", "published", "updated", "dc:date" -> {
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

                            entries += FeedEntryEntity(
                                id = "${source.id}_${link.hashCode()}",
                                sourceId = source.id,
                                sourceName = source.name,
                                category = source.category,
                                headline = cleanHtml(title),
                                preview = if (isYouTube) "" else description,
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
        val clean = dateStr.trim()
        if (clean.isBlank()) return 0L

        val zonedFormatters = listOf(
            DateTimeFormatter.RFC_1123_DATE_TIME,
            DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            DateTimeFormatter.ISO_ZONED_DATE_TIME,
            DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern("EEE, d MMM yyyy HH:mm:ss z")
                .toFormatter(Locale.ENGLISH),
            DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern("EEE, d MMM yyyy HH:mm:ss Z")
                .toFormatter(Locale.ENGLISH),
            DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern("d MMM yyyy HH:mm:ss Z")
                .toFormatter(Locale.ENGLISH)
        )

        for (fmt in zonedFormatters) {
            runCatching {
                return ZonedDateTime.parse(clean, fmt).toInstant().toEpochMilli()
            }
        }

        runCatching { return Instant.parse(clean).toEpochMilli() }
        runCatching {
            return LocalDateTime.parse(clean, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                .toInstant(ZoneOffset.UTC).toEpochMilli()
        }
        runCatching {
            return LocalDate.parse(clean.take(10), DateTimeFormatter.ISO_LOCAL_DATE)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }

        return 0L // Undated items sort last
    }
}
