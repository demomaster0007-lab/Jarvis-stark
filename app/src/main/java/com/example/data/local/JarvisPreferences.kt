package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_settings")

data class JarvisSettings(
    val aiLanguage: String = "auto",           // "auto" | "en" | "bn" | "hi"
    val voiceLanguage: String = "en-GB",       // "en-GB" | "en-IN" | "en-US" | "bn-IN" | "hi-IN"
    val selectedVoiceName: String = "",
    val speechSpeed: Float = 1.0f,
    val speechPitch: Float = 0.94f,            // Calm, natural studio pitch
    val voiceVolume: Float = 1.0f,
    val autoSpeakReplies: Boolean = true,
    val continuousListening: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val wakeWordPhrase: String = "Hey Ultron",
    val announceNotifications: Boolean = false,
    val blockOtpAloud: Boolean = true,
    val mutedPackages: Set<String> = emptySet(),
    val visualEffects: String = "FULL",        // "FULL" | "BALANCED" | "MINIMAL"
    val preferredModel: String = "gemini-4-hydrogen", // "gemini-4-hydrogen" | "gemini-3.5-flash-lite" | "gemini-3.8-flash"
    val homeAssistantUrl: String = "",
    val homeAssistantToken: String = "",
    val preferredAddressTitle: String = "sir",
    val lastMicAccessTime: Long = 0L,
    val avatarStyle: String = "AVATAR_MALE",   // "AVATAR_MALE" | "AVATAR_FEMALE" | "CORE"
    val hudTheme: String = "CYAN",             // "CYAN" | "CRIMSON" | "AMBER" | "EMERALD"
    val cinematicStartup: Boolean = true,
    val proactiveEnabled: Boolean = true,
    val wakeSensitivity: Float = 0.7f,
    val wakeListeningMode: String = "SCREEN_ON", // "SCREEN_ON" | "ALWAYS" | "CHARGING" | "MANUAL_PRIVACY"
    val wakePrivacyMuted: Boolean = false,
    val bargeInEnabled: Boolean = true,
    val focusModeEnabled: Boolean = false
)

class JarvisPreferences(private val context: Context) {
    private object Keys {
        val AI_LANGUAGE = stringPreferencesKey("ai_language")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val SELECTED_VOICE = stringPreferencesKey("selected_voice")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val CONTINUOUS_LISTENING = booleanPreferencesKey("continuous_listening")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_PHRASE = stringPreferencesKey("wake_word_phrase")
        val ANNOUNCE_NOTIFICATIONS = booleanPreferencesKey("announce_notifications")
        val BLOCK_OTP_ALOUD = booleanPreferencesKey("block_otp_aloud")
        val MUTED_PACKAGES = stringSetPreferencesKey("muted_packages")
        val VISUAL_EFFECTS = stringPreferencesKey("visual_effects")
        val PREFERRED_MODEL = stringPreferencesKey("preferred_model")
        val HA_URL = stringPreferencesKey("ha_url")
        val HA_TOKEN = stringPreferencesKey("ha_token")
        val ADDRESS_TITLE = stringPreferencesKey("address_title")
        val LAST_MIC_ACCESS = longPreferencesKey("last_mic_access")
        val AVATAR_STYLE = stringPreferencesKey("avatar_style")
        val HUD_THEME = stringPreferencesKey("hud_theme")
        val CINEMATIC_STARTUP = booleanPreferencesKey("cinematic_startup")
        val PROACTIVE_ENABLED = booleanPreferencesKey("proactive_enabled")
        val WAKE_SENSITIVITY = floatPreferencesKey("wake_sensitivity")
        val WAKE_LISTENING_MODE = stringPreferencesKey("wake_listening_mode")
        val WAKE_PRIVACY_MUTED = booleanPreferencesKey("wake_privacy_muted")
        val BARGE_IN_ENABLED = booleanPreferencesKey("barge_in_enabled")
        val FOCUS_MODE = booleanPreferencesKey("focus_mode")
    }

    private fun decode(p: Preferences): JarvisSettings = JarvisSettings(
        aiLanguage = p[Keys.AI_LANGUAGE] ?: "auto",
        voiceLanguage = p[Keys.VOICE_LANGUAGE] ?: "en-GB",
        selectedVoiceName = p[Keys.SELECTED_VOICE] ?: "",
        speechSpeed = p[Keys.SPEECH_SPEED] ?: 1.0f,
        speechPitch = p[Keys.SPEECH_PITCH] ?: 0.94f,
        voiceVolume = p[Keys.VOICE_VOLUME] ?: 1.0f,
        autoSpeakReplies = p[Keys.AUTO_SPEAK] ?: true,
        continuousListening = p[Keys.CONTINUOUS_LISTENING] ?: false,
        wakeWordEnabled = p[Keys.WAKE_WORD_ENABLED] ?: false,
        wakeWordPhrase = p[Keys.WAKE_WORD_PHRASE] ?: "Hey Ultron",
        announceNotifications = p[Keys.ANNOUNCE_NOTIFICATIONS] ?: false,
        blockOtpAloud = p[Keys.BLOCK_OTP_ALOUD] ?: true,
        mutedPackages = p[Keys.MUTED_PACKAGES] ?: emptySet(),
        visualEffects = p[Keys.VISUAL_EFFECTS] ?: "FULL",
        preferredModel = p[Keys.PREFERRED_MODEL] ?: "gemini-4-hydrogen",
        homeAssistantUrl = p[Keys.HA_URL] ?: "",
        homeAssistantToken = p[Keys.HA_TOKEN] ?: "",
        preferredAddressTitle = p[Keys.ADDRESS_TITLE] ?: "sir",
        lastMicAccessTime = p[Keys.LAST_MIC_ACCESS] ?: 0L,
        avatarStyle = p[Keys.AVATAR_STYLE] ?: "AVATAR_MALE",
        hudTheme = p[Keys.HUD_THEME] ?: "CYAN",
        cinematicStartup = p[Keys.CINEMATIC_STARTUP] ?: true,
        proactiveEnabled = p[Keys.PROACTIVE_ENABLED] ?: true,
        wakeSensitivity = p[Keys.WAKE_SENSITIVITY] ?: 0.7f,
        wakeListeningMode = p[Keys.WAKE_LISTENING_MODE] ?: "SCREEN_ON",
        wakePrivacyMuted = p[Keys.WAKE_PRIVACY_MUTED] ?: false,
        bargeInEnabled = p[Keys.BARGE_IN_ENABLED] ?: true,
        focusModeEnabled = p[Keys.FOCUS_MODE] ?: false
    )

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map(::decode)

    suspend fun current(): JarvisSettings = settingsFlow.first()

    suspend fun update(transform: (JarvisSettings) -> JarvisSettings) {
        context.jarvisDataStore.edit { p ->
            val next = transform(decode(p))
            p[Keys.AI_LANGUAGE] = next.aiLanguage
            p[Keys.VOICE_LANGUAGE] = next.voiceLanguage
            p[Keys.SELECTED_VOICE] = next.selectedVoiceName
            p[Keys.SPEECH_SPEED] = next.speechSpeed
            p[Keys.SPEECH_PITCH] = next.speechPitch
            p[Keys.VOICE_VOLUME] = next.voiceVolume
            p[Keys.AUTO_SPEAK] = next.autoSpeakReplies
            p[Keys.CONTINUOUS_LISTENING] = next.continuousListening
            p[Keys.WAKE_WORD_ENABLED] = next.wakeWordEnabled
            p[Keys.WAKE_WORD_PHRASE] = next.wakeWordPhrase
            p[Keys.ANNOUNCE_NOTIFICATIONS] = next.announceNotifications
            p[Keys.BLOCK_OTP_ALOUD] = next.blockOtpAloud
            p[Keys.MUTED_PACKAGES] = next.mutedPackages
            p[Keys.VISUAL_EFFECTS] = next.visualEffects
            p[Keys.PREFERRED_MODEL] = next.preferredModel
            p[Keys.HA_URL] = next.homeAssistantUrl
            p[Keys.HA_TOKEN] = next.homeAssistantToken
            p[Keys.ADDRESS_TITLE] = next.preferredAddressTitle
            p[Keys.LAST_MIC_ACCESS] = next.lastMicAccessTime
            p[Keys.AVATAR_STYLE] = next.avatarStyle
            p[Keys.HUD_THEME] = next.hudTheme
            p[Keys.CINEMATIC_STARTUP] = next.cinematicStartup
            p[Keys.PROACTIVE_ENABLED] = next.proactiveEnabled
            p[Keys.WAKE_SENSITIVITY] = next.wakeSensitivity
            p[Keys.WAKE_LISTENING_MODE] = next.wakeListeningMode
            p[Keys.WAKE_PRIVACY_MUTED] = next.wakePrivacyMuted
            p[Keys.BARGE_IN_ENABLED] = next.bargeInEnabled
            p[Keys.FOCUS_MODE] = next.focusModeEnabled
        }
    }

    suspend fun toggleMutedPackage(packageName: String) {
        update { s ->
            val next = if (packageName in s.mutedPackages) s.mutedPackages - packageName else s.mutedPackages + packageName
            s.copy(mutedPackages = next)
        }
    }
}
