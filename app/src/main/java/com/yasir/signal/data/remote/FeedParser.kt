package com.yasir.signal.data.remote

import android.util.Log
import android.util.Xml
import com.yasir.signal.data.local.FeedEntryEntity
import com.yasir.signal.data.local.FeedSourceEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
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
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val channelIdRegex = Regex("""(?:channelId|externalId|browseId)":"(UC[a-zA-Z0-9_-]{22})"""")
    private val ytVideoIdRegex = Regex("""(?:v=|youtu\.be/|shorts/)([a-zA-Z0-9_-]{11})""")
    private val nextDataRegex = Regex("""<script id="__NEXT_DATA__" type="application/json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)

    private val browserUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private fun resolveYouTubeChannelId(handleOrId: String): String? {
        val clean = handleOrId.trim()
        if (clean.startsWith("UC") || clean.startsWith("UULF")) return clean

        val handle = if (clean.startsWith("@")) clean else "@$clean"
        val request = Request.Builder()
            .url("https://www.youtube.com/$handle")
            .header("User-Agent", browserUa)
            .header("Accept-Language", "en-US,en;q=0.9")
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
                val ucId = if (resolvedId.startsWith("UULF")) "UC" + resolvedId.removePrefix("UULF") else resolvedId
                val uulfId = if (ucId.startsWith("UC")) "UULF" + ucId.removePrefix("UC") else ucId
                // Try long-form UULF first, then fall back to standard channel feed
                listOf(
                    "https://www.youtube.com/feeds/videos.xml?playlist_id=$uulfId",
                    "https://www.youtube.com/feeds/videos.xml?channel_id=$ucId"
                )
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

    fun fetchAndParse(source: FeedSourceEntity): FeedFetchResult {
        // 1. For X handles, try X's official embed syndication endpoint first
        if (source.type.equals("X", ignoreCase = true) || source.type.equals("X_MENTOR", ignoreCase = true)) {
            val syndicationResult = fetchXFromSyndication(source)
            if (syndicationResult.entries.isNotEmpty()) {
                return syndicationResult
            }
        }

        // 2. Standard RSS / Atom / YouTube / X mirror fallback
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
                .header("User-Agent", browserUa)
                .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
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

    private fun fetchXFromSyndication(source: FeedSourceEntity): FeedFetchResult {
        val handle = source.identifier.removePrefix("@").trim()
        val url = "https://syndication.twitter.com/srv/timeline-profile/screen-name/$handle"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", browserUa)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .build()

        var code: Int? = null
        val html = runCatching {
            client.newCall(request).execute().use { resp ->
                code = resp.code
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        }.getOrNull()

        if (html.isNullOrBlank()) {
            Log.w("SignalSync", "${source.name} [X-Syndication] -> HTTP=$code")
            return FeedFetchResult(emptyList(), code, "HTTP $code")
        }

        val jsonStr = nextDataRegex.find(html)?.groupValues?.getOrNull(1)
            ?: return FeedFetchResult(emptyList(), code, "No timeline data")

        val entries = runCatching {
            val root = JSONObject(jsonStr)
            val timelineEntries = root
                .optJSONObject("props")
                ?.optJSONObject("pageProps")
                ?.optJSONObject("timeline")
                ?.optJSONArray("entries")
                ?: return@runCatching emptyList()

            val list = mutableListOf<FeedEntryEntity>()
            for (i in 0 until timelineEntries.length()) {
                if (list.size >= 10) break
                val item = timelineEntries.optJSONObject(i) ?: continue
                val tweet = item.optJSONObject("content")?.optJSONObject("tweet") ?: continue

                val tweetId = tweet.optString("id_str")
                if (tweetId.isBlank()) continue
                val fullText = tweet.optString("full_text").ifBlank { tweet.optString("text") }.trim()
                if (fullText.isBlank()) continue

                val createdAt = tweet.optString("created_at")
                val timestamp = parseTwitterDate(createdAt)
                val firstLine = fullText.lines().firstOrNull { it.isNotBlank() }?.take(120) ?: fullText.take(120)

                val mediaUrl = tweet.optJSONObject("entities")
                    ?.optJSONArray("media")
                    ?.optJSONObject(0)
                    ?.optString("media_url_https")
                    ?.takeIf { it.isNotBlank() }

                list += FeedEntryEntity(
                    id = "${source.id}_$tweetId",
                    sourceId = source.id,
                    sourceName = source.name,
                    category = source.category,
                    headline = firstLine,
                    preview = fullText,
                    url = "https://x.com/$handle/status/$tweetId",
                    thumbnailUrl = mediaUrl,
                    publishedAt = timestamp
                )
            }
            list
        }.getOrDefault(emptyList())

        Log.d("SignalSync", "${source.name} [X-Syndication] -> HTTP=$code parsed=${entries.size}")
        return FeedFetchResult(entries, code, if (entries.isEmpty()) "No tweets parsed" else null)
    }

    private fun parseTwitterDate(dateStr: String): Long {
        if (dateStr.isBlank()) return 0L
        val fmt = DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss Z yyyy", Locale.ENGLISH)
        return runCatching {
            ZonedDateTime.parse(dateStr.trim(), fmt).toInstant().toEpochMilli()
        }.getOrDefault(0L)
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

        return 0L
    }
}
