package com.example.engine

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.example.data.local.MediaTrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class VideoSearchResult(
    val id: String,
    val title: String,
    val channel: String,
    val durationLabel: String,
    val thumbnailUrl: String,
    val streamOrEmbedUrl: String,
    val watchUrl: String,
    val isYouTube: Boolean
)

class MediaCatalogEngine(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    /**
     * Real music search via iTunes Search API (official previews + artwork) and Archive.org Open Audio
     * (public-domain full-length MP3 tracks). Returns zero fake entries.
     */
    suspend fun searchOnlineMusic(query: String): Result<List<MediaTrackEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = query.trim().ifBlank { "relaxing instrumental" }
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val results = mutableListOf<MediaTrackEntity>()

            // 1. iTunes Search API (returns authentic song metadata, artwork & 30s M4A preview stream)
            runCatching {
                val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=10"
                val json = JSONObject(executeGet(url))
                val arr = json.optJSONArray("results")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val preview = obj.optString("previewUrl", "")
                        if (preview.isBlank()) continue
                        val trackId = "itunes_${obj.optLong("trackId", i.toLong())}"
                        val artwork = obj.optString("artworkUrl100", "").replace("100x100bb", "300x300bb")
                        results.add(
                            MediaTrackEntity(
                                id = trackId,
                                title = obj.optString("trackName", "Untitled Track"),
                                artist = obj.optString("artistName", "Unknown Artist"),
                                album = obj.optString("collectionName", ""),
                                sourceType = "ONLINE",
                                mediaKind = "AUDIO",
                                uriString = preview,
                                artworkUrl = artwork,
                                genre = obj.optString("primaryGenreName", "Music"),
                                mood = clean,
                                durationMs = obj.optLong("trackTimeMillis", 30_000L).coerceAtMost(30_000L),
                                isSaved = false
                            )
                        )
                    }
                }
            }

            // 2. Archive.org Open Audio search (full-length public domain / CC tracks)
            if (results.size < 4) {
                runCatching {
                    val archQuery = URLEncoder.encode("($clean) AND mediatype:(audio)", "UTF-8")
                    val url = "https://archive.org/advancedsearch.php?q=$archQuery&fl[]=identifier&fl[]=title&fl[]=creator&rows=5&output=json"
                    val json = JSONObject(executeGet(url))
                    val docs = json.optJSONObject("response")?.optJSONArray("docs")
                    if (docs != null) {
                        for (i in 0 until docs.length()) {
                            val doc = docs.getJSONObject(i)
                            val identifier = doc.optString("identifier", "")
                            if (identifier.isBlank()) continue
                            val streamUrl = resolveArchiveAudioStream(identifier) ?: continue
                            results.add(
                                MediaTrackEntity(
                                    id = "arch_$identifier",
                                    title = doc.optString("title", identifier),
                                    artist = doc.optString("creator", "Archive.org Audio"),
                                    album = "Open Audio Archive",
                                    sourceType = "ONLINE",
                                    mediaKind = "AUDIO",
                                    uriString = streamUrl,
                                    artworkUrl = "https://archive.org/services/img/$identifier",
                                    genre = "Archive Audio",
                                    mood = clean,
                                    isSaved = false
                                )
                            )
                        }
                    }
                }
            }
            results
        }
    }

    private fun resolveArchiveAudioStream(identifier: String): String? {
        return runCatching {
            val meta = JSONObject(executeGet("https://archive.org/metadata/$identifier/files"))
            val files = meta.optJSONArray("result") ?: return null
            for (i in 0 until files.length()) {
                val f = files.getJSONObject(i)
                val name = f.optString("name", "")
                if (name.endsWith(".mp3", ignoreCase = true) || name.endsWith(".m4a", ignoreCase = true)) {
                    val encodedName = Uri.encode(name)
                    return "https://archive.org/download/$identifier/$encodedName"
                }
            }
            null
        }.getOrNull()
    }

    /**
     * Searches real videos from YouTube public search metadata (using official IFrame/Watch WebView playback
     * inside ULTRON) plus direct MP4 open media from Archive.org when available.
     */
    suspend fun searchVideos(query: String): Result<List<VideoSearchResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = query.trim().ifBlank { "artificial intelligence" }
            val results = mutableListOf<VideoSearchResult>()

            // 1. Real YouTube search results parsed from public search page (played via official YouTube Embed/WebView)
            runCatching {
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val html = executeGet(
                    url = "https://www.youtube.com/results?search_query=$encoded",
                    userAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                )
                results.addAll(parseYouTubeSearchHtml(html))
            }

            // 2. Fallback direct open-license Archive.org MP4 streams for native ExoPlayer
            if (results.size < 3) {
                runCatching {
                    val archQuery = URLEncoder.encode("($clean) AND mediatype:(movies)", "UTF-8")
                    val url = "https://archive.org/advancedsearch.php?q=$archQuery&fl[]=identifier&fl[]=title&fl[]=creator&rows=4&output=json"
                    val json = JSONObject(executeGet(url))
                    val docs = json.optJSONObject("response")?.optJSONArray("docs")
                    if (docs != null) {
                        for (i in 0 until docs.length()) {
                            val doc = docs.getJSONObject(i)
                            val id = doc.optString("identifier", "")
                            if (id.isBlank()) continue
                            val mp4 = resolveArchiveVideoStream(id) ?: continue
                            results.add(
                                VideoSearchResult(
                                    id = "arch_vid_$id",
                                    title = doc.optString("title", id),
                                    channel = doc.optString("creator", "Archive.org"),
                                    durationLabel = "MP4 Stream",
                                    thumbnailUrl = "https://archive.org/services/img/$id",
                                    streamOrEmbedUrl = mp4,
                                    watchUrl = "https://archive.org/details/$id",
                                    isYouTube = false
                                )
                            )
                        }
                    }
                }
            }
            results
        }
    }

    private fun resolveArchiveVideoStream(identifier: String): String? {
        return runCatching {
            val meta = JSONObject(executeGet("https://archive.org/metadata/$identifier/files"))
            val files = meta.optJSONArray("result") ?: return null
            for (i in 0 until files.length()) {
                val f = files.getJSONObject(i)
                val name = f.optString("name", "")
                if (name.endsWith(".mp4", ignoreCase = true)) {
                    return "https://archive.org/download/$identifier/${Uri.encode(name)}"
                }
            }
            null
        }.getOrNull()
    }

    /**
     * Play-compliant local media scan: combines generated AI tracks, Vault media files,
     * SAF-authorized folders, and zero-permission MediaStore entries accessible to the app.
     */
    suspend fun scanAccessibleLocalMedia(
        vaultFiles: List<ManagedFileItem>,
        safFiles: List<ManagedFileItem>,
        generatedMusicDir: File
    ): List<MediaTrackEntity> = withContext(Dispatchers.IO) {
        val out = linkedMapOf<String, MediaTrackEntity>()

        // 1. Generated music directory
        generatedMusicDir.listFiles()?.filter { it.isFile && (it.extension.equals("wav", true) || it.extension.equals("mp3", true) || it.extension.equals("m4a", true)) }
            ?.forEach { f ->
                val uri = Uri.fromFile(f).toString()
                out[uri] = MediaTrackEntity(
                    id = "gen_file:${f.name}",
                    title = f.nameWithoutExtension.replace('_', ' ').replaceFirstChar { it.uppercase() },
                    artist = "ULTRON Studio",
                    sourceType = "GENERATED",
                    mediaKind = "AUDIO",
                    uriString = uri,
                    createdAt = f.lastModified()
                )
            }

        // 2. Vault + SAF files (Audio & Video)
        (vaultFiles + safFiles).forEach { item ->
            if (item.category == "AUDIO" || item.category == "VIDEO") {
                out[item.uriString] = MediaTrackEntity(
                    id = item.id,
                    title = item.name.substringBeforeLast('.'),
                    artist = if (item.isInVault) "ULTRON Vault" else "SAF Folder",
                    sourceType = if (item.isInVault) "VAULT" else "SAF",
                    mediaKind = item.category,
                    uriString = item.uriString,
                    createdAt = item.lastModified
                )
            }
        }

        // 3. App-accessible MediaStore audio & video (Scoped Storage safe — zero broad permissions requested)
        queryMediaStore(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "AUDIO", out)
        queryMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "VIDEO", out)

        out.values.toList()
    }

    private fun queryMediaStore(
        collectionUri: Uri,
        mediaKind: String,
        out: MutableMap<String, MediaTrackEntity>
    ) {
        runCatching {
            val projection = arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DURATION
            )
            context.contentResolver.query(
                collectionUri,
                projection,
                null,
                null,
                "${MediaStore.MediaColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val durIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
                var count = 0
                while (cursor.moveToNext() && count < 60) {
                    val id = cursor.getLong(idIdx)
                    val title = cursor.getString(nameIdx)?.substringBeforeLast('.') ?: "Media $id"
                    val dur = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    val contentUri = ContentUris.withAppendedId(collectionUri, id).toString()
                    if (!out.containsKey(contentUri)) {
                        out[contentUri] = MediaTrackEntity(
                            id = "ms_${mediaKind.lowercase()}_$id",
                            title = title,
                            artist = "Device Media",
                            sourceType = "LOCAL",
                            mediaKind = mediaKind,
                            uriString = contentUri,
                            durationMs = dur
                        )
                    }
                    count++
                }
            }
        }
    }

    private fun executeGet(url: String, userAgent: String = "ULTRON-OS-Android/1.0"): String {
        val req = Request.Builder()
            .url(url)
            .addHeader("User-Agent", userAgent)
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}: ${res.message}")
            return res.body?.string().orEmpty()
        }
    }

    companion object {
        private val VIDEO_RENDERER_REGEX = Regex(
            "\"videoId\":\"([A-Za-z0-9_-]{11})\".*?\"title\":\\{\"runs\":\\[\\{\"text\":\"([^\"]+)\"",
            RegexOption.DOT_MATCHES_ALL
        )

        fun parseYouTubeSearchHtml(html: String): List<VideoSearchResult> {
            val found = linkedMapOf<String, VideoSearchResult>()
            VIDEO_RENDERER_REGEX.findAll(html).forEach { match ->
                if (found.size >= 10) return@forEach
                val id = match.groupValues[1]
                if (found.containsKey(id)) return@forEach
                val rawTitle = match.groupValues[2]
                    .replace("\\u0026", "&")
                    .replace("\\\"", "\"")
                    .trim()
                if (rawTitle.isBlank()) return@forEach
                found[id] = VideoSearchResult(
                    id = "yt_$id",
                    title = rawTitle,
                    channel = "YouTube",
                    durationLabel = "YouTube",
                    thumbnailUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                    streamOrEmbedUrl = "https://www.youtube.com/embed/$id?autoplay=1&playsinline=1&rel=0",
                    watchUrl = "https://m.youtube.com/watch?v=$id",
                    isYouTube = true
                )
            }
            return found.values.toList()
        }
    }
}
