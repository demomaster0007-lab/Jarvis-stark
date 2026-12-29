package com.example.engine

import com.example.data.local.MediaTrackEntity
import com.example.data.local.MessageEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NotificationLogEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class SearchIntentType(val label: String) {
    WEB("Web"),
    VIDEO("Videos"),
    MUSIC("Music"),
    IMAGE("Images"),
    FILE("Phone Files"),
    APP("Apps"),
    KNOWLEDGE("Knowledge")
}

enum class ResultSortMode(val label: String) {
    RELEVANCE("Relevance"),
    NEWEST("Newest First")
}

data class WebSearchHit(
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String
)

data class ImageSearchHit(
    val title: String,
    val thumbnailUrl: String,
    val fullUrl: String,
    val sourcePageUrl: String
)

data class UniversalSearchBundle(
    val rawQuery: String,
    val cleanQuery: String,
    val intent: SearchIntentType,
    val wikiSummary: WikiResearchResult? = null,
    val webHits: List<WebSearchHit> = emptyList(),
    val videoHits: List<VideoSearchResult> = emptyList(),
    val musicHits: List<MediaTrackEntity> = emptyList(),
    val imageHits: List<ImageSearchHit> = emptyList(),
    val fileHits: List<ManagedFileItem> = emptyList(),
    val appHits: List<InstalledAppInfo> = emptyList(),
    val noteHits: List<NoteEntity> = emptyList(),
    val notificationHits: List<NotificationLogEntity> = emptyList(),
    val messageHits: List<MessageEntity> = emptyList(),
    val sortMode: ResultSortMode = ResultSortMode.RELEVANCE,
    val aiVoiceSummary: String = ""
)

class UniversalSearchEngine(
    private val mediaCatalog: MediaCatalogEngine,
    private val webIntel: LiveWebIntelligence
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun executeSearch(
        rawQuery: String,
        forcedIntent: SearchIntentType? = null,
        localFiles: List<ManagedFileItem> = emptyList(),
        localMedia: List<MediaTrackEntity> = emptyList(),
        installedApps: List<InstalledAppInfo> = emptyList(),
        localNotes: List<NoteEntity> = emptyList(),
        localNotifications: List<NotificationLogEntity> = emptyList(),
        localMessages: List<MessageEntity> = emptyList(),
        sortMode: ResultSortMode = ResultSortMode.RELEVANCE
    ): UniversalSearchBundle = withContext(Dispatchers.IO) {
        val intent = forcedIntent ?: classifyIntent(rawQuery)
        val clean = extractCleanTopic(rawQuery)

        coroutineScope {
            val webDef = async {
                if (intent == SearchIntentType.WEB || intent == SearchIntentType.KNOWLEDGE || intent == SearchIntentType.APP) {
                    searchDuckDuckGoWeb(clean)
                } else emptyList()
            }
            val wikiDef = async {
                if (intent == SearchIntentType.KNOWLEDGE || intent == SearchIntentType.WEB) {
                    webIntel.searchWikipedia(clean).getOrNull()
                } else null
            }
            val vidDef = async {
                if (intent == SearchIntentType.VIDEO || intent == SearchIntentType.WEB) {
                    mediaCatalog.searchVideos(clean).getOrDefault(emptyList())
                } else emptyList()
            }
            val musDef = async {
                if (intent == SearchIntentType.MUSIC) {
                    val online = mediaCatalog.searchOnlineMusic(clean).getOrDefault(emptyList())
                    val localMatches = localMedia.filter {
                        it.mediaKind == "AUDIO" &&
                            (it.title.contains(clean, true) || it.artist.contains(clean, true) || it.genre.contains(clean, true))
                    }
                    (localMatches + online).distinctBy { it.uriString }
                } else emptyList()
            }
            val imgDef = async {
                if (intent == SearchIntentType.IMAGE) {
                    searchWikimediaImages(clean)
                } else emptyList()
            }

            val fileMatches = if (intent == SearchIntentType.FILE || intent == SearchIntentType.WEB) {
                FileManagerEngine.sortAndFilterFiles(localFiles, clean, FileSortMode.DATE_DESC).take(12)
            } else emptyList()

            val appMatches = if (intent == SearchIntentType.APP || intent == SearchIntentType.WEB) {
                installedApps.filter { it.label.contains(clean, true) || it.packageName.contains(clean, true) }.take(8)
            } else emptyList()

            val noteMatches = localNotes.filter {
                it.title.contains(clean, true) || it.details.contains(clean, true)
            }.let { list ->
                if (sortMode == ResultSortMode.NEWEST) list.sortedByDescending { it.createdAt }
                else list.sortedByDescending { it.title.contains(clean, true) }
            }.take(10)

            val notifMatches = localNotifications.filter {
                it.appLabel.contains(clean, true) || it.sender.contains(clean, true) || it.message.contains(clean, true)
            }.sortedByDescending { it.receivedAt }.take(10)

            val messageMatches = localMessages.filter {
                it.content.contains(clean, true)
            }.sortedByDescending { it.timestamp }.take(10)

            val webHits = webDef.await()
            val wiki = wikiDef.await()
            val vids = vidDef.await()
            val music = musDef.await()
            val imgs = imgDef.await()

            val fallbackSummary = when (intent) {
                SearchIntentType.KNOWLEDGE, SearchIntentType.WEB ->
                    wiki?.summary ?: webHits.firstOrNull()?.snippet?.ifBlank { webHits.firstOrNull()?.title }
                    ?: "Found ${webHits.size} web results, ${vids.size} videos, ${fileMatches.size} local files, and ${noteMatches.size} notes for $clean."
                SearchIntentType.VIDEO ->
                    vids.firstOrNull()?.let { "Found ${vids.size} videos for $clean. Top result: ${it.title}." }
                        ?: "No playable videos returned for $clean."
                SearchIntentType.MUSIC ->
                    music.firstOrNull()?.let { "Found ${music.size} tracks for $clean. Top track: ${it.title} by ${it.artist}." }
                        ?: "No matching songs found for $clean."
                SearchIntentType.IMAGE ->
                    if (imgs.isNotEmpty()) "Loaded ${imgs.size} images for $clean."
                    else "No images returned for $clean."
                SearchIntentType.FILE ->
                    "Found ${fileMatches.size} file(s) matching $clean on your device library."
                SearchIntentType.APP ->
                    if (appMatches.isNotEmpty()) "Found ${appMatches.size} installed app(s): ${appMatches.take(3).joinToString { it.label }}."
                    else "Fetched ${webHits.size} web recommendations for $clean apps."
            }

            UniversalSearchBundle(
                rawQuery = rawQuery,
                cleanQuery = clean,
                intent = intent,
                wikiSummary = wiki,
                webHits = webHits,
                videoHits = vids,
                musicHits = music,
                imageHits = imgs,
                fileHits = fileMatches,
                appHits = appMatches,
                noteHits = noteMatches,
                notificationHits = notifMatches,
                messageHits = messageMatches,
                sortMode = sortMode,
                aiVoiceSummary = fallbackSummary
            )
        }
    }

    private fun searchDuckDuckGoWeb(query: String): List<WebSearchHit> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val html = executeGet(
                "https://html.duckduckgo.com/html/?q=$encoded",
                userAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36"
            )
            parseDuckDuckGoHtml(html)
        }.getOrDefault(emptyList())
    }

    private fun searchWikimediaImages(query: String): List<ImageSearchHit> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$encoded&gsrlimit=12&prop=imageinfo&iiprop=url|mime|thumburl&iiurlwidth=520&format=json"
            val json = JSONObject(executeGet(url))
            val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            val out = mutableListOf<ImageSearchHit>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val p = pages.getJSONObject(keys.next())
                val title = p.optString("title", "").removePrefix("File:").substringBeforeLast('.')
                val infoArr = p.optJSONArray("imageinfo") ?: continue
                if (infoArr.length() == 0) continue
                val info = infoArr.getJSONObject(0)
                val mime = info.optString("mime", "")
                if (!mime.startsWith("image/")) continue
                val thumb = info.optString("thumburl", info.optString("url", ""))
                val full = info.optString("url", thumb)
                val descUrl = info.optString("descriptionurl", full)
                if (thumb.isNotBlank()) {
                    out.add(ImageSearchHit(title = title.ifBlank { query }, thumbnailUrl = thumb, fullUrl = full, sourcePageUrl = descUrl))
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun executeGet(url: String, userAgent: String = "ULTRON-OS/1.0"): String {
        val req = Request.Builder()
            .url(url)
            .addHeader("User-Agent", userAgent)
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            return res.body?.string().orEmpty()
        }
    }

    companion object {
        private val DDG_LINK_REGEX = Regex(
            "<a[^>]*class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val DDG_SNIPPET_REGEX = Regex(
            "<a[^>]*class=\"result__snippet\"[^>]*>(.*?)</a>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        fun classifyIntent(rawQuery: String): SearchIntentType {
            val l = rawQuery.lowercase()
            return when {
                listOf("image", "images", "photo", "photos", "picture", "pictures", "ছবি", "तस्वीर")
                    .any { it in l } && "file" !in l -> SearchIntentType.IMAGE
                listOf("video", "trailer", "clip", "watch", "movie", "ভিডিও", "वीडियो")
                    .any { it in l } -> SearchIntentType.VIDEO
                listOf("song", "music", "track", "gaan", "gaana", "singer", "album", "গান", "गाना")
                    .any { it in l } -> SearchIntentType.MUSIC
                listOf("file on my phone", "find a file", "local file", "pdf", "document on device", "আমার ফোনের ফাইল")
                    .any { it in l } -> SearchIntentType.FILE
                listOf("android app", "android apps", "best apps", "find app")
                    .any { it in l } -> SearchIntentType.APP
                listOf("who is", "about this person", "biography", "what is", "information about", "history of")
                    .any { it in l } -> SearchIntentType.KNOWLEDGE
                else -> SearchIntentType.WEB
            }
        }

        fun extractCleanTopic(rawQuery: String): String {
            return rawQuery.trim()
                .replace(Regex("^(?:ultron|jarvis)[,\\s]+", RegexOption.IGNORE_CASE), "")
                .replace(
                    Regex(
                        "^(?:please\\s+)?(?:search\\s+(?:the\\s+internet\\s+)?(?:for\\s+)?|find\\s+(?:information\\s+about\\s+|a\\s+video\\s+about\\s+|images\\s+of\\s+|a\\s+particular\\s+song\\s+|files?\\s+(?:on\\s+my\\s+phone\\s+)?(?:about\\s+|for\\s+|called\\s+|named\\s+)?|a\\s+file\\s+(?:on\\s+my\\s+phone\\s+)?(?:about\\s+|for\\s+|called\\s+|named\\s+)?)?|look\\s+up\\s+|google\\s+)",
                        RegexOption.IGNORE_CASE
                    ),
                    ""
                )
                .trim()
                .ifBlank { rawQuery.trim() }
        }

        fun parseDuckDuckGoHtml(html: String): List<WebSearchHit> {
            val links = DDG_LINK_REGEX.findAll(html).toList()
            val snippets = DDG_SNIPPET_REGEX.findAll(html).toList()
            val hits = mutableListOf<WebSearchHit>()
            for (i in links.indices) {
                if (hits.size >= 10) break
                val rawHref = links[i].groupValues[1]
                val resolvedUrl = resolveDdgRedirectUrl(rawHref)
                if (!resolvedUrl.startsWith("http")) continue
                val title = stripHtml(links[i].groupValues[2])
                if (title.isBlank()) continue
                val snippet = snippets.getOrNull(i)?.groupValues?.getOrNull(1)?.let(::stripHtml).orEmpty()
                val domain = runCatching { android.net.Uri.parse(resolvedUrl).host.orEmpty() }
                    .getOrDefault(resolvedUrl.substringAfter("://").substringBefore("/"))
                    .removePrefix("www.")
                hits.add(WebSearchHit(title = title, url = resolvedUrl, domain = domain, snippet = snippet))
            }
            return hits
        }

        private fun resolveDdgRedirectUrl(href: String): String {
            val cleaned = href.replace("&amp;", "&")
            if ("uddg=" in cleaned) {
                val enc = cleaned.substringAfter("uddg=").substringBefore("&")
                return runCatching { URLDecoder.decode(enc, "UTF-8") }.getOrDefault(cleaned)
            }
            return if (cleaned.startsWith("//")) "https:$cleaned" else cleaned
        }

        private fun stripHtml(s: String): String =
            s.replace(Regex("<[^>]+>"), " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#x27;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace(Regex("\\s+"), " ")
                .trim()
    }
}
