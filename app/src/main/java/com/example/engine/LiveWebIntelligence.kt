package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WeatherReport(
    val locationName: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKph: Double,
    val condition: String,
    val source: String = "Open-Meteo"
)

data class CurrencyConversionResult(
    val amount: Double,
    val from: String,
    val to: String,
    val converted: Double,
    val rate: Double,
    val source: String = "open.er-api.com"
)

data class WikiResearchResult(
    val title: String,
    val summary: String,
    val url: String
)

data class WebSearchResultItem(
    val title: String,
    val url: String,
    val snippet: String
)

data class WebSearchCardPayload(
    val query: String,
    val summary: String,
    val results: List<WebSearchResultItem>
)

object WebSearchCardCodec {
    private const val PREFIX = "[[WEB_SEARCH_CARD]]"

    fun encode(query: String, summary: String, results: List<WebSearchResultItem>): String {
        val arr = JSONArray()
        results.take(5).forEach { r ->
            arr.put(
                JSONObject()
                    .put("title", r.title)
                    .put("url", r.url)
                    .put("snippet", r.snippet)
            )
        }
        val json = JSONObject()
            .put("query", query)
            .put("summary", summary)
            .put("results", arr)
            .toString()
        return "$PREFIX$json"
    }

    fun isEncoded(content: String): Boolean = content.startsWith(PREFIX)

    fun decode(content: String): WebSearchCardPayload? {
        if (!content.startsWith(PREFIX)) return null
        return runCatching {
            val obj = JSONObject(content.removePrefix(PREFIX))
            val query = obj.optString("query", "")
            val summary = obj.optString("summary", "")
            val arr = obj.optJSONArray("results") ?: JSONArray()
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim()
                    val url = o.optString("url", "").trim()
                    val snippet = o.optString("snippet", "").trim()
                    if (title.isNotBlank() && url.isNotBlank()) {
                        add(WebSearchResultItem(title = title, url = url, snippet = snippet))
                    }
                }
            }
            WebSearchCardPayload(query = query, summary = summary, results = items)
        }.getOrNull()
    }
}

class LiveWebIntelligence {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeatherByCity(city: String): Result<WeatherReport> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(city.trim(), "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val geoBody = executeGet(geoUrl)
            val geoJson = JSONObject(geoBody)
            val results = geoJson.optJSONArray("results")
                ?: error("Location '$city' not found.")
            if (results.length() == 0) error("Location '$city' not found.")
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = listOfNotNull(
                first.optString("name").takeIf { it.isNotBlank() },
                first.optString("country").takeIf { it.isNotBlank() }
            ).joinToString(", ")
            fetchWeatherByCoords(lat, lon, resolvedName).getOrThrow()
        }
    }

    suspend fun fetchWeatherByCoords(
        latitude: Double,
        longitude: Double,
        locationName: String = "Current Location"
    ): Result<WeatherReport> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m"
            val json = JSONObject(executeGet(url))
            val current = json.getJSONObject("current")
            val code = current.optInt("weather_code", 0)
            WeatherReport(
                locationName = locationName,
                temperatureC = current.getDouble("temperature_2m"),
                feelsLikeC = current.optDouble("apparent_temperature", current.getDouble("temperature_2m")),
                humidityPercent = current.optInt("relative_humidity_2m", 0),
                windKph = current.optDouble("wind_speed_10m", 0.0),
                condition = weatherCodeLabel(code)
            )
        }
    }

    suspend fun fetchWeatherByIpFallback(): Result<WeatherReport> = withContext(Dispatchers.IO) {
        runCatching {
            val geoJson = JSONObject(executeGet("https://get.geojs.io/v1/ip/geo.json"))
            val lat = geoJson.getString("latitude").toDouble()
            val lon = geoJson.getString("longitude").toDouble()
            val city = geoJson.optString("city", "")
            val region = geoJson.optString("region", "")
            val country = geoJson.optString("country", "")
            val place = listOf(city, region.takeIf { it != city }, country)
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString(", ")
                .ifBlank { "Detected Location" }
            fetchWeatherByCoords(lat, lon, place).getOrThrow()
        }
    }

    suspend fun convertCurrency(
        amount: Double,
        fromCurrency: String,
        toCurrency: String
    ): Result<CurrencyConversionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val from = fromCurrency.uppercase().trim()
            val to = toCurrency.uppercase().trim()
            val url = "https://open.er-api.com/v6/latest/${URLEncoder.encode(from, "UTF-8")}"
            val json = JSONObject(executeGet(url))
            val rates = json.getJSONObject("rates")
            if (!rates.has(to)) error("Currency '$to' not supported.")
            val rate = rates.getDouble(to)
            CurrencyConversionResult(
                amount = amount,
                from = from,
                to = to,
                converted = amount * rate,
                rate = rate
            )
        }
    }

    suspend fun searchWikipedia(query: String): Result<WikiResearchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim().replace(" ", "_"), "UTF-8")
            val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$encoded"
            val json = JSONObject(executeGet(url))
            val title = json.optString("title", query)
            val extract = json.optString("extract", "")
            if (extract.isBlank()) error("No summary returned for '$query'.")
            val pageUrl = json.optJSONObject("content_urls")
                ?.optJSONObject("desktop")
                ?.optString("page")
                .orEmpty()
                .ifBlank { "https://en.wikipedia.org/wiki/$encoded" }
            WikiResearchResult(title = title, summary = extract, url = pageUrl)
        }
    }

    suspend fun fetchWebsitePlainText(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                rawUrl
            } else {
                "https://$rawUrl"
            }
            val html = executeGet(url)
            html.replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(4500)
        }
    }

    suspend fun searchDuckDuckGoHtml(
        query: String,
        maxResults: Int = 5
    ): Result<List<WebSearchResultItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim()
            require(cleanQuery.isNotEmpty()) { "Search query is empty." }
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            val url = "https://html.duckduckgo.com/html/?q=$encoded"
            val req = Request.Builder()
                .url(url)
                .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
                .addHeader("Accept", "text/html,application/xhtml+xml")
                .get()
                .build()
            val html = client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    error("DuckDuckGo HTTP ${res.code}: ${res.message}")
                }
                res.body?.string().orEmpty()
            }
            val parsed = parseDuckDuckGoHtml(html, maxResults.coerceIn(1, 5))
            if (parsed.isEmpty()) error("No web results found for '$cleanQuery'.")
            parsed
        }
    }

    suspend fun callHomeAssistantService(
        baseUrl: String,
        token: String,
        entityId: String,
        turnOn: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/')
            require(cleanBase.startsWith("http://") || cleanBase.startsWith("https://")) {
                "Enter a valid Home Assistant URL (http/https)."
            }
            require(token.isNotBlank()) { "Home Assistant access token is required." }
            require(entityId.contains(".")) { "Entity ID must look like light.desk_lamp" }

            val domain = entityId.substringBefore(".")
            val service = if (turnOn) "turn_on" else "turn_off"
            val endpoint = "$cleanBase/api/services/$domain/$service"
            val payload = JSONObject().put("entity_id", entityId).toString()
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    error("Home Assistant HTTP ${res.code}: ${res.message}")
                }
                "Executed $domain.$service on $entityId"
            }
        }
    }

    private fun executeGet(url: String): String {
        val req = Request.Builder()
            .url(url)
            .addHeader("User-Agent", "JarvisAI-Android/1.0")
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                error("HTTP ${res.code}: ${res.message}")
            }
            return res.body?.string().orEmpty()
        }
    }

    private fun weatherCodeLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Variable conditions"
    }

    companion object {
        private val DDG_LINK_REGEX = Regex(
            "<a[^>]*class=\"[^\"]*result__a[^\"]*\"[^>]*href=\"([^\"]+)\"[^>]*>([\\s\\S]*?)</a>",
            RegexOption.IGNORE_CASE
        )
        private val DDG_SNIPPET_REGEX = Regex(
            "<(?:a|div|span)[^>]*class=\"[^\"]*result__snippet[^\"]*\"[^>]*>([\\s\\S]*?)</(?:a|div|span)>",
            RegexOption.IGNORE_CASE
        )
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val NUMERIC_ENTITY_REGEX = Regex("&#(\\d+);")
        private val HEX_ENTITY_REGEX = Regex("&#x([0-9a-fA-F]+);")

        fun parseDuckDuckGoHtml(html: String, maxResults: Int = 5): List<WebSearchResultItem> {
            if (html.isBlank()) return emptyList()
            val limit = maxResults.coerceIn(1, 10)
            val linkMatches = DDG_LINK_REGEX.findAll(html).toList()
            val snippetMatches = DDG_SNIPPET_REGEX.findAll(html).toList()
            val results = mutableListOf<WebSearchResultItem>()

            for ((idx, linkMatch) in linkMatches.withIndex()) {
                if (results.size >= limit) break
                val rawHref = unescapeHtml(linkMatch.groupValues[1].trim())
                val resolvedUrl = resolveDuckDuckGoHref(rawHref)
                val title = cleanHtmlText(linkMatch.groupValues[2])
                if (title.isBlank() || resolvedUrl.isBlank()) continue
                if (!resolvedUrl.startsWith("http://") && !resolvedUrl.startsWith("https://")) continue

                // Find snippet inside the slice between this link and the next link
                val sliceStart = linkMatch.range.last + 1
                val sliceEnd = linkMatches.getOrNull(idx + 1)?.range?.first ?: html.length
                val localSnippet = if (sliceStart < sliceEnd) {
                    DDG_SNIPPET_REGEX.find(html.substring(sliceStart, sliceEnd))?.groupValues?.get(1)
                } else null
                val snippetText = cleanHtmlText(localSnippet ?: snippetMatches.getOrNull(idx)?.groupValues?.get(1).orEmpty())

                results.add(
                    WebSearchResultItem(
                        title = title,
                        url = resolvedUrl,
                        snippet = snippetText
                    )
                )
            }
            return results
        }

        private fun resolveDuckDuckGoHref(href: String): String {
            val normalized = if (href.startsWith("//")) "https:$href" else href
            val uddgMatch = Regex("[?&]uddg=([^&]+)").find(normalized)
            return if (uddgMatch != null) {
                runCatching { URLDecoder.decode(uddgMatch.groupValues[1], "UTF-8") }.getOrDefault(normalized)
            } else {
                normalized
            }
        }

        private fun cleanHtmlText(raw: String): String {
            return unescapeHtml(raw.replace(HTML_TAG_REGEX, " "))
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        internal fun unescapeHtml(raw: String): String {
            val named = raw
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'")
                .replace("&apos;", "'")
                .replace("&nbsp;", " ")
            val dec = NUMERIC_ENTITY_REGEX.replace(named) { m ->
                m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
            }
            return HEX_ENTITY_REGEX.replace(dec) { m ->
                m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
            }
        }
    }
}
