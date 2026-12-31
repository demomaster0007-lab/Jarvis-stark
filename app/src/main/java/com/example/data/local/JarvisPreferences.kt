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
    val avatarStyle: String = "AVATAR_ULTRON_3D", // AVATAR_ULTRON_3D | AVATAR_MALE | AVATAR_FEMALE | AVATAR_ANDROID | AVATAR_HOLO | CORE | CUSTOM
    val avatarEyeColor: String = "CYAN",          // CYAN | CRIMSON | EMERALD | AMBER | ICE
    val customAvatarUri: String = "",
    val avatarScale: Float = 1.0f,
    val hudTheme: String = "CYAN",             // "CYAN" | "CRIMSON" | "AMBER" | "EMERALD"
    val cinematicStartup: Boolean = true,
    val proactiveEnabled: Boolean = true,
    val wakeSensitivity: Float = 0.7f,
    val wakeListeningMode: String = "SCREEN_ON", // "SCREEN_ON" | "ALWAYS" | "CHARGING" | "MANUAL_PRIVACY"
    val wakePrivacyMuted: Boolean = false,
    val bargeInEnabled: Boolean = true,
    val focusModeEnabled: Boolean = false,
    val autoSnapEnabled: Boolean = false,
    val backgroundPlaybackOnMinimize: Boolean = true,
    val keepAudioOnClose: Boolean = false,
    val windowAnimationsEnabled: Boolean = true,
    val animationIntensity: String = "BALANCED", // "MINIMAL" | "BALANCED" | "CINEMATIC"
    val reducedMotion: Boolean = false,
    val highContrastMode: Boolean = false,
    val uiScale: Float = 1.0f,
    val soundEffectsEnabled: Boolean = false,
    val arcReactorConfigJson: String = "",
    val arcReactorPresetsJson: String = "",
    val floatingAvatarEnabled: Boolean = false,
    val activeThemeJson: String = "",
    val customThemesJson: String = "",
    val favoriteThemeIds: Set<String> = emptySet(),
    val recentThemeIds: String = "",
    val themeSyncAvatar: Boolean = true,
    val themeSyncReactor: Boolean = true,
    val workspaceNamesCsv: String = "Workspace 1,Workspace 2,Workspace 3",
    val quietHoursEnabled: Boolean = false,
    val quietHoursStart: String = "23:00",
    val quietHoursEnd: String = "07:00",
    val notificationBlockedKeywords: String = "",
    val notificationPriorityKeywords: String = "urgent,otp,delivery,meeting,call",
    val persistClipboardHistory: Boolean = true,
    val operatingMode: String = "STANDARD", // "STANDARD" | "ADVANCED" | "ROOT"
    val rootOptInConfirmed: Boolean = false,
    val externalAiProviderType: String = "GEMINI_FIREBASE", // "GEMINI_FIREBASE" | "OPENAI_COMPATIBLE" | "OLLAMA_LOCAL"
    val externalAiEndpoint: String = "",
    val externalAiModel: String = "",
    val voiceStreamInterruptible: Boolean = true,
    val cloudMemorySyncEnabled: Boolean = false,
    val lastOAuthRedirectAt: Long = 0L,
    // Desktop Operating Environment Preferences
    val bootIntoDesktop: Boolean = false,
    val taskbarPosition: String = "BOTTOM", // "BOTTOM" | "TOP" | "LEFT" | "RIGHT"
    val taskbarAutoHide: Boolean = false,
    val taskbarSizeMode: String = "STANDARD", // "COMPACT" | "STANDARD" | "LARGE"
    val taskbarLightMode: Boolean = false,
    val taskbarPinnedCsv: String = "FILE_EXPLORER,WEB_BROWSER,AI_MUSIC_STUDIO,UNIVERSAL_SEARCH,SYSTEM_INFO",
    val desktopIconSize: String = "MEDIUM", // "SMALL" | "MEDIUM" | "LARGE"
    val desktopGridAutoAlign: Boolean = true,
    val startMenuLayout: String = "WINDOWS_11", // "WINDOWS_11" | "COMPACT_LIST" | "ULTRON_HUD"
    val startMenuPinnedAppsCsv: String = "",
    val iconPackStyle: String = "ULTRON_HOLO", // "ULTRON_HOLO" | "WINDOWS_FLUENT" | "MINIMAL_LINE" | "METALLIC_MONO"
    val desktopFontId: String = "ULTRON_SCIFI", // "ULTRON_SCIFI" | "FLUENT_INTER" | "GEOMETRIC_JAKARTA" | "MONO_DEV"
    val keyboardShortcutsJson: String = "",
    val externalDisplayConfigJson: String = "",
    val safRootsJson: String = "",
    val assistantSetupCompleted: Boolean = false,
    val assistantAllowScreenContext: Boolean = false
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
        val AVATAR_EYE_COLOR = stringPreferencesKey("avatar_eye_color")
        val CUSTOM_AVATAR_URI = stringPreferencesKey("custom_avatar_uri")
        val AVATAR_SCALE = floatPreferencesKey("avatar_scale")
        val HUD_THEME = stringPreferencesKey("hud_theme")
        val CINEMATIC_STARTUP = booleanPreferencesKey("cinematic_startup")
        val PROACTIVE_ENABLED = booleanPreferencesKey("proactive_enabled")
        val WAKE_SENSITIVITY = floatPreferencesKey("wake_sensitivity")
        val WAKE_LISTENING_MODE = stringPreferencesKey("wake_listening_mode")
        val WAKE_PRIVACY_MUTED = booleanPreferencesKey("wake_privacy_muted")
        val BARGE_IN_ENABLED = booleanPreferencesKey("barge_in_enabled")
        val FOCUS_MODE = booleanPreferencesKey("focus_mode")
        val AUTO_SNAP_ENABLED = booleanPreferencesKey("auto_snap_enabled")
        val BG_PLAYBACK_ON_MIN = booleanPreferencesKey("bg_playback_on_minimize")
        val KEEP_AUDIO_ON_CLOSE = booleanPreferencesKey("keep_audio_on_close")
        val WINDOW_ANIMATIONS = booleanPreferencesKey("window_animations_enabled")
        val ANIMATION_INTENSITY = stringPreferencesKey("animation_intensity")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val HIGH_CONTRAST_MODE = booleanPreferencesKey("high_contrast_mode")
        val UI_SCALE = floatPreferencesKey("ui_scale")
        val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
        val ARC_REACTOR_CONFIG = stringPreferencesKey("arc_reactor_config_json")
        val ARC_REACTOR_PRESETS = stringPreferencesKey("arc_reactor_presets_json")
        val FLOATING_AVATAR_ENABLED = booleanPreferencesKey("floating_avatar_enabled")
        val ACTIVE_THEME_JSON = stringPreferencesKey("active_theme_json")
        val CUSTOM_THEMES_JSON = stringPreferencesKey("custom_themes_json")
        val FAVORITE_THEME_IDS = stringSetPreferencesKey("favorite_theme_ids")
        val RECENT_THEME_IDS = stringPreferencesKey("recent_theme_ids")
        val THEME_SYNC_AVATAR = booleanPreferencesKey("theme_sync_avatar")
        val THEME_SYNC_REACTOR = booleanPreferencesKey("theme_sync_reactor")
        val WORKSPACE_NAMES_CSV = stringPreferencesKey("workspace_names_csv")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_START = stringPreferencesKey("quiet_hours_start")
        val QUIET_HOURS_END = stringPreferencesKey("quiet_hours_end")
        val NOTIF_BLOCKED_KEYWORDS = stringPreferencesKey("notif_blocked_keywords")
        val NOTIF_PRIORITY_KEYWORDS = stringPreferencesKey("notif_priority_keywords")
        val PERSIST_CLIPBOARD = booleanPreferencesKey("persist_clipboard_history")
        val OPERATING_MODE = stringPreferencesKey("operating_mode")
        val ROOT_OPT_IN_CONFIRMED = booleanPreferencesKey("root_opt_in_confirmed")
        val EXTERNAL_AI_PROVIDER = stringPreferencesKey("external_ai_provider")
        val EXTERNAL_AI_ENDPOINT = stringPreferencesKey("external_ai_endpoint")
        val EXTERNAL_AI_MODEL = stringPreferencesKey("external_ai_model")
        val VOICE_STREAM_INTERRUPTIBLE = booleanPreferencesKey("voice_stream_interruptible")
        val CLOUD_MEMORY_SYNC = booleanPreferencesKey("cloud_memory_sync")
        val LAST_OAUTH_REDIRECT = longPreferencesKey("last_oauth_redirect")
        val BOOT_INTO_DESKTOP = booleanPreferencesKey("boot_into_desktop")
        val TASKBAR_POSITION = stringPreferencesKey("taskbar_position")
        val TASKBAR_AUTO_HIDE = booleanPreferencesKey("taskbar_auto_hide")
        val TASKBAR_SIZE_MODE = stringPreferencesKey("taskbar_size_mode")
        val TASKBAR_LIGHT_MODE = booleanPreferencesKey("taskbar_light_mode")
        val TASKBAR_PINNED_CSV = stringPreferencesKey("taskbar_pinned_csv")
        val DESKTOP_ICON_SIZE = stringPreferencesKey("desktop_icon_size")
        val DESKTOP_GRID_AUTO_ALIGN = booleanPreferencesKey("desktop_grid_auto_align")
        val START_MENU_LAYOUT = stringPreferencesKey("start_menu_layout")
        val START_MENU_PINNED_APPS_CSV = stringPreferencesKey("start_menu_pinned_apps_csv")
        val ICON_PACK_STYLE = stringPreferencesKey("icon_pack_style")
        val DESKTOP_FONT_ID = stringPreferencesKey("desktop_font_id")
        val KEYBOARD_SHORTCUTS_JSON = stringPreferencesKey("keyboard_shortcuts_json")
        val EXTERNAL_DISPLAY_CONFIG_JSON = stringPreferencesKey("external_display_config_json")
        val SAF_ROOTS_JSON = stringPreferencesKey("saf_roots_json")
        val ASSISTANT_SETUP_COMPLETED = booleanPreferencesKey("assistant_setup_completed")
        val ASSISTANT_ALLOW_SCREEN_CONTEXT = booleanPreferencesKey("assistant_allow_screen_context")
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
        avatarStyle = p[Keys.AVATAR_STYLE] ?: "AVATAR_ULTRON_3D",
        avatarEyeColor = p[Keys.AVATAR_EYE_COLOR] ?: "CYAN",
        customAvatarUri = p[Keys.CUSTOM_AVATAR_URI] ?: "",
        avatarScale = p[Keys.AVATAR_SCALE] ?: 1.0f,
        hudTheme = p[Keys.HUD_THEME] ?: "CYAN",
        cinematicStartup = p[Keys.CINEMATIC_STARTUP] ?: true,
        proactiveEnabled = p[Keys.PROACTIVE_ENABLED] ?: true,
        wakeSensitivity = p[Keys.WAKE_SENSITIVITY] ?: 0.7f,
        wakeListeningMode = p[Keys.WAKE_LISTENING_MODE] ?: "SCREEN_ON",
        wakePrivacyMuted = p[Keys.WAKE_PRIVACY_MUTED] ?: false,
        bargeInEnabled = p[Keys.BARGE_IN_ENABLED] ?: true,
        focusModeEnabled = p[Keys.FOCUS_MODE] ?: false,
        autoSnapEnabled = p[Keys.AUTO_SNAP_ENABLED] ?: false,
        backgroundPlaybackOnMinimize = p[Keys.BG_PLAYBACK_ON_MIN] ?: true,
        keepAudioOnClose = p[Keys.KEEP_AUDIO_ON_CLOSE] ?: false,
        windowAnimationsEnabled = p[Keys.WINDOW_ANIMATIONS] ?: true,
        animationIntensity = p[Keys.ANIMATION_INTENSITY] ?: "BALANCED",
        reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
        highContrastMode = p[Keys.HIGH_CONTRAST_MODE] ?: false,
        uiScale = p[Keys.UI_SCALE] ?: 1.0f,
        soundEffectsEnabled = p[Keys.SOUND_EFFECTS_ENABLED] ?: false,
        arcReactorConfigJson = p[Keys.ARC_REACTOR_CONFIG] ?: "",
        arcReactorPresetsJson = p[Keys.ARC_REACTOR_PRESETS] ?: "",
        floatingAvatarEnabled = p[Keys.FLOATING_AVATAR_ENABLED] ?: false,
        activeThemeJson = p[Keys.ACTIVE_THEME_JSON] ?: "",
        customThemesJson = p[Keys.CUSTOM_THEMES_JSON] ?: "",
        favoriteThemeIds = p[Keys.FAVORITE_THEME_IDS] ?: emptySet(),
        recentThemeIds = p[Keys.RECENT_THEME_IDS] ?: "",
        themeSyncAvatar = p[Keys.THEME_SYNC_AVATAR] ?: true,
        themeSyncReactor = p[Keys.THEME_SYNC_REACTOR] ?: true,
        workspaceNamesCsv = p[Keys.WORKSPACE_NAMES_CSV] ?: "Workspace 1,Workspace 2,Workspace 3",
        quietHoursEnabled = p[Keys.QUIET_HOURS_ENABLED] ?: false,
        quietHoursStart = p[Keys.QUIET_HOURS_START] ?: "23:00",
        quietHoursEnd = p[Keys.QUIET_HOURS_END] ?: "07:00",
        notificationBlockedKeywords = p[Keys.NOTIF_BLOCKED_KEYWORDS] ?: "",
        notificationPriorityKeywords = p[Keys.NOTIF_PRIORITY_KEYWORDS] ?: "urgent,otp,delivery,meeting,call",
        persistClipboardHistory = p[Keys.PERSIST_CLIPBOARD] ?: true,
        operatingMode = p[Keys.OPERATING_MODE] ?: "STANDARD",
        rootOptInConfirmed = p[Keys.ROOT_OPT_IN_CONFIRMED] ?: false,
        externalAiProviderType = p[Keys.EXTERNAL_AI_PROVIDER] ?: "GEMINI_FIREBASE",
        externalAiEndpoint = p[Keys.EXTERNAL_AI_ENDPOINT] ?: "",
        externalAiModel = p[Keys.EXTERNAL_AI_MODEL] ?: "",
        voiceStreamInterruptible = p[Keys.VOICE_STREAM_INTERRUPTIBLE] ?: true,
        cloudMemorySyncEnabled = p[Keys.CLOUD_MEMORY_SYNC] ?: false,
        lastOAuthRedirectAt = p[Keys.LAST_OAUTH_REDIRECT] ?: 0L,
        bootIntoDesktop = p[Keys.BOOT_INTO_DESKTOP] ?: false,
        taskbarPosition = p[Keys.TASKBAR_POSITION] ?: "BOTTOM",
        taskbarAutoHide = p[Keys.TASKBAR_AUTO_HIDE] ?: false,
        taskbarSizeMode = p[Keys.TASKBAR_SIZE_MODE] ?: "STANDARD",
        taskbarLightMode = p[Keys.TASKBAR_LIGHT_MODE] ?: false,
        taskbarPinnedCsv = p[Keys.TASKBAR_PINNED_CSV] ?: "FILE_EXPLORER,WEB_BROWSER,AI_MUSIC_STUDIO,UNIVERSAL_SEARCH,SYSTEM_INFO",
        desktopIconSize = p[Keys.DESKTOP_ICON_SIZE] ?: "MEDIUM",
        desktopGridAutoAlign = p[Keys.DESKTOP_GRID_AUTO_ALIGN] ?: true,
        startMenuLayout = p[Keys.START_MENU_LAYOUT] ?: "WINDOWS_11",
        startMenuPinnedAppsCsv = p[Keys.START_MENU_PINNED_APPS_CSV] ?: "",
        iconPackStyle = p[Keys.ICON_PACK_STYLE] ?: "ULTRON_HOLO",
        desktopFontId = p[Keys.DESKTOP_FONT_ID] ?: "ULTRON_SCIFI",
        keyboardShortcutsJson = p[Keys.KEYBOARD_SHORTCUTS_JSON] ?: "",
        externalDisplayConfigJson = p[Keys.EXTERNAL_DISPLAY_CONFIG_JSON] ?: "",
        safRootsJson = p[Keys.SAF_ROOTS_JSON] ?: "",
        assistantSetupCompleted = p[Keys.ASSISTANT_SETUP_COMPLETED] ?: false,
        assistantAllowScreenContext = p[Keys.ASSISTANT_ALLOW_SCREEN_CONTEXT] ?: false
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
            p[Keys.AVATAR_EYE_COLOR] = next.avatarEyeColor
            p[Keys.CUSTOM_AVATAR_URI] = next.customAvatarUri
            p[Keys.AVATAR_SCALE] = next.avatarScale
            p[Keys.HUD_THEME] = next.hudTheme
            p[Keys.CINEMATIC_STARTUP] = next.cinematicStartup
            p[Keys.PROACTIVE_ENABLED] = next.proactiveEnabled
            p[Keys.WAKE_SENSITIVITY] = next.wakeSensitivity
            p[Keys.WAKE_LISTENING_MODE] = next.wakeListeningMode
            p[Keys.WAKE_PRIVACY_MUTED] = next.wakePrivacyMuted
            p[Keys.BARGE_IN_ENABLED] = next.bargeInEnabled
            p[Keys.FOCUS_MODE] = next.focusModeEnabled
            p[Keys.AUTO_SNAP_ENABLED] = next.autoSnapEnabled
            p[Keys.BG_PLAYBACK_ON_MIN] = next.backgroundPlaybackOnMinimize
            p[Keys.KEEP_AUDIO_ON_CLOSE] = next.keepAudioOnClose
            p[Keys.WINDOW_ANIMATIONS] = next.windowAnimationsEnabled
            p[Keys.ANIMATION_INTENSITY] = next.animationIntensity
            p[Keys.REDUCED_MOTION] = next.reducedMotion
            p[Keys.HIGH_CONTRAST_MODE] = next.highContrastMode
            p[Keys.UI_SCALE] = next.uiScale
            p[Keys.SOUND_EFFECTS_ENABLED] = next.soundEffectsEnabled
            p[Keys.ARC_REACTOR_CONFIG] = next.arcReactorConfigJson
            p[Keys.ARC_REACTOR_PRESETS] = next.arcReactorPresetsJson
            p[Keys.FLOATING_AVATAR_ENABLED] = next.floatingAvatarEnabled
            p[Keys.ACTIVE_THEME_JSON] = next.activeThemeJson
            p[Keys.CUSTOM_THEMES_JSON] = next.customThemesJson
            p[Keys.FAVORITE_THEME_IDS] = next.favoriteThemeIds
            p[Keys.RECENT_THEME_IDS] = next.recentThemeIds
            p[Keys.THEME_SYNC_AVATAR] = next.themeSyncAvatar
            p[Keys.THEME_SYNC_REACTOR] = next.themeSyncReactor
            p[Keys.WORKSPACE_NAMES_CSV] = next.workspaceNamesCsv
            p[Keys.QUIET_HOURS_ENABLED] = next.quietHoursEnabled
            p[Keys.QUIET_HOURS_START] = next.quietHoursStart
            p[Keys.QUIET_HOURS_END] = next.quietHoursEnd
            p[Keys.NOTIF_BLOCKED_KEYWORDS] = next.notificationBlockedKeywords
            p[Keys.NOTIF_PRIORITY_KEYWORDS] = next.notificationPriorityKeywords
            p[Keys.PERSIST_CLIPBOARD] = next.persistClipboardHistory
            p[Keys.OPERATING_MODE] = next.operatingMode
            p[Keys.ROOT_OPT_IN_CONFIRMED] = next.rootOptInConfirmed
            p[Keys.EXTERNAL_AI_PROVIDER] = next.externalAiProviderType
            p[Keys.EXTERNAL_AI_ENDPOINT] = next.externalAiEndpoint
            p[Keys.EXTERNAL_AI_MODEL] = next.externalAiModel
            p[Keys.VOICE_STREAM_INTERRUPTIBLE] = next.voiceStreamInterruptible
            p[Keys.CLOUD_MEMORY_SYNC] = next.cloudMemorySyncEnabled
            p[Keys.LAST_OAUTH_REDIRECT] = next.lastOAuthRedirectAt
            p[Keys.BOOT_INTO_DESKTOP] = next.bootIntoDesktop
            p[Keys.TASKBAR_POSITION] = next.taskbarPosition
            p[Keys.TASKBAR_AUTO_HIDE] = next.taskbarAutoHide
            p[Keys.TASKBAR_SIZE_MODE] = next.taskbarSizeMode
            p[Keys.TASKBAR_LIGHT_MODE] = next.taskbarLightMode
            p[Keys.TASKBAR_PINNED_CSV] = next.taskbarPinnedCsv
            p[Keys.DESKTOP_ICON_SIZE] = next.desktopIconSize
            p[Keys.DESKTOP_GRID_AUTO_ALIGN] = next.desktopGridAutoAlign
            p[Keys.START_MENU_LAYOUT] = next.startMenuLayout
            p[Keys.START_MENU_PINNED_APPS_CSV] = next.startMenuPinnedAppsCsv
            p[Keys.ICON_PACK_STYLE] = next.iconPackStyle
            p[Keys.DESKTOP_FONT_ID] = next.desktopFontId
            p[Keys.KEYBOARD_SHORTCUTS_JSON] = next.keyboardShortcutsJson
            p[Keys.EXTERNAL_DISPLAY_CONFIG_JSON] = next.externalDisplayConfigJson
            p[Keys.SAF_ROOTS_JSON] = next.safRootsJson
            p[Keys.ASSISTANT_SETUP_COMPLETED] = next.assistantSetupCompleted
            p[Keys.ASSISTANT_ALLOW_SCREEN_CONTEXT] = next.assistantAllowScreenContext
        }
    }

    suspend fun toggleMutedPackage(packageName: String) {
        update { s ->
            val next = if (packageName in s.mutedPackages) s.mutedPackages - packageName else s.mutedPackages + packageName
            s.copy(mutedPackages = next)
        }
    }
}
