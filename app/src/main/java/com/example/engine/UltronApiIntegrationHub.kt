package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import com.example.data.local.OAuthConnectionDao
import com.example.data.local.OAuthConnectionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class PkceAuthRequest(
    val providerId: String,
    val state: String,
    val codeVerifier: String,
    val codeChallenge: String,
    val authorizationUrl: String
)

data class AccountLifecycleGuide(
    val serviceId: String,
    val serviceName: String,
    val officialDeactivateUrl: String,
    val officialDeleteUrl: String,
    val backupExportNote: String,
    val consequences: List<String>,
    val steps: List<String>
)

data class LiveWeatherSummary(
    val city: String,
    val temperatureC: Double,
    val windKmh: Double,
    val summary: String
)

/**
 * Genuine OAuth 2.0 PKCE & Official Service API Hub.
 * - Generates RFC 7636 S256 PKCE challenges & CSRF states
 * - Persists access/refresh tokens exclusively inside AndroidKeyStore-backed UltronSecureVault
 * - Handles 429 Retry-After / transient exponential backoff
 * - Executes live Google (Gmail, Calendar, Drive) & Meta Graph & Open-Meteo requests when authorized
 */
class UltronApiIntegrationHub(
    private val context: Context,
    private val secureVault: UltronSecureVault,
    private val connectionDao: OAuthConnectionDao
) {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    companion object {
        const val REDIRECT_URI = "ultron://oauth2redirect"
        const val PROVIDER_GOOGLE = "google"
        const val PROVIDER_META = "meta"
        const val PROVIDER_OPENAI_COMPAT = "openai_compatible"
        const val PROVIDER_HOME_ASSISTANT = "home_assistant"

        val GOOGLE_DEFAULT_SCOPES = listOf(
            "openid",
            "email",
            "profile",
            "https://www.googleapis.com/auth/calendar.readonly",
            "https://www.googleapis.com/auth/calendar.events",
            "https://www.googleapis.com/auth/gmail.readonly",
            "https://www.googleapis.com/auth/gmail.send",
            "https://www.googleapis.com/auth/drive.file"
        )

        val META_DEFAULT_SCOPES = listOf("public_profile")

        fun createPkcePair(): Pair<String, String> {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            val verifier = Base64.encodeToString(
                bytes,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(verifier.toByteArray(Charsets.US_ASCII))
            val challenge = Base64.encodeToString(
                digest,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            return verifier to challenge
        }

        fun generateCsrfState(): String {
            val bytes = ByteArray(18)
            SecureRandom().nextBytes(bytes)
            return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }

        private val BASIC_EMAIL_REGEX = Regex("^[^\\s@<>\\r\\n]+@[^\\s@<>\\r\\n]+\\.[^\\s@<>\\r\\n]+$")

        /**
         * Builds a CRLF-sanitized RFC 2822 UTF-8 email message encoded with Base64url (no padding)
         * as required by Gmail API v1 users.messages.send.
         */
        fun buildGmailRawMessage(to: String, subject: String, body: String): String {
            val cleanTo = to.replace("\r", "").replace("\n", "").trim()
            require(BASIC_EMAIL_REGEX.matches(cleanTo)) { "Invalid recipient email address: '$cleanTo'" }
            val cleanSubject = subject.replace("\r", " ").replace("\n", " ").trim()
            val cleanBody = body.replace("\r\n", "\n").replace("\n", "\r\n")
            val rfc2822 = buildString {
                append("To: ").append(cleanTo).append("\r\n")
                append("Subject: ").append(cleanSubject).append("\r\n")
                append("MIME-Version: 1.0\r\n")
                append("Content-Type: text/plain; charset=UTF-8\r\n")
                append("Content-Transfer-Encoding: 8bit\r\n")
                append("\r\n")
                append(cleanBody)
            }
            return java.util.Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(rfc2822.toByteArray(Charsets.UTF_8))
        }

        fun resolveMimeType(fileName: String): String {
            return when (fileName.substringAfterLast('.', "").lowercase()) {
                "pdf" -> "application/pdf"
                "doc" -> "application/msword"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                "txt", "log", "md" -> "text/plain"
                "csv" -> "text/csv"
                "json" -> "application/json"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "mp4" -> "video/mp4"
                "mkv" -> "video/x-matroska"
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "zip" -> "application/zip"
                else -> "application/octet-stream"
            }
        }

        /**
         * Parses flexible date/time input such as "2027-01-02 14:30", "2027-01-02T14:30",
         * "tomorrow 10:00", "today 18:30", "15:00", or "in 2 hours" into epoch millis.
         */
        fun parseCalendarDateTime(raw: String, nowMillis: Long = System.currentTimeMillis()): Long {
            val clean = raw.trim().lowercase(java.util.Locale.US)
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
            if (clean.isBlank()) {
                cal.add(java.util.Calendar.MINUTE, 60)
                return cal.timeInMillis
            }
            // Relative: "in 30 min" / "in 2 hours"
            Regex("in\\s+(\\d+)\\s*(min|mins|minute|minutes|hr|hrs|hour|hours)").find(clean)?.let { m ->
                val amount = m.groupValues[1].toIntOrNull() ?: 1
                val field = if (m.groupValues[2].startsWith("h")) java.util.Calendar.HOUR_OF_DAY else java.util.Calendar.MINUTE
                cal.add(field, amount)
                return cal.timeInMillis
            }
            // ISO date-time: "2027-01-02 14:30" or "2027-01-02T14:30"
            Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})(?:[t ](\\d{1,2}):(\\d{2}))?").find(clean)?.let { m ->
                cal.set(java.util.Calendar.YEAR, m.groupValues[1].toInt())
                cal.set(java.util.Calendar.MONTH, (m.groupValues[2].toInt() - 1).coerceIn(0, 11))
                cal.set(java.util.Calendar.DAY_OF_MONTH, m.groupValues[3].toInt().coerceIn(1, 31))
                val h = m.groupValues[4].toIntOrNull() ?: 9
                val min = m.groupValues[5].toIntOrNull() ?: 0
                cal.set(java.util.Calendar.HOUR_OF_DAY, h.coerceIn(0, 23))
                cal.set(java.util.Calendar.MINUTE, min.coerceIn(0, 59))
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                return cal.timeInMillis
            }
            // tomorrow / today with optional time
            if ("tomorrow" in clean || "aaj" in clean || "kal" in clean) {
                if ("tomorrow" in clean || "kal" in clean) cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                val tm = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(clean)
                if (tm != null) {
                    var h = tm.groupValues[1].toIntOrNull() ?: 9
                    val min = tm.groupValues[2].toIntOrNull() ?: 0
                    val ampm = tm.groupValues[3]
                    if (ampm == "pm" && h in 1..11) h += 12
                    if (ampm == "am" && h == 12) h = 0
                    cal.set(java.util.Calendar.HOUR_OF_DAY, h.coerceIn(0, 23))
                    cal.set(java.util.Calendar.MINUTE, min.coerceIn(0, 59))
                    cal.set(java.util.Calendar.SECOND, 0)
                    cal.set(java.util.Calendar.MILLISECOND, 0)
                }
                return cal.timeInMillis
            }
            // Bare time like "18:30" or "6:30 pm"
            Regex("(\\d{1,2}):(\\d{2})\\s*(am|pm)?").find(clean)?.let { tm ->
                var h = tm.groupValues[1].toIntOrNull() ?: 9
                val min = tm.groupValues[2].toIntOrNull() ?: 0
                val ampm = tm.groupValues[3]
                if (ampm == "pm" && h in 1..11) h += 12
                if (ampm == "am" && h == 12) h = 0
                cal.set(java.util.Calendar.HOUR_OF_DAY, h.coerceIn(0, 23))
                cal.set(java.util.Calendar.MINUTE, min.coerceIn(0, 59))
                cal.set(java.util.Calendar.SECOND, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                if (cal.timeInMillis < nowMillis) cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                return cal.timeInMillis
            }
            cal.add(java.util.Calendar.MINUTE, 60)
            return cal.timeInMillis
        }

        fun buildCalendarEventJson(
            title: String,
            startMillis: Long,
            durationMinutes: Int,
            timeZoneId: String = java.util.TimeZone.getDefault().id
        ): JSONObject {
            val safeDuration = durationMinutes.coerceIn(5, 24 * 60)
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone(timeZoneId)
            }
            val startIso = sdf.format(java.util.Date(startMillis))
            val endIso = sdf.format(java.util.Date(startMillis + safeDuration * 60_000L))
            return JSONObject()
                .put("summary", title.trim().ifBlank { "ULTRON Event" })
                .put("start", JSONObject().put("dateTime", startIso).put("timeZone", timeZoneId))
                .put("end", JSONObject().put("dateTime", endIso).put("timeZone", timeZoneId))
        }
    }

    fun buildGooglePkceRequest(
        clientId: String,
        scopes: List<String> = GOOGLE_DEFAULT_SCOPES
    ): Result<PkceAuthRequest> = runCatching {
        val cleanClientId = clientId.trim()
        require(cleanClientId.isNotEmpty()) {
            "Enter your Google OAuth 2.0 Android/Web Client ID first to initiate PKCE authorization."
        }
        secureVault.putSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_CLIENT_ID, cleanClientId)

        val (verifier, challenge) = createPkcePair()
        val state = generateCsrfState()
        secureVault.putSecret(UltronSecureVault.KEY_PKCE_STATE, state)
        secureVault.putSecret(UltronSecureVault.KEY_PKCE_VERIFIER, verifier)
        secureVault.putSecret(UltronSecureVault.KEY_PKCE_PROVIDER, PROVIDER_GOOGLE)
        secureVault.putSecret(UltronSecureVault.KEY_PKCE_CLIENT_ID, cleanClientId)
        secureVault.putSecret(UltronSecureVault.KEY_PKCE_TOKEN_URL, "https://oauth2.googleapis.com/token")

        val scopeParam = URLEncoder.encode(scopes.joinToString(" "), "UTF-8")
        val url = "https://accounts.google.com/o/oauth2/v2/auth" +
            "?response_type=code" +
            "&client_id=${URLEncoder.encode(cleanClientId, "UTF-8")}" +
            "&redirect_uri=${URLEncoder.encode(REDIRECT_URI, "UTF-8")}" +
            "&scope=$scopeParam" +
            "&code_challenge=${URLEncoder.encode(challenge, "UTF-8")}" +
            "&code_challenge_method=S256" +
            "&access_type=offline" +
            "&prompt=consent" +
            "&state=${URLEncoder.encode(state, "UTF-8")}"

        PkceAuthRequest(
            providerId = PROVIDER_GOOGLE,
            state = state,
            codeVerifier = verifier,
            codeChallenge = challenge,
            authorizationUrl = url
        )
    }

    fun launchAuthorizationInBrowser(authUrl: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun handleOAuthRedirectUri(redirectUri: Uri): Result<OAuthConnectionEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val error = redirectUri.getQueryParameter("error")
                if (!error.isNullOrBlank()) {
                    error("OAuth authorization declined or failed: $error")
                }
                val code = redirectUri.getQueryParameter("code")
                val state = redirectUri.getQueryParameter("state")
                val expectedState = secureVault.getSecret(UltronSecureVault.KEY_PKCE_STATE)
                val verifier = secureVault.getSecret(UltronSecureVault.KEY_PKCE_VERIFIER)
                val provider = secureVault.getSecret(UltronSecureVault.KEY_PKCE_PROVIDER) ?: PROVIDER_GOOGLE
                val clientId = secureVault.getSecret(UltronSecureVault.KEY_PKCE_CLIENT_ID).orEmpty()
                val tokenUrl = secureVault.getSecret(UltronSecureVault.KEY_PKCE_TOKEN_URL)
                    ?: "https://oauth2.googleapis.com/token"

                require(!code.isNullOrBlank()) { "Authorization redirect did not include an authorization code." }
                require(!expectedState.isNullOrBlank() && state == expectedState) {
                    "OAuth CSRF state verification failed. Please start sign-in again."
                }
                require(!verifier.isNullOrBlank() && clientId.isNotBlank()) {
                    "PKCE session expired or missing. Please restart authorization."
                }

                val form = FormBody.Builder()
                    .add("grant_type", "authorization_code")
                    .add("code", code)
                    .add("client_id", clientId)
                    .add("redirect_uri", REDIRECT_URI)
                    .add("code_verifier", verifier)
                    .build()

                val request = Request.Builder().url(tokenUrl).post(form).build()
                val (statusCode, bodyStr) = executeWithRateLimitBackoff(request)
                if (statusCode !in 200..299) {
                    error("Token exchange failed (HTTP $statusCode): ${bodyStr.take(240)}")
                }

                val json = JSONObject(bodyStr)
                val accessToken = json.optString("access_token")
                val refreshToken = json.optString("refresh_token")
                val expiresInSec = json.optLong("expires_in", 3600L)
                val scopeStr = json.optString("scope", GOOGLE_DEFAULT_SCOPES.joinToString(" "))
                require(accessToken.isNotBlank()) { "OAuth server returned empty access token." }

                secureVault.putSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_ACCESS, accessToken)
                if (refreshToken.isNotBlank()) {
                    secureVault.putSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_REFRESH, refreshToken)
                }
                // Clear single-use PKCE verifier/state
                secureVault.removeSecret(UltronSecureVault.KEY_PKCE_STATE)
                secureVault.removeSecret(UltronSecureVault.KEY_PKCE_VERIFIER)

                val email = fetchGoogleUserEmail(accessToken).orEmpty()
                val now = System.currentTimeMillis()
                val entity = OAuthConnectionEntity(
                    providerId = provider,
                    displayName = "Google Workspace & YouTube",
                    accountEmail = email,
                    scopes = scopeStr,
                    status = "CONNECTED",
                    connectedAt = now,
                    expiresAt = now + expiresInSec * 1000L,
                    lastVerifiedAt = now,
                    lastError = ""
                )
                connectionDao.upsert(entity)
                entity
            }
        }

    suspend fun saveDirectProviderToken(
        providerId: String,
        displayName: String,
        accountLabel: String,
        scopes: String,
        tokenOrKey: String
    ): Result<OAuthConnectionEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanToken = tokenOrKey.trim()
            require(cleanToken.isNotEmpty()) { "Token / API key cannot be empty." }
            val vaultKey = when (providerId) {
                PROVIDER_META -> UltronSecureVault.KEY_OAUTH_META_ACCESS
                PROVIDER_OPENAI_COMPAT -> UltronSecureVault.KEY_EXTERNAL_AI_API_KEY
                PROVIDER_HOME_ASSISTANT -> UltronSecureVault.KEY_HOME_ASSISTANT_TOKEN
                else -> UltronSecureVault.KEY_OAUTH_GOOGLE_ACCESS
            }
            check(secureVault.putSecret(vaultKey, cleanToken)) { "Encrypted KeyStore storage failed." }
            val now = System.currentTimeMillis()
            val entity = OAuthConnectionEntity(
                providerId = providerId,
                displayName = displayName,
                accountEmail = accountLabel.trim(),
                scopes = scopes,
                status = "CONNECTED",
                connectedAt = now,
                expiresAt = now + 30L * 86_400_000L,
                lastVerifiedAt = now,
                lastError = ""
            )
            connectionDao.upsert(entity)
            entity
        }
    }

    suspend fun disconnectProvider(providerId: String) = withContext(Dispatchers.IO) {
        when (providerId) {
            PROVIDER_GOOGLE -> {
                secureVault.removeSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_ACCESS)
                secureVault.removeSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_REFRESH)
            }
            PROVIDER_META -> {
                secureVault.removeSecret(UltronSecureVault.KEY_OAUTH_META_ACCESS)
            }
            PROVIDER_OPENAI_COMPAT -> {
                secureVault.removeSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY)
            }
            PROVIDER_HOME_ASSISTANT -> {
                secureVault.removeSecret(UltronSecureVault.KEY_HOME_ASSISTANT_TOKEN)
            }
        }
        val existing = connectionDao.getByProvider(providerId)
        if (existing != null) {
            connectionDao.upsert(
                existing.copy(
                    status = "DISCONNECTED",
                    expiresAt = 0L,
                    lastError = ""
                )
            )
        }
    }

    suspend fun refreshGoogleAccessTokenIfNeeded(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val currentToken = secureVault.getSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_ACCESS)
            val conn = connectionDao.getByProvider(PROVIDER_GOOGLE)
            val now = System.currentTimeMillis()
            if (!currentToken.isNullOrBlank() && conn != null && conn.expiresAt > now + 90_000L) {
                return@runCatching currentToken
            }
            val refreshToken = secureVault.getSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_REFRESH)
                ?: return@runCatching currentToken?.takeIf { it.isNotBlank() }
                    ?: error("Google account is not connected via OAuth 2.0.")
            val clientId = secureVault.getSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_CLIENT_ID)
                ?: error("Google OAuth Client ID not configured.")

            val form = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .add("client_id", clientId)
                .build()
            val req = Request.Builder().url("https://oauth2.googleapis.com/token").post(form).build()
            val (code, body) = executeWithRateLimitBackoff(req)
            if (code !in 200..299) {
                conn?.let { connectionDao.upsert(it.copy(status = "EXPIRED", lastError = "HTTP $code")) }
                error("Google token refresh failed (HTTP $code). Please sign in again.")
            }
            val json = JSONObject(body)
            val newAccess = json.optString("access_token")
            val expiresIn = json.optLong("expires_in", 3600L)
            require(newAccess.isNotBlank()) { "Empty refreshed access token." }
            secureVault.putSecret(UltronSecureVault.KEY_OAUTH_GOOGLE_ACCESS, newAccess)
            conn?.let {
                connectionDao.upsert(
                    it.copy(
                        status = "CONNECTED",
                        expiresAt = now + expiresIn * 1000L,
                        lastVerifiedAt = now,
                        lastError = ""
                    )
                )
            }
            newAccess
        }
    }

    suspend fun verifyConnectionHealth(providerId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            when (providerId) {
                PROVIDER_GOOGLE -> {
                    val token = refreshGoogleAccessTokenIfNeeded().getOrThrow()
                    val email = fetchGoogleUserEmail(token) ?: "Authorized account"
                    val now = System.currentTimeMillis()
                    connectionDao.getByProvider(PROVIDER_GOOGLE)?.let {
                        connectionDao.upsert(it.copy(status = "CONNECTED", accountEmail = email, lastVerifiedAt = now, lastError = ""))
                    }
                    "Google OAuth verified ($email)"
                }
                PROVIDER_META -> {
                    val token = secureVault.getSecret(UltronSecureVault.KEY_OAUTH_META_ACCESS)
                        ?: error("Meta Graph token is not stored in KeyStore Vault.")
                    val req = Request.Builder()
                        .url("https://graph.facebook.com/v19.0/me?fields=id,name")
                        .addHeader("Authorization", "Bearer $token")
                        .build()
                    val (code, body) = executeWithRateLimitBackoff(req)
                    if (code !in 200..299) error("Meta Graph check failed (HTTP $code)")
                    val name = JSONObject(body).optString("name", "Meta User")
                    "Meta Graph API verified ($name)"
                }
                else -> "KeyStore credential present for $providerId"
            }
        }
    }

    suspend fun fetchGoogleCalendarEvents(): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = refreshGoogleAccessTokenIfNeeded().getOrThrow()
            val req = Request.Builder()
                .url("https://www.googleapis.com/calendar/v3/calendars/primary/events?maxResults=6&singleEvents=true&orderBy=startTime")
                .addHeader("Authorization", "Bearer $token")
                .build()
            val (code, body) = executeWithRateLimitBackoff(req)
            if (code !in 200..299) error("Google Calendar API error HTTP $code: ${body.take(180)}")
            val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
            (0 until items.length()).map { idx ->
                val obj = items.getJSONObject(idx)
                val summary = obj.optString("summary", "(Untitled event)")
                val startObj = obj.optJSONObject("start")
                val start = startObj?.optString("dateTime").orEmpty().ifBlank { startObj?.optString("date").orEmpty() }
                "$summary · $start"
            }
        }
    }

    suspend fun fetchGoogleDriveRecentFiles(): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = refreshGoogleAccessTokenIfNeeded().getOrThrow()
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?pageSize=8&fields=files(id,name,mimeType)")
                .addHeader("Authorization", "Bearer $token")
                .build()
            val (code, body) = executeWithRateLimitBackoff(req)
            if (code !in 200..299) error("Google Drive API error HTTP $code: ${body.take(180)}")
            val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
            (0 until files.length()).map { idx ->
                val obj = files.getJSONObject(idx)
                "${obj.optString("name")} (${obj.optString("mimeType")})"
            }
        }
    }

    suspend fun uploadEncryptedMemorySyncToDrive(encryptedJsonPayload: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = refreshGoogleAccessTokenIfNeeded().getOrThrow()
                val req = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=media")
                    .addHeader("Authorization", "Bearer $token")
                    .post(encryptedJsonPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                val (code, body) = executeWithRateLimitBackoff(req)
                if (code !in 200..299) error("Drive backup upload failed (HTTP $code): ${body.take(180)}")
                val fileId = JSONObject(body).optString("id", "uploaded")
                "Synced encrypted memory backup to Google Drive (fileId=$fileId)"
            }
        }

    suspend fun sendGmailMessage(
        to: String,
        subject: String,
        body: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTo = to.replace("\r", "").replace("\n", "").trim()
            val rawEncoded = buildGmailRawMessage(cleanTo, subject, body)
            val token = refreshGoogleAccessTokenIfNeeded().getOrThrow()
            val payload = JSONObject().put("raw", rawEncoded).toString()
            val req = Request.Builder()
                .url("https://gmail.googleapis.com/gmail/v1/users/me/messages/send")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            val (code, respBody) = executeWithRateLimitBackoff(req)
            if (code == 403) {
                error("Gmail send failed (HTTP 403). Re-connect Google OAuth in API & Account Hub to grant gmail.send scope.")
            }
            if (code !in 200..299) {
                error("Gmail API send error HTTP $code: ${respBody.take(180)}")
            }
            val msgId = runCatching { JSONObject(respBody).optString("id", "sent") }.getOrDefault("sent")
            "Email sent via Gmail API to $cleanTo (id=$msgId)"
        }
    }

    suspend fun createGoogleCalendarEvent(
        title: String,
        dateTimeText: String,
        durationMinutes: Int = 60
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim().ifBlank { error("Event title cannot be empty.") }
            val startMs = parseCalendarDateTime(dateTimeText)
            val eventJson = buildCalendarEventJson(cleanTitle, startMs, durationMinutes)
            val token = refreshGoogleAccessTokenIfNeeded().getOrThrow()
            val req = Request.Builder()
                .url("https://www.googleapis.com/calendar/v3/calendars/primary/events")
                .addHeader("Authorization", "Bearer $token")
                .post(eventJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            val (code, respBody) = executeWithRateLimitBackoff(req)
            if (code == 403) {
                error("Calendar create failed (HTTP 403). Re-connect Google OAuth in API & Account Hub to grant calendar.events scope.")
            }
            if (code !in 200..299) {
                error("Google Calendar API error HTTP $code: ${respBody.take(180)}")
            }
            val parsed = runCatching { JSONObject(respBody) }.getOrNull()
            val link = parsed?.optString("htmlLink").orEmpty()
            val startStr = eventJson.optJSONObject("start")?.optString("dateTime").orEmpty()
            if (link.isNotBlank()) "Calendar event created: \"$cleanTitle\" at $startStr\nLink: $link"
            else "Calendar event created: \"$cleanTitle\" at $startStr"
        }
    }

    suspend fun uploadFileToGoogleDrive(
        file: java.io.File,
        mimeType: String = resolveMimeType(file.name)
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(file.exists() && file.isFile) { "File not found: ${file.absolutePath}" }
            val token = refreshGoogleAccessTokenIfNeeded().getOrThrow()
            val metadataJson = JSONObject()
                .put("name", file.name)
                .put("mimeType", mimeType)
                .toString()
            val boundary = "ultron_${java.util.UUID.randomUUID().toString().replace("-", "")}"
            val baos = java.io.ByteArrayOutputStream()
            val partHeader = (
                "--$boundary\r\n" +
                    "Content-Type: application/json; charset=UTF-8\r\n\r\n" +
                    "$metadataJson\r\n" +
                    "--$boundary\r\n" +
                    "Content-Type: $mimeType\r\n\r\n"
                ).toByteArray(Charsets.UTF_8)
            val partFooter = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
            baos.write(partHeader)
            baos.write(file.readBytes())
            baos.write(partFooter)

            val body = baos.toByteArray().toRequestBody("multipart/related; boundary=$boundary".toMediaType())
            val req = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,webViewLink")
                .addHeader("Authorization", "Bearer $token")
                .post(body)
                .build()
            val (code, respBody) = executeWithRateLimitBackoff(req)
            if (code == 403) {
                error("Drive upload failed (HTTP 403). Re-connect Google OAuth in API & Account Hub to grant drive.file scope.")
            }
            if (code !in 200..299) {
                error("Google Drive upload error HTTP $code: ${respBody.take(180)}")
            }
            val parsed = runCatching { JSONObject(respBody) }.getOrNull()
            val fileId = parsed?.optString("id").orEmpty().ifBlank { "uploaded" }
            val link = parsed?.optString("webViewLink").orEmpty()
                .ifBlank { "https://drive.google.com/file/d/$fileId/view" }
            "Uploaded \"${file.name}\" to Google Drive\nLink: $link"
        }
    }

    suspend fun fetchLiveWeather(city: String): Result<LiveWeatherSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanCity = city.trim().ifBlank { "Kolkata" }
            val geoReq = Request.Builder()
                .url("https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(cleanCity, "UTF-8")}&count=1")
                .build()
            val (geoCode, geoBody) = executeWithRateLimitBackoff(geoReq)
            if (geoCode !in 200..299) error("Geocoding failed (HTTP $geoCode)")
            val first = JSONObject(geoBody).optJSONArray("results")?.optJSONObject(0)
                ?: error("Location '$cleanCity' not found.")
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", cleanCity)

            val weatherReq = Request.Builder()
                .url("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true")
                .build()
            val (wCode, wBody) = executeWithRateLimitBackoff(weatherReq)
            if (wCode !in 200..299) error("Weather forecast failed (HTTP $wCode)")
            val cw = JSONObject(wBody).getJSONObject("current_weather")
            val temp = cw.optDouble("temperature", 0.0)
            val wind = cw.optDouble("windspeed", 0.0)
            LiveWeatherSummary(
                city = resolvedName,
                temperatureC = temp,
                windKmh = wind,
                summary = "$resolvedName: ${temp}°C, wind ${wind} km/h"
            )
        }
    }

    private suspend fun fetchGoogleUserEmail(accessToken: String): String? {
        val req = Request.Builder()
            .url("https://www.googleapis.com/oauth2/v2/userinfo")
            .addHeader("Authorization", "Bearer $accessToken")
            .build()
        val (code, body) = executeWithRateLimitBackoff(req)
        if (code !in 200..299) return null
        return JSONObject(body).optString("email").takeIf { it.isNotBlank() }
    }

    suspend fun executeWithRateLimitBackoff(
        request: Request,
        maxRetries: Int = 2
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        var attempt = 0
        var delayMs = 600L
        var lastStatus = 500
        var lastBody = ""
        while (attempt <= maxRetries) {
            val response = httpClient.newCall(request).execute()
            val status = response.code
            val bodyStr = response.body?.string().orEmpty()
            val retryAfterSec = response.header("Retry-After")?.toLongOrNull()
            response.close()
            lastStatus = status
            lastBody = bodyStr

            val shouldRetry = (status == 429 || status == 503) && attempt < maxRetries
            if (!shouldRetry) return@withContext status to bodyStr
            val waitMs = ((retryAfterSec ?: 1L) * 1000L).coerceIn(delayMs, 4000L)
            delay(waitMs)
            attempt++
            delayMs *= 2
        }
        lastStatus to lastBody
    }
}

object AccountManagementAssistant {
    val SUPPORTED_GUIDES: List<AccountLifecycleGuide> = listOf(
        AccountLifecycleGuide(
            serviceId = "google",
            serviceName = "Google & Gmail",
            officialDeactivateUrl = "https://myaccount.google.com/data-and-privacy",
            officialDeleteUrl = "https://myaccount.google.com/deleteaccount",
            backupExportNote = "Download Gmail, Drive, Photos, and Calendar archives via Google Takeout before deletion.",
            consequences = listOf(
                "Permanent loss of Gmail address, Drive files, Google Photos, and Calendar events.",
                "Android Play Store purchases, subscriptions, and connected third-party logins stop working.",
                "ULTRON Google OAuth tokens must be revoked and disconnected separately."
            ),
            steps = listOf(
                "1. Export your data using Google Takeout.",
                "2. Review connected third-party apps and subscriptions.",
                "3. Open official Google Account Data & Privacy settings and verify identity via Google OTP/password.",
                "4. Disconnect Google OAuth inside ULTRON API & Account Hub."
            )
        ),
        AccountLifecycleGuide(
            serviceId = "instagram",
            serviceName = "Instagram (Meta Accounts Center)",
            officialDeactivateUrl = "https://accountscenter.instagram.com/personal_info/account_ownership_and_control/deletion_and_deactivation/",
            officialDeleteUrl = "https://accountscenter.instagram.com/personal_info/account_ownership_and_control/deletion_and_deactivation/",
            backupExportNote = "Request your Instagram data archive in Accounts Center -> Your information and permissions.",
            consequences = listOf(
                "Temporary deactivation hides your profile, reels, and comments until you log back in.",
                "Permanent deletion removes photos, reels, followers, and DM history after Meta's grace period."
            ),
            steps = listOf(
                "1. Open Meta Accounts Center -> Personal details -> Account ownership and control.",
                "2. Choose Deactivate account (reversible) or Delete account (permanent after grace window).",
                "3. Complete Meta's official password/2FA prompt directly inside Instagram or browser."
            )
        ),
        AccountLifecycleGuide(
            serviceId = "facebook",
            serviceName = "Facebook (Meta Accounts Center)",
            officialDeactivateUrl = "https://accountscenter.facebook.com/personal_info/account_ownership_and_control/deletion_and_deactivation/",
            officialDeleteUrl = "https://accountscenter.facebook.com/personal_info/account_ownership_and_control/deletion_and_deactivation/",
            backupExportNote = "Download your Facebook profile, posts, and Messenger history from Accounts Center before removal.",
            consequences = listOf(
                "Messenger access and third-party apps linked with Facebook Login may stop working.",
                "Permanent deletion cannot be reversed once Meta's recovery period expires."
            ),
            steps = listOf(
                "1. Download a copy of your Facebook information.",
                "2. Open Meta Accounts Center -> Deactivation or deletion.",
                "3. Authenticate directly with Meta (ULTRON never bypasses passwords or 2FA)."
            )
        ),
        AccountLifecycleGuide(
            serviceId = "whatsapp",
            serviceName = "WhatsApp",
            officialDeactivateUrl = "https://www.whatsapp.com/legal/",
            officialDeleteUrl = "https://faq.whatsapp.com/2138577903196467",
            backupExportNote = "Export important chats or confirm Google Drive chat backup before deleting your WhatsApp account.",
            consequences = listOf(
                "Erases message history, Google Drive backup, and removes you from all WhatsApp groups.",
                "Action is immediate and cannot be undone."
            ),
            steps = listOf(
                "1. Open WhatsApp -> Settings -> Account -> Delete account.",
                "2. Verify your phone number directly inside WhatsApp."
            )
        )
    )

    fun openAndroidSystemAccounts(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_SYNC_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            }.getOrDefault(false)
        }
    }

    fun openAppPrivacyPermissions(context: Context, packageName: String = context.packageName): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
