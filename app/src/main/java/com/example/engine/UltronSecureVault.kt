package com.example.engine

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware/Keystore-backed encrypted credential & token vault.
 * Uses AndroidKeyStore AES-256-GCM on Android devices. Under JVM unit/Robolectric tests
 * where AndroidKeyStore is unavailable, uses an ephemeral in-process AES-256 key so crypto
 * integrity is still exercised without persisting plaintext secrets.
 */
class UltronSecureVault(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "ultron_secure_vault"
        private const val KEY_ALIAS = "ultron_vault_master_key_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12

        // Keys used across ULTRON systems (never stored in DataStore or Room)
        const val KEY_EXTERNAL_AI_API_KEY = "external_ai_api_key"
        const val KEY_HOME_ASSISTANT_TOKEN = "home_assistant_token"
        const val KEY_OAUTH_GOOGLE_ACCESS = "oauth_google_access"
        const val KEY_OAUTH_GOOGLE_REFRESH = "oauth_google_refresh"
        const val KEY_OAUTH_GOOGLE_CLIENT_ID = "oauth_google_client_id"
        const val KEY_OAUTH_META_ACCESS = "oauth_meta_access"
        const val KEY_OAUTH_META_APP_ID = "oauth_meta_app_id"
        const val KEY_OPENWEATHER_API_KEY = "openweather_api_key"
        const val KEY_PKCE_STATE = "oauth_pkce_state"
        const val KEY_PKCE_VERIFIER = "oauth_pkce_verifier"
        const val KEY_PKCE_PROVIDER = "oauth_pkce_provider"
        const val KEY_PKCE_CLIENT_ID = "oauth_pkce_client_id"
        const val KEY_PKCE_TOKEN_URL = "oauth_pkce_token_url"

        @Volatile
        private var testFallbackKey: SecretKey? = null
    }

    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    val isHardwareKeystoreActive: Boolean
        get() = runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            true
        }.getOrDefault(false)

    private fun getOrCreateKey(): SecretKey {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
            keyStore.load(null)
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val specBuilder = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
            keyGen.init(specBuilder.build())
            return keyGen.generateKey()
        }

        // Robolectric/JVM test fallback when AndroidKeyStore provider is not registered
        val isUnitTest = Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
            System.getProperty("java.vm.name")?.contains("HotSpot", ignoreCase = true) == true
        if (!isUnitTest) {
            throw SecurityException("AndroidKeyStore is unavailable on this device; refusing plaintext storage.")
        }
        return testFallbackKey ?: synchronized(this) {
            testFallbackKey ?: ByteArray(32).let { bytes ->
                SecureRandom().nextBytes(bytes)
                SecretKeySpec(bytes, "AES").also { testFallbackKey = it }
            }
        }
    }

    fun putSecret(key: String, plaintext: String): Boolean {
        val clean = plaintext.trim()
        if (clean.isEmpty()) {
            removeSecret(key)
            return true
        }
        return runCatching {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
            prefs.edit().putString("enc_$key", encoded).apply()
            true
        }.getOrDefault(false)
    }

    fun getSecret(key: String): String? {
        val raw = prefs.getString("enc_$key", null) ?: return null
        val parts = raw.split(":", limit = 2)
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            if (iv.size != GCM_IV_BYTES) return null
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }

    fun hasSecret(key: String): Boolean = !getSecret(key).isNullOrBlank()

    fun removeSecret(key: String) {
        prefs.edit().remove("enc_$key").apply()
    }

    fun listStoredKeys(): List<String> =
        prefs.all.keys.filter { it.startsWith("enc_") }.map { it.removePrefix("enc_") }.sorted()

    fun clearAllSecrets() {
        prefs.edit().clear().apply()
    }
}

object UltronSecretSanitizer {
    private val secretPatterns = listOf(
        Regex("""\bsk-[A-Za-z0-9_\-]{16,}\b"""),
        Regex("""\bAIza[0-9A-Za-z\-_]{24,}\b"""),
        Regex("""\bgh[pousr]_[A-Za-z0-9]{20,}\b"""),
        Regex("""\bya29\.[0-9A-Za-z\-_]{20,}\b"""),
        Regex("""\bEAA[A-Za-z0-9]{24,}\b"""),
        Regex("""\bBearer\s+[A-Za-z0-9\-_.=]{16,}\b""", RegexOption.IGNORE_CASE),
        Regex("""-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----""")
    )

    private val sensitivePhraseHints = listOf(
        "password is", "my password", "pin code is", "atm pin", "cvv",
        "secret key is", "api key is", "otp is", "2fa code", "recovery phrase",
        "seed phrase"
    )

    fun containsSensitiveSecret(input: String): Boolean {
        val text = input.trim()
        if (text.isEmpty()) return false
        if (secretPatterns.any { it.containsMatchIn(text) }) return true
        val lower = text.lowercase()
        return sensitivePhraseHints.any { lower.contains(it) }
    }

    fun redactSecrets(input: String): String {
        var sanitized = input
        secretPatterns.forEach { regex ->
            sanitized = regex.replace(sanitized, "[REDACTED_SECRET]")
        }
        return sanitized
    }
}
