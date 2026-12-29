package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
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
}
