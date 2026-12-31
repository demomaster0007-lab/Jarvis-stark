package com.example.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.net.URLEncoder

enum class AppSystemCategory(val label: String) {
    SETTINGS("Settings"),
    FILES("Files"),
    CAMERA("Camera"),
    GALLERY("Gallery"),
    CALCULATOR("Calculator"),
    CLOCK("Clock"),
    CALENDAR("Calendar"),
    CONTACTS("Contacts"),
    PHONE("Phone"),
    MESSAGES("Messages"),
    BROWSER("Browser"),
    MUSIC("Music"),
    VIDEO("Video"),
    DOWNLOADS("Downloads"),
    PLAY_STORE("Store"),
    SOCIAL("Social"),
    GAME("Games"),
    PRODUCTIVITY("Productivity"),
    SYSTEM_UTIL("System Utility"),
    OTHER("App")
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val launcherActivity: String = "",
    val isSystemApp: Boolean = false,
    val isPreinstalled: Boolean = false,
    val category: AppSystemCategory = AppSystemCategory.OTHER,
    val resizeMode: Int = 0,
    val supportsMultiWindowManifest: Boolean = true,
    val launchAvailable: Boolean = true
)

sealed interface LocalNativeCommand {
    data class OpenApp(val target: String) : LocalNativeCommand
    data class SetFlashlight(val turnOn: Boolean) : LocalNativeCommand
    data class AdjustVolume(val mode: String) : LocalNativeCommand // UP | DOWN | MUTE | MAX | %
    data class AdjustBrightness(val mode: String) : LocalNativeCommand // UP | DOWN | MAX | MIN | %
    data class SetTimer(val seconds: Int, val label: String) : LocalNativeCommand
    data class OpenSettingsPanel(val action: String, val label: String) : LocalNativeCommand
    data class MediaControl(val key: String) : LocalNativeCommand // PLAY_PAUSE | NEXT | PREVIOUS | STOP
    data class SearchYouTube(val query: String) : LocalNativeCommand
    data class SearchWeb(val query: String) : LocalNativeCommand
    data class ScrollScreen(val direction: String) : LocalNativeCommand // UP | DOWN | LEFT | RIGHT
    data class TapUiElement(val label: String) : LocalNativeCommand
    data class TypeUiText(val text: String) : LocalNativeCommand
    data class OpenFileCategory(val query: String) : LocalNativeCommand
    data class NavigateUltron(val route: String, val label: String) : LocalNativeCommand
    data class ControlFloatingPanel(val panel: String) : LocalNativeCommand
    data class SetHudTheme(val themeId: String) : LocalNativeCommand
    data class SetAvatarStyle(val styleId: String) : LocalNativeCommand
    data class ContextualFollowUp(val action: String) : LocalNativeCommand // REPEAT_LAST | CLOSE_LAST | OPEN_LAST
    data class AppSearchWorkflow(
        val appTarget: String,
        val query: String,
        val openResult: Boolean
    ) : LocalNativeCommand

    data object NavigateBack : LocalNativeCommand
    data object GoHomeScreen : LocalNativeCommand
    data object OpenRecents : LocalNativeCommand
    data object OpenNotificationsShade : LocalNativeCommand
    data object TakeScreenshot : LocalNativeCommand
    data object DeleteSelectedFile : LocalNativeCommand
    data object ReadTaskHistory : LocalNativeCommand
    data object ReadDeviceStatus : LocalNativeCommand
    data object CheckNotifications : LocalNativeCommand
    data object AnalyzeScreen : LocalNativeCommand
    data object FindDuplicates : LocalNativeCommand
    data object CancelActiveTask : LocalNativeCommand
    data object StopVoiceOutput : LocalNativeCommand

    // AI Music, Video Theater, Universal Search, Internal Browser & Floating Windows
    data class GenerateAiMusic(val prompt: String, val instrumental: Boolean = false) : LocalNativeCommand
    data class PlayMusicQuery(val query: String, val keepBackground: Boolean = false) : LocalNativeCommand
    data class MediaSessionAction(val target: String, val action: String) : LocalNativeCommand // target: MUSIC|VIDEO|MEDIA_WINDOW|BROWSER|SEARCH|STUDIO
    data class SearchAndPlayVideo(val query: String) : LocalNativeCommand
    data class PlaySearchResultIndex(val index: Int) : LocalNativeCommand
    data class UniversalSearchCommand(val query: String, val forcedIntent: SearchIntentType? = null) : LocalNativeCommand
    data class OpenInternalBrowser(val urlOrQuery: String = "") : LocalNativeCommand
    data object SaveCurrentSong : LocalNativeCommand
    data object ShowRecentSearches : LocalNativeCommand

    // Autonomous Multi-Step & Deep App Control Commands
    data class CompoundFileRenameAndPlay(
        val searchQuery: String,
        val newName: String?,
        val mediaHint: String = "VIDEO"
    ) : LocalNativeCommand
    data class SocialPostInteraction(val action: String, val appHint: String = "") : LocalNativeCommand // LIKE | UNLIKE
    data class OpenNavigationDirections(val destination: String) : LocalNativeCommand
    data class LongPressUiElement(val label: String) : LocalNativeCommand

    // Verified Full Phone-Control Commands
    data class SetAlarm(val hour: Int, val minute: Int, val label: String = "Ultron Alarm") : LocalNativeCommand
    data class PlaceCall(val target: String) : LocalNativeCommand
    data class SendSmsDraft(val recipient: String, val body: String) : LocalNativeCommand
    data class OpenWhatsAppDraft(val target: String, val message: String) : LocalNativeCommand
    data class DraftEmail(val recipient: String, val subject: String, val body: String) : LocalNativeCommand
    data class PlayLocalMedia(val query: String) : LocalNativeCommand
    data class OpenCamera(val capturePhoto: Boolean = false) : LocalNativeCommand
    data class AddCalendarEvent(val title: String, val minutesFromNow: Long = 60L) : LocalNativeCommand
    data class SetReminder(val title: String, val minutesFromNow: Long = 30L) : LocalNativeCommand
    data class TranslateText(val text: String, val targetLang: String) : LocalNativeCommand
    data class DeleteFileByName(val query: String) : LocalNativeCommand
}

object AutonomousCommandParser {
    private val OPEN_APP_REGEX = Regex(
        "^(?:please\\s+)?(?:open|launch|start|run)\\s+(.+?)$|^(.+?)\\s+(?:kholo|khulo|khol|chalu karo|chalu koro|open koro|open karo|খোলো|চালু করো|खोलो)$",
        RegexOption.IGNORE_CASE
    )
    private val TORCH_ON_REGEX = Regex(
        "^(?:please\\s+)?(?:turn\\s+on|enable|switch\\s+on|start)\\s+(?:the\\s+)?(?:flashlight|torch)|^(?:flashlight|torch)\\s+(?:on|kholo|jwalo|jalo|jalao|jolo|on koro|on karo|জ্বালাও|जलाओ)$",
        RegexOption.IGNORE_CASE
    )
    private val TORCH_OFF_REGEX = Regex(
        "^(?:please\\s+)?(?:turn\\s+off|disable|switch\\s+off|stop)\\s+(?:the\\s+)?(?:flashlight|torch)|^(?:flashlight|torch)\\s+(?:off|bondho|bandho|off koro|band karo|bujhao|নেভাও|बुझाओ)$",
        RegexOption.IGNORE_CASE
    )
    private val VOLUME_UP_REGEX = Regex(
        "^(?:turn\\s+up|increase|raise)\\s+(?:the\\s+)?volume$|^volume\\s+(?:up|barao|barhao|badhao|বড়াও|বাড়াও|बढ़ाओ)$|^awaz\\s+(?:badhao|barao|barhao)$",
        RegexOption.IGNORE_CASE
    )
    private val VOLUME_DOWN_REGEX = Regex(
        "^(?:turn\\s+down|decrease|lower)\\s+(?:the\\s+)?volume$|^volume\\s+(?:down|komao|kam\\s+karo|কমাও|कम\\s+करो)$|^awaz\\s+(?:kam\\s+karo|komao)$",
        RegexOption.IGNORE_CASE
    )
    private val VOLUME_MUTE_REGEX = Regex(
        "^(?:mute|silence)\\s*(?:the\\s*)?(?:volume|audio|media)?$|^volume\\s+mute$",
        RegexOption.IGNORE_CASE
    )
    private val BRIGHTNESS_UP_REGEX = Regex(
        "^(?:increase|raise|turn\\s+up)\\s+(?:the\\s+)?brightness$|^brightness\\s+(?:up|badhao|barao)$",
        RegexOption.IGNORE_CASE
    )
    private val BRIGHTNESS_DOWN_REGEX = Regex(
        "^(?:decrease|lower|turn\\s+down|dim)\\s+(?:the\\s+)?(?:screen\\s+)?brightness$|^brightness\\s+(?:down|kam\\s+karo|komao)$",
        RegexOption.IGNORE_CASE
    )
    private val BRIGHTNESS_PCT_REGEX = Regex(
        "^(?:set\\s+)?brightness\\s+(?:to\\s+|at\\s+)?(\\d{1,3}%?|max|full|min|low|half|medium)$",
        RegexOption.IGNORE_CASE
    )
    private val TIMER_REGEX = Regex(
        "^(?:set\\s+(?:a\\s+)?)?timer\\s+(?:for\\s+)?(\\d+)\\s*(sec|secs|second|seconds|min|mins|minute|minutes|hr|hour|hours)(?:\\s+(?:for|named)\\s+(.+))?$",
        RegexOption.IGNORE_CASE
    )
    private val YT_SEARCH_REGEX = Regex(
        "^(?:youtube\\s+(?:par|pe|te|on)?\\s*)(.+?)\\s+(?:search\\s+(?:karo|koro)|dhoondo|chalao|play)$|^search\\s+youtube\\s+(?:for\\s+)?(.+?)$",
        RegexOption.IGNORE_CASE
    )
    private val WEB_SEARCH_REGEX = Regex(
        "^(?:google\\s+(?:par|pe)?\\s*)?search\\s+(?:for\\s+)?(.+?)$",
        RegexOption.IGNORE_CASE
    )
    private val APP_SEARCH_WORKFLOW_REGEX = Regex(
        "^(?:please\\s+)?(?:open|launch)\\s+([A-Za-z0-9 ._-]{2,24})[\\s,]+(?:and\\s+(?:then\\s+)?)?(?:search\\s+(?:for\\s+)?|find\\s+|look\\s+up\\s+)(.+?)(?:\\s*(?:,|and|then)\\s+(?:open|click|tap|visit|select)\\s+(?:its\\s+|the\\s+|first\\s+)?(?:profile|account|channel|page|result))?$",
        RegexOption.IGNORE_CASE
    )
    private val HINDI_APP_SEARCH_REGEX = Regex(
        "^([A-Za-z0-9 ._-]{2,24})\\s+(?:par|pe|me|mein|te)\\s+(.+?)\\s+(?:search\\s+(?:karo|koro)|dhoondo|khujo)$",
        RegexOption.IGNORE_CASE
    )
    private val TAP_UI_REGEX = Regex(
        "^(?:please\\s+)?(?:tap|click|press|select)\\s+(?:on\\s+)?(?:the\\s+)?(.+?)(?:\\s+button)?$|^(.+?)\\s+(?:par|pe|te)\\s+(?:tap|click)\\s+(?:karo|koro)$",
        RegexOption.IGNORE_CASE
    )
    private val TYPE_UI_REGEX = Regex(
        "^(?:please\\s+)?(?:type|enter\\s+text|input)\\s+(.+?)$|^(.+?)\\s+(?:type\\s+karo|type\\s+koro|likho)$",
        RegexOption.IGNORE_CASE
    )
    private val MUSIC_GENERATE_REGEX = Regex(
        "(?:make|create|generate|compose|banao|banau|তৈরি\\s+করো|বানাও|बनाओ).*(?:song|music|track|gaan|gaana|beat|dj|instrumental|tune|গান|गाना)|(?:ekta|ek)\\s+(?:[a-zA-Z\\s]{0,30})?(?:gaan|gaana|song)\\s+(?:banao|banau|likho)|(?:gaan|song|music)\\s+banao",
        RegexOption.IGNORE_CASE
    )
    private val MUSIC_PLAY_REGEX = Regex(
        "^(?:please\\s+)?(?:play|chalao|bajao|shunao|listen\\s+to|শোনাও|बजाओ|चलाओ)\\s+(.+)|^(?:ekta|ek)\\s+(.+?)\\s+(?:gaan|gaana|song|music)\\s+(?:chalao|bajao|shunao)$|^(?:background\\s+(?:mein|me|e)?\\s*)?(?:music|song|gaan|gaana)\\s+(?:chalao|bajao|play)$",
        RegexOption.IGNORE_CASE
    )
    private val VIDEO_PLAY_SEARCH_REGEX = Regex(
        "(?:play|watch|open|search\\s+(?:for)?|find|chalao|dekhao|দেখাও|चलाओ).*?(?:video|trailer|clip|ভিডিও|वीडियो)|^(?:ekta|ek)\\s+(?:video|ভিডিও)\\s+(?:chalao|dekhao)$|^(?:play\\s+this\\s+video|next\\s+video|open\\s+the\\s+next\\s+video)$",
        RegexOption.IGNORE_CASE
    )
    private val BROWSER_NAV_REGEX = Regex(
        "^(?:please\\s+)?(?:open|launch)\\s+(?:internal\\s+|ultron\\s+)?(?:web\\s+)?browser(?:\\s+(?:and\\s+)?(?:open|go\\s+to|visit|search)\\s+(.+))?$|^open\\s+([a-zA-Z0-9-]+\\.[a-zA-Z]{2,}(?:/\\S*)?)(?:\\s+in\\s+browser)?$",
        RegexOption.IGNORE_CASE
    )
    private val UNIVERSAL_SEARCH_REGEX = Regex(
        "^(?:please\\s+)?(?:ultron[,\\s]+)?(?:search(?:\\s+the\\s+internet)?\\s+(?:for\\s+)?|find(?:\\s+information\\s+about)?\\s+|look\\s+up\\s+)(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val ALARM_REGEX = Regex(
        "(?:alarm\\s+(?:lagao|set|koro|karo|for|at)?|set\\s+(?:an\\s+)?alarm\\s+(?:for|at)?)\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?(?:\\s+(?:for|named|label)\\s+(.+))?|^(\\d{1,2}):(\\d{2})\\s*(am|pm)?\\s*(?:alarm|অ্যালার্ম|अलार्म)",
        RegexOption.IGNORE_CASE
    )
    private val CALL_REGEX = Regex(
        "^(?:please\\s+)?(?:call|dial|phone)\\s+(.+?)$|^(.+?)\\s+(?:ko|ke)\\s+(?:call|phone)\\s+(?:karo|koro|lagao)$",
        RegexOption.IGNORE_CASE
    )
    private val SMS_REGEX = Regex(
        "^(?:please\\s+)?(?:send\\s+)?sms\\s+(?:to\\s+)?([+0-9A-Za-z ]{2,24}?)(?:\\s*[:\\-,]\\s*|\\s+saying\\s+|\\s+message\\s+|\\s+body\\s+)(.+)$|^(?:please\\s+)?(?:send\\s+)?sms\\s+(?:to\\s+)?([+0-9]{3,16}|[A-Za-z]{2,20})\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val WHATSAPP_DRAFT_REGEX = Regex(
        "^(?:please\\s+)?whatsapp\\s+(?:to\\s+)?([+0-9A-Za-z ]{2,24}?)(?:\\s*[:\\-,]\\s*|\\s+saying\\s+|\\s+msg\\s+|\\s+message\\s+)(.+)$|^(?:please\\s+)?whatsapp\\s+(?:to\\s+)?([+0-9]{3,16}|[A-Za-z]{2,20})\\s+(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val EMAIL_DRAFT_REGEX = Regex(
        "^(?:please\\s+)?(?:email|mail)\\s+(\\S+@\\S+)(?:\\s+subject\\s+([^\\n]+?))?(?:\\s+body\\s+(.+))?$",
        RegexOption.IGNORE_CASE
    )
    private val VOLUME_PCT_REGEX = Regex(
        "^(?:set\\s+)?volume\\s+(?:to\\s+|at\\s+)?(\\d{1,3}%?|max|full|mute)$",
        RegexOption.IGNORE_CASE
    )
    private val PLAY_LOCAL_MEDIA_REGEX = Regex(
        "^(?:please\\s+)?(?:play|chalao|chala|bajao)\\s+(?:movie|file|pdf|mkv|mp4)?\\s*(.+?)$",
        RegexOption.IGNORE_CASE
    )
    private val CALENDAR_EVENT_REGEX = Regex(
        "^(?:please\\s+)?(?:add\\s+(?:a\\s+)?calendar\\s+event|create\\s+(?:a\\s+)?calendar\\s+event|schedule\\s+(?:a\\s+)?(?:meeting|event)|calendar\\s+event)\\s*(?:for|:|-)?\\s*(.+?)(?:\\s+in\\s+(\\d+)\\s*(min|mins|minute|minutes|hr|hour|hours))?$",
        RegexOption.IGNORE_CASE
    )
    private val REMINDER_REGEX = Regex(
        "^(?:please\\s+)?(?:remind\\s+me\\s+(?:to\\s+)?|set\\s+(?:a\\s+)?reminder\\s+(?:to\\s+|for\\s+)?|reminder\\s*[:\\-]?\\s*)(.+?)(?:\\s+in\\s+(\\d+)\\s*(min|mins|minute|minutes|hr|hour|hours))?$",
        RegexOption.IGNORE_CASE
    )
    private val TRANSLATE_REGEX = Regex(
        "^(?:please\\s+)?translate\\s+(.+?)\\s+(?:to|into|in)\\s+(bangla|bengali|hindi|english|bn|hi|en)$",
        RegexOption.IGNORE_CASE
    )
    private val DELETE_FILE_NAME_REGEX = Regex(
        "^(?:please\\s+)?(?:delete|remove)\\s+(?:the\\s+)?(?:file|video|photo|pdf|document)\\s+(.+)$|^(.+?)\\s+(?:file\\s+)?(?:delete\\s+koro|delete\\s+karo|muche\\s+felo|hatao)$",
        RegexOption.IGNORE_CASE
    )

    private val ULTRON_SCREEN_MAP: List<Pair<List<String>, Pair<String, String>>> = listOf(
        listOf("ultron home", "main core", "core screen", "jarvis core") to ("core" to "Home Core"),
        listOf("chat screen", "ai chat", "open chat", "chat kholo") to ("chat" to "AI Chat"),
        listOf("voice console", "voice screen", "voice calibration", "open voice") to ("voice" to "Voice Console"),
        listOf("vision screen", "ai vision", "camera scanner", "open vision") to ("vision" to "AI Vision"),
        listOf("control centre", "control center", "device control", "open control") to ("device_control" to "Device Control"),
        listOf("app launcher", "ultron apps", "open app launcher") to ("app_launcher" to "App Launcher"),
        listOf("file manager", "file core", "ultron files", "open file manager", "open files") to ("file_manager" to "File Manager"),
        listOf("automation", "automations", "routine", "open automations") to ("automations" to "Automations"),
        listOf("memory center", "memory centre", "open memory", "show memories", "memory kholo") to ("memory_center" to "Memory Center"),
        listOf("security center", "security centre", "privacy center", "privacy dashboard", "open security", "open privacy") to ("privacy" to "Security & Privacy"),
        listOf("ultron settings", "ai settings", "app settings", "open ultron settings") to ("settings" to "ULTRON Settings"),
        listOf("diagnostics", "diagnostic center", "health check") to ("diagnostics" to "Diagnostics"),
        listOf("task manager", "agent manager", "multi agent", "open tasks") to ("task_manager" to "Task & Agent Manager"),
        listOf("notifications screen", "notification log", "open notifications") to ("notifications" to "Notifications Log"),
        listOf("desktop workspace", "desktop mode", "desktop os", "pc mode") to ("desktop_workspace" to "Desktop Workspace"),
        listOf("developer studio", "dev studio", "code studio") to ("developer_studio" to "Developer Studio"),
        listOf("assistant tools", "web tools", "weather tool") to ("assistant_tools" to "Assistant Tools"),
        listOf("smart home", "home assistant") to ("smart_home" to "Smart Home"),
        listOf("system monitor", "telemetry monitor", "control center", "ultron control center", "system bridge", "capabilities") to ("system" to "ULTRON Control Center"),
        listOf("api hub", "api accounts", "connected accounts", "account management", "oauth", "integrations") to ("api_accounts" to "API & Account Hub"),
        listOf("command deck", "module deck", "all modules") to ("deck" to "Command Deck")
    )

    fun parse(rawInput: String): LocalNativeCommand? {
        val text = rawInput.trim().trimEnd('.', '!', '।', '?')
        if (text.isBlank()) return null
        val lower = text.lowercase()

        when {
            lower in setOf("cancel", "cancel task", "stop task", "abort task", "kaaj bondho koro", "task band karo") ->
                return LocalNativeCommand.CancelActiveTask
            lower in setOf("stop speaking", "shut up", "quiet", "chup", "be quiet", "stop talking") ->
                return LocalNativeCommand.StopVoiceOutput

            // Short-term contextual follow-up phrases
            lower in setOf(
                "do the same thing", "do that again", "repeat that", "same again", "again",
                "dobara karo", "phir se karo", "abar koro", "আবার করো"
            ) -> return LocalNativeCommand.ContextualFollowUp("REPEAT_LAST")
            lower in setOf(
                "close it", "close this", "close that", "exit this",
                "ise band karo", "usko band karo", "eta bondho koro", "ota bondho koro"
            ) -> return LocalNativeCommand.ContextualFollowUp("CLOSE_LAST")
            lower in setOf(
                "open that", "open it", "go there", "show that",
                "usko kholo", "wahan jao", "ota kholo", "sekhane jao"
            ) -> return LocalNativeCommand.ContextualFollowUp("OPEN_LAST")

            // File safety deletion trigger (always goes through confirmation dialog)
            ("delete" in lower || "remove" in lower || "hatao" in lower || "muche felo" in lower) &&
                ("this file" in lower || "selected file" in lower || "current file" in lower || "that file" in lower) ->
                return LocalNativeCommand.DeleteSelectedFile

            // System & Accessibility Navigation Actions
            "screenshot" in lower || "capture screen" in lower || "স্ক্রিনশট" in lower ->
                return LocalNativeCommand.TakeScreenshot
            lower in setOf(
                "go home", "home screen", "go to android home", "minimize app",
                "close current app", "home pe jao", "home a jao", "হোম স্ক্রিন"
            ) -> return LocalNativeCommand.GoHomeScreen
            lower in setOf("recent apps", "open recents", "app switcher", "recents") ->
                return LocalNativeCommand.OpenRecents
            lower in setOf(
                "open notification panel", "pull down notifications", "open notification shade",
                "show notification shade", "notification panel"
            ) -> return LocalNativeCommand.OpenNotificationsShade
            lower in setOf(
                "go back", "back", "navigate back", "step back",
                "piche jao", "pechone jao", "পিছনে যাও"
            ) -> return LocalNativeCommand.NavigateBack

            // Directional scrolling
            lower in setOf("scroll down", "swipe down", "niche scroll karo", "niche jao", "নিচে যাও") ->
                return LocalNativeCommand.ScrollScreen("DOWN")
            lower in setOf("scroll up", "swipe up", "upar scroll karo", "upar jao", "উপরে যাও") ->
                return LocalNativeCommand.ScrollScreen("UP")
            lower in setOf("scroll left", "swipe left", "baye scroll karo", "bame jao") ->
                return LocalNativeCommand.ScrollScreen("LEFT")
            lower in setOf("scroll right", "swipe right", "daye scroll karo", "dane jao") ->
                return LocalNativeCommand.ScrollScreen("RIGHT")

            // HUD Themes & Avatars via voice
            "theme" in lower && ("crimson" in lower || "red" in lower) ->
                return LocalNativeCommand.SetHudTheme("CRIMSON")
            "theme" in lower && ("amber" in lower || "gold" in lower || "orange" in lower) ->
                return LocalNativeCommand.SetHudTheme("AMBER")
            "theme" in lower && ("emerald" in lower || "green" in lower) ->
                return LocalNativeCommand.SetHudTheme("EMERALD")
            "theme" in lower && ("cyan" in lower || "blue" in lower || "default" in lower) ->
                return LocalNativeCommand.SetHudTheme("CYAN")
            ("avatar" in lower || "persona" in lower || "orb" in lower || "core style" in lower) &&
                ("female" in lower || "woman" in lower || "lady" in lower) ->
                return LocalNativeCommand.SetAvatarStyle("AVATAR_FEMALE")
            ("avatar" in lower || "persona" in lower || "orb" in lower || "core style" in lower) &&
                ("male" in lower || "man" in lower || "robot" in lower || "ultron" in lower) ->
                return LocalNativeCommand.SetAvatarStyle("AVATAR_MALE")
            ("avatar" in lower || "core style" in lower) && ("arc" in lower || "orb" in lower || "core" in lower) ->
                return LocalNativeCommand.SetAvatarStyle("CORE")

            // Floating HUD panels
            "quick controls" in lower || "controls panel" in lower ->
                return LocalNativeCommand.ControlFloatingPanel(if ("close" in lower) "NONE" else "CONTROLS")
            "telemetry matrix" in lower || "metrics panel" in lower ->
                return LocalNativeCommand.ControlFloatingPanel(if ("close" in lower) "NONE" else "METRICS")
            "tasks panel" in lower || "briefing panel" in lower ->
                return LocalNativeCommand.ControlFloatingPanel(if ("close" in lower) "NONE" else "TASKS")
            "modules panel" in lower || "subsystem modules" in lower ->
                return LocalNativeCommand.ControlFloatingPanel(if ("close" in lower) "NONE" else "MODULES")
            lower in setOf("close panel", "close floating panel", "hide panel") ->
                return LocalNativeCommand.ControlFloatingPanel("NONE")

            // Task History readout
            "task history" in lower || "recent tasks" in lower || "last task" in lower || "pichle task" in lower ->
                return LocalNativeCommand.ReadTaskHistory

            // Generic play requests MUST route to MEDIA_PLAY_PAUSE (never share/upload)
            UltronPhoneControlEngine.isPlayOnlyRequest(text) ->
                return LocalNativeCommand.MediaControl("PLAY_PAUSE")

            // Hardware & Media controls
            TORCH_ON_REGEX.matches(text) -> return LocalNativeCommand.SetFlashlight(true)
            TORCH_OFF_REGEX.matches(text) -> return LocalNativeCommand.SetFlashlight(false)
            VOLUME_UP_REGEX.matches(text) -> return LocalNativeCommand.AdjustVolume("UP")
            VOLUME_DOWN_REGEX.matches(text) -> return LocalNativeCommand.AdjustVolume("DOWN")
            VOLUME_MUTE_REGEX.matches(text) -> return LocalNativeCommand.AdjustVolume("MUTE")
            BRIGHTNESS_UP_REGEX.matches(text) -> return LocalNativeCommand.AdjustBrightness("UP")
            BRIGHTNESS_DOWN_REGEX.matches(text) -> return LocalNativeCommand.AdjustBrightness("DOWN")
            lower in setOf("wifi settings", "open wifi", "open wi-fi", "wifi kholo", "wi-fi kholo", "wifi khulo") ->
                return LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings")
            lower in setOf("bluetooth settings", "open bluetooth", "bluetooth kholo", "bluetooth khulo") ->
                return LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
            lower in setOf("location settings", "open location", "location kholo", "gps settings", "gps kholo") ->
                return LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_LOCATION_SOURCE_SETTINGS, "Location Settings")
            lower in setOf("data roaming", "roaming settings", "open roaming", "data roaming kholo", "roaming kholo", "mobile data settings") ->
                return LocalNativeCommand.OpenSettingsPanel(Settings.ACTION_DATA_ROAMING_SETTINGS, "Data Roaming Settings")
            lower in setOf("take a photo", "take photo", "capture photo", "photo tolo", "ছবি তোলো", "फोटो लो") ->
                return LocalNativeCommand.OpenCamera(capturePhoto = true)
            // AI Music, Video Theater, Universal Search, Browser & Window Controls
            "save this song" in lower || "save song" in lower || "save generated song" in lower ->
                return LocalNativeCommand.SaveCurrentSong
            "recent search" in lower || "show my recent searches" in lower || "search history" in lower ->
                return LocalNativeCommand.ShowRecentSearches
            "keep music playing" in lower || "play music in background" in lower || "background music" in lower ->
                return LocalNativeCommand.PlayMusicQuery("relaxing", keepBackground = true)
            "close the media player" in lower || "close media player" in lower || "close music player" in lower ->
                return LocalNativeCommand.MediaSessionAction("MEDIA_WINDOW", "CLOSE")
            "stop music" in lower || "stop the music" in lower || "gaan bondho" in lower || "music band karo" in lower ->
                return LocalNativeCommand.MediaSessionAction("MUSIC", "STOP")
            "pause music" in lower || "pause the music" in lower || "pause song" in lower ->
                return LocalNativeCommand.MediaSessionAction("MUSIC", "PAUSE")
            "resume music" in lower || "play music" in lower && lower.trim() == "play music" ->
                return LocalNativeCommand.PlayMusicQuery("trending", keepBackground = false)
            "pause the video" in lower || "pause video" in lower ->
                return LocalNativeCommand.MediaSessionAction("VIDEO", "PAUSE")
            "resume video" in lower || "play this video" in lower ->
                return LocalNativeCommand.MediaSessionAction("VIDEO", "PLAY")
            "next video" in lower || "open the next video" in lower ->
                return LocalNativeCommand.MediaSessionAction("VIDEO", "NEXT")
            "make the video full screen" in lower || "make the video fullscreen" in lower || "video fullscreen" in lower ->
                return LocalNativeCommand.MediaSessionAction("VIDEO", "FULLSCREEN")
            "minimize the video" in lower || "minimize video" in lower ->
                return LocalNativeCommand.MediaSessionAction("VIDEO", "MINIMIZE")
            "play the video in a small window" in lower || "open this in a small window" in lower || "small window" in lower && "video" in lower ->
                return LocalNativeCommand.MediaSessionAction("VIDEO", "SMALL_WINDOW")
            "open this in a small window" in lower ->
                return LocalNativeCommand.MediaSessionAction("ACTIVE_WINDOW", "SMALL_WINDOW")
            "minimize browser" in lower || "minimize the browser" in lower ->
                return LocalNativeCommand.MediaSessionAction("BROWSER", "MINIMIZE")
            "bookmark this page" in lower || "bookmark page" in lower ->
                return LocalNativeCommand.MediaSessionAction("BROWSER", "BOOKMARK")
            "browser back" in lower ->
                return LocalNativeCommand.MediaSessionAction("BROWSER", "BACK")
            "browser forward" in lower ->
                return LocalNativeCommand.MediaSessionAction("BROWSER", "FORWARD")
            "refresh page" in lower || "reload page" in lower ->
                return LocalNativeCommand.MediaSessionAction("BROWSER", "REFRESH")
            "play the first result" in lower || "open the first result" in lower || "first result" in lower ->
                return LocalNativeCommand.PlaySearchResultIndex(0)
            "play the second result" in lower || "open the second result" in lower || "second result" in lower ->
                return LocalNativeCommand.PlaySearchResultIndex(1)
            "play the third result" in lower || "open the third result" in lower || "third result" in lower ->
                return LocalNativeCommand.PlaySearchResultIndex(2)

            "next song" in lower || "next track" in lower || "skip track" in lower || "agla gaana" in lower ->
                return LocalNativeCommand.MediaSessionAction("MUSIC", "NEXT")
            "previous song" in lower || "previous track" in lower || "pichla gaana" in lower ->
                return LocalNativeCommand.MediaSessionAction("MUSIC", "PREVIOUS")
            lower in setOf("pause media", "play pause", "resume music", "gaana chalao", "gaana band karo") ->
                return LocalNativeCommand.MediaControl("PLAY_PAUSE")

            "battery" in lower && ("storage" in lower || "status" in lower || "check" in lower || "koto" in lower || "kitni" in lower) ||
                lower in setOf("device status", "phone status", "system status") ->
                return LocalNativeCommand.ReadDeviceStatus
            "notifications check" in lower || "check notifications" in lower || "read notifications" in lower ||
                "notification batao" in lower || "notification dekho" in lower ->
                return LocalNativeCommand.CheckNotifications
            "screen par kya" in lower || "what is on my screen" in lower || "analyze screen" in lower ||
                "screen dekho" in lower || "screen read" in lower || "screen a ki ache" in lower ->
                return LocalNativeCommand.AnalyzeScreen
            "duplicate" in lower && ("photo" in lower || "file" in lower || "dhoondo" in lower || "find" in lower || "scan" in lower) ->
                return LocalNativeCommand.FindDuplicates
        }

        // Compound File Workflow: "Find my downloaded video, rename it [to X] and play it"
        val compoundFileRegex = Regex(
            "(?:find|locate|get)\\s+(?:my\\s+|the\\s+)?(.+?(?:video|clip|movie|audio|song|file).*?)[,\\s]+(?:and\\s+)?rename\\s+(?:it|that|this)(?:\\s+(?:to|as)\\s+([A-Za-z0-9._ -]{2,64}?))?(?:,\\s*|\\s+)(?:and\\s+(?:then\\s+)?)?(?:play|open)\\s+(?:it|that|this)",
            RegexOption.IGNORE_CASE
        )
        compoundFileRegex.find(text)?.let { match ->
            val q = match.groupValues[1].trim()
            val newName = match.groupValues[2].trim().takeIf { it.isNotBlank() }
            val mediaHint = if ("song" in q.lowercase() || "audio" in q.lowercase() || "music" in q.lowercase()) "AUDIO" else "VIDEO"
            return LocalNativeCommand.CompoundFileRenameAndPlay(q, newName, mediaHint)
        }

        // AI Music Generation (Bengali, Hindi, English)
        if (MUSIC_GENERATE_REGEX.containsMatchIn(text)) {
            val instrumental = "instrumental" in lower || "background beat" in lower || "no vocal" in lower
            return LocalNativeCommand.GenerateAiMusic(text, instrumental = instrumental)
        }

        // Internal Browser commands
        BROWSER_NAV_REGEX.find(text)?.let { match ->
            val target = match.groupValues.drop(1).firstOrNull { it.isNotBlank() }.orEmpty().trim()
            return LocalNativeCommand.OpenInternalBrowser(target)
        }

        // Music Library / Playback Studio routes
        if (lower in setOf("music studio", "ai music", "open music studio", "song generator")) {
            return LocalNativeCommand.MediaSessionAction("AI_MUSIC_STUDIO", "OPEN")
        }
        if (lower in setOf("media player", "music player", "media library", "open music player")) {
            return LocalNativeCommand.MediaSessionAction("MEDIA_PLAYER", "OPEN")
        }
        if (lower in setOf("video player", "video theater", "open video player")) {
            return LocalNativeCommand.MediaSessionAction("VIDEO_PLAYER", "OPEN")
        }

        // Video search & in-app playback
        if (VIDEO_PLAY_SEARCH_REGEX.containsMatchIn(text) && "youtube par" !in lower) {
            val cleaned = text.replace(
                Regex("^(?:please\\s+)?(?:ultron[,\\s]+)?(?:play|watch|open|search\\s+(?:for)?|find)\\s+(?:(?:a|some)\\s+videos?\\s+(?:about|of|on)?\\s*)?", RegexOption.IGNORE_CASE),
                ""
            ).replace(Regex("^(?:ekta|ek)\\s+video\\s+(?:chalao|dekhao)$", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { "latest technology video" }
            return LocalNativeCommand.SearchAndPlayVideo(cleaned)
        }

        // Existing music search & play ("Play relaxing music", "Ekta Bhojpuri gaan chalao", "Background mein music bajao")
        if ("video" !in lower && MUSIC_PLAY_REGEX.containsMatchIn(text)) {
            val m = MUSIC_PLAY_REGEX.find(text)
            val candidate = m?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            val cleaned = candidate
                .replace(Regex("\\b(song|music|track|gaan|gaana|please|chalao|bajao|play)\\b", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("^(?:a|an|the|some)\\s+", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "relaxing music" }
            val bg = "background" in lower
            if ("song" in lower || "music" in lower || "gaan" in lower || "gaana" in lower || "bhojpuri" in lower || "dj" in lower) {
                return LocalNativeCommand.PlayMusicQuery(cleaned, keepBackground = bg)
            }
        }

        // File categories / Downloads / Photos / PDFs
        when {
            "download" in lower && ("open" in lower || "show" in lower || "kholo" in lower || "dikhao" in lower || "dekhao" in lower) ->
                return LocalNativeCommand.OpenFileCategory("DOWNLOADS")
            ("show" in lower || "open" in lower || "my " in lower || "phone" in lower || "device" in lower || "vault" in lower ||
                lower in setOf("search photos", "find photos", "search images", "find images")) &&
                ("photo" in lower || "image" in lower || "picture" in lower) &&
                " of " !in lower && "about " !in lower && "duplicate" !in lower ->
                return LocalNativeCommand.OpenFileCategory("IMAGE")
            ("search" in lower || "find" in lower || "show" in lower) && ("pdf" in lower || "document" in lower) ->
                return LocalNativeCommand.OpenFileCategory("PDF")
        }

        VOLUME_PCT_REGEX.find(text)?.let { match ->
            val arg = match.groupValues[1].trim()
            if (arg.isNotBlank()) return LocalNativeCommand.AdjustVolume(arg)
        }

        BRIGHTNESS_PCT_REGEX.find(text)?.let { match ->
            val arg = match.groupValues[1].trim()
            if (arg.isNotBlank()) return LocalNativeCommand.AdjustBrightness(arg)
        }

        ALARM_REGEX.find(text)?.let { match ->
            val rawH = match.groupValues[1].ifBlank { match.groupValues[5] }.toIntOrNull() ?: return@let
            val rawM = match.groupValues[2].ifBlank { match.groupValues[6] }.toIntOrNull() ?: 0
            val ampm = match.groupValues[3].ifBlank { match.groupValues[7] }.lowercase()
            val adjustedH = when {
                ampm == "pm" && rawH in 1..11 -> rawH + 12
                ampm == "am" && rawH == 12 -> 0
                else -> rawH
            }.coerceIn(0, 23)
            val label = match.groupValues[4].trim().ifBlank { "Ultron Alarm" }
            return LocalNativeCommand.SetAlarm(adjustedH, rawM.coerceIn(0, 59), label)
        }

        SMS_REGEX.find(text)?.let { match ->
            val to = match.groupValues[1].ifBlank { match.groupValues[3] }.trim()
            val body = match.groupValues[2].ifBlank { match.groupValues[4] }.trim()
            if (to.isNotBlank() && body.isNotBlank()) return LocalNativeCommand.SendSmsDraft(to, body)
        }

        WHATSAPP_DRAFT_REGEX.find(text)?.let { match ->
            val to = match.groupValues[1].ifBlank { match.groupValues[3] }.trim()
            val body = match.groupValues[2].ifBlank { match.groupValues[4] }.trim()
            if (to.isNotBlank() && body.isNotBlank()) return LocalNativeCommand.OpenWhatsAppDraft(to, body)
        }

        EMAIL_DRAFT_REGEX.find(text)?.let { match ->
            val to = match.groupValues[1].trim()
            val subject = match.groupValues[2].trim().ifBlank { "Message from Ultron" }
            val body = match.groupValues[3].trim()
            if (to.isNotBlank()) return LocalNativeCommand.DraftEmail(to, subject, body)
        }

        CALL_REGEX.find(text)?.let { match ->
            val target = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (target.isNotBlank() && !target.equals("check contacts", ignoreCase = true)) {
                return LocalNativeCommand.PlaceCall(target)
            } else if (target.isNotBlank()) {
                return LocalNativeCommand.PlaceCall(target)
            }
        }

        TIMER_REGEX.find(text)?.let { match ->
            val value = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: return@let
            val unit = match.groupValues[2].lowercase()
            val seconds = when {
                unit.startsWith("hr") || unit.startsWith("hour") -> value * 3600
                unit.startsWith("min") -> value * 60
                else -> value
            }
            val label = match.groupValues.getOrNull(3)?.trim().orEmpty().ifBlank { "Ultron Timer" }
            return LocalNativeCommand.SetTimer(seconds, label)
        }

        CALENDAR_EVENT_REGEX.find(text)?.let { match ->
            val title = match.groupValues[1].trim()
            val num = match.groupValues[2].toLongOrNull()
            val unit = match.groupValues[3].lowercase()
            val mins = when {
                num == null -> 60L
                unit.startsWith("hr") || unit.startsWith("hour") -> (num * 60L).coerceAtLeast(1L)
                else -> num.coerceAtLeast(1L)
            }
            if (title.isNotBlank()) return LocalNativeCommand.AddCalendarEvent(title, mins)
        }

        REMINDER_REGEX.find(text)?.let { match ->
            val title = match.groupValues[1].trim()
            val num = match.groupValues[2].toLongOrNull()
            val unit = match.groupValues[3].lowercase()
            val mins = when {
                num == null -> 30L
                unit.startsWith("hr") || unit.startsWith("hour") -> (num * 60L).coerceAtLeast(1L)
                else -> num.coerceAtLeast(1L)
            }
            if (title.isNotBlank()) return LocalNativeCommand.SetReminder(title, mins)
        }

        TRANSLATE_REGEX.find(text)?.let { match ->
            val content = match.groupValues[1].trim()
            val rawLang = match.groupValues[2].lowercase()
            val langCode = when {
                rawLang.startsWith("b") -> "bn"
                rawLang.startsWith("h") -> "hi"
                else -> "en"
            }
            if (content.isNotBlank()) return LocalNativeCommand.TranslateText(content, langCode)
        }

        DELETE_FILE_NAME_REGEX.find(text)?.let { match ->
            val q = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (q.isNotBlank() && q !in setOf("this", "that", "selected", "current")) {
                return LocalNativeCommand.DeleteFileByName(q)
            }
        }

        // Internal ULTRON screen navigation check before generic OpenApp
        for ((keywords, target) in ULTRON_SCREEN_MAP) {
            if (keywords.any { kw -> lower == kw || lower == "go to $kw" || lower == "switch to $kw" }) {
                return LocalNativeCommand.NavigateUltron(target.first, target.second)
            }
        }

        // Multi-step App + In-App Search workflow ("Open Instagram, search for Google and open its profile")
        APP_SEARCH_WORKFLOW_REGEX.find(text)?.let { match ->
            val appTarget = match.groupValues[1].trim()
            val query = match.groupValues[2].trim()
            val openResult = Regex("\\b(open|click|tap|visit|select|profile|account|channel|result)\\b", RegexOption.IGNORE_CASE)
                .containsMatchIn(text.substringAfter(query))
            if (appTarget.isNotBlank() && query.isNotBlank()) {
                return LocalNativeCommand.AppSearchWorkflow(appTarget, query, openResult)
            }
        }
        HINDI_APP_SEARCH_REGEX.find(text)?.let { match ->
            val appTarget = match.groupValues[1].trim()
            val query = match.groupValues[2].trim()
            if (!appTarget.equals("youtube", ignoreCase = true) && !appTarget.equals("google", ignoreCase = true)) {
                return LocalNativeCommand.AppSearchWorkflow(appTarget, query, openResult = true)
            }
        }

        YT_SEARCH_REGEX.find(text)?.let { match ->
            val q = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (q.isNotBlank()) return LocalNativeCommand.SearchYouTube(q)
        }

        // Social Like / Unlike post on active screen
        when {
            Regex("^(?:please\\s+)?unlike\\s+(?:this|the)?\\s*(?:post|video|reel|photo)?$", RegexOption.IGNORE_CASE).matches(text) ->
                return LocalNativeCommand.SocialPostInteraction("UNLIKE")
            Regex("^(?:please\\s+)?like\\s+(?:this|the)?\\s*(?:post|video|reel|photo)$", RegexOption.IGNORE_CASE).matches(text) ->
                return LocalNativeCommand.SocialPostInteraction("LIKE")
        }

        // Maps / Navigation deep link
        Regex("^(?:please\\s+)?(?:navigate|directions|route|drive)\\s+to\\s+(.+)$", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val dest = m.groupValues[1].trim()
            if (dest.isNotBlank()) return LocalNativeCommand.OpenNavigationDirections(dest)
        }

        // Long press UI element
        Regex("^(?:please\\s+)?long\\s+(?:press|tap|click)\\s+(?:on\\s+)?(?:the\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val lbl = m.groupValues[1].trim()
            if (lbl.isNotBlank()) return LocalNativeCommand.LongPressUiElement(lbl)
        }

        TAP_UI_REGEX.find(text)?.let { match ->
            val lbl = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (lbl.isNotBlank() && lbl.length <= 45) return LocalNativeCommand.TapUiElement(lbl)
        }

        TYPE_UI_REGEX.find(text)?.let { match ->
            val payload = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (payload.isNotBlank()) return LocalNativeCommand.TypeUiText(payload)
        }

        OPEN_APP_REGEX.find(text)?.let { match ->
            val target = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (target.isNotBlank() && target.split(" ").size <= 4) {
                return LocalNativeCommand.OpenApp(target)
            }
        }

        UNIVERSAL_SEARCH_REGEX.find(text)?.let { match ->
            val q = match.groupValues[1].trim()
            if (q.isNotBlank() && "screen" !in q.lowercase()) {
                return LocalNativeCommand.UniversalSearchCommand(
                    query = text,
                    forcedIntent = UniversalSearchEngine.classifyIntent(text)
                )
            }
        }

        WEB_SEARCH_REGEX.find(text)?.let { match ->
            val q = match.groupValues[1].trim()
            if (q.isNotBlank() && q.length <= 80 && "screen" !in q.lowercase()) {
                return LocalNativeCommand.UniversalSearchCommand(
                    query = text,
                    forcedIntent = UniversalSearchEngine.classifyIntent(text)
                )
            }
        }

        // Play specific movie / file name via MediaStore -> /storage/emulated/0 -> ACTION_VIEW
        PLAY_LOCAL_MEDIA_REGEX.find(text)?.let { match ->
            val q = match.groupValues[1].trim()
            if (q.isNotBlank() &&
                !q.equals("music", true) &&
                !q.equals("this video", true) &&
                !q.equals("the first result", true) &&
                !q.equals("the second result", true) &&
                !q.equals("the third result", true) &&
                "share" !in lower &&
                "upload" !in lower
            ) {
                return LocalNativeCommand.PlayLocalMedia(q)
            }
        }
        return null
    }
}

class AppLauncherManager(private val context: Context) {

    fun getInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return runCatching {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { resolveInfo ->
                    val ai = resolveInfo.activityInfo ?: return@mapNotNull null
                    val pkg = ai.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = resolveInfo.loadLabel(pm).toString().ifBlank { pkg }
                    val appInfo = ai.applicationInfo
                    val isSystem = appInfo != null &&
                        (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                    val isUpdatedSystem = appInfo != null &&
                        (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                    val resizeMode = FreeformWindowHelper.readResizeModeSafe(ai)
                    val supportsMw = FreeformWindowHelper.classifyManifestResizeable(resizeMode)
                    InstalledAppInfo(
                        packageName = pkg,
                        label = label,
                        launcherActivity = ai.name.orEmpty(),
                        isSystemApp = isSystem,
                        isPreinstalled = isSystem || isUpdatedSystem,
                        category = classifyAppCategory(label, pkg, isSystem),
                        resizeMode = resizeMode,
                        supportsMultiWindowManifest = supportsMw,
                        launchAvailable = ai.exported
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun loadAppIcon(packageName: String): android.graphics.drawable.Drawable? {
        return runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }

    fun classifyAppCategory(label: String, packageName: String, isSystem: Boolean): AppSystemCategory {
        val l = "${label.lowercase()} ${packageName.lowercase()}"
        return when {
            "settings" in l -> AppSystemCategory.SETTINGS
            "file manager" in l || "files" in l || "my files" in l || "documentsui" in l -> AppSystemCategory.FILES
            "camera" in l -> AppSystemCategory.CAMERA
            "gallery" in l || "photos" in l || "album" in l -> AppSystemCategory.GALLERY
            "calculator" in l -> AppSystemCategory.CALCULATOR
            "clock" in l || "alarm" in l -> AppSystemCategory.CLOCK
            "calendar" in l -> AppSystemCategory.CALENDAR
            "contacts" in l -> AppSystemCategory.CONTACTS
            "dialer" in l || "telecom" in l || label.equals("Phone", ignoreCase = true) -> AppSystemCategory.PHONE
            "messages" in l || "mms" in l || "sms" in l -> AppSystemCategory.MESSAGES
            "chrome" in l || "browser" in l || "firefox" in l || "edge" in l || "opera" in l -> AppSystemCategory.BROWSER
            "music" in l || "spotify" in l || "audio" in l -> AppSystemCategory.MUSIC
            "youtube" in l || "video" in l || "netflix" in l || "vlc" in l -> AppSystemCategory.VIDEO
            "download" in l -> AppSystemCategory.DOWNLOADS
            "vending" in l || "play store" in l || "app market" in l -> AppSystemCategory.PLAY_STORE
            "facebook" in l || "instagram" in l || "whatsapp" in l || "telegram" in l || "snapchat" in l || "twitter" in l || "reddit" in l -> AppSystemCategory.SOCIAL
            "game" in l || "pubg" in l || "bgmi" in l || "freefire" in l || "minecraft" in l -> AppSystemCategory.GAME
            "docs" in l || "sheets" in l || "notes" in l || "notion" in l || "office" in l || "drive" in l -> AppSystemCategory.PRODUCTIVITY
            isSystem -> AppSystemCategory.SYSTEM_UTIL
            else -> AppSystemCategory.OTHER
        }
    }

    fun findBestMatch(query: String): InstalledAppInfo? {
        val clean = query.lowercase()
            .replace(Regex("\\b(open|launch|start|kholo|khulo|chalu|karo|kor|please|ultron|jarvis|app|the)\\b"), " ")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isBlank()) return null

        val apps = getInstalledApps()
        return apps.firstOrNull { it.label.lowercase() == clean }
            ?: apps.firstOrNull { it.label.lowercase().startsWith(clean) }
            ?: apps.firstOrNull { it.label.lowercase().contains(clean) }
            ?: apps.firstOrNull { clean.contains(it.label.lowercase()) && it.label.length >= 3 }
            ?: apps.firstOrNull { it.packageName.lowercase().contains(clean.replace(" ", "")) }
    }

    fun launchPackage(packageName: String): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchByNaturalName(nameOrCommand: String): Pair<Boolean, String> {
        val lower = nameOrCommand.lowercase()
        when {
            "settings" in lower || "setting" in lower -> {
                openSystemSettings(Settings.ACTION_SETTINGS)
                return true to "Settings"
            }
            "wifi" in lower || "wi-fi" in lower -> {
                openSystemSettings(Settings.ACTION_WIFI_SETTINGS)
                return true to "Wi-Fi Settings"
            }
            "bluetooth" in lower -> {
                openSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
                return true to "Bluetooth Settings"
            }
            "display" in lower && "setting" in lower -> {
                openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS)
                return true to "Display Settings"
            }
            "camera" in lower -> {
                val opened = runCatching {
                    val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (opened) return true to "Camera"
            }
            "alarm" in lower -> {
                val opened = runCatching {
                    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (opened) return true to "Alarms"
            }
            "timer" in lower -> {
                val opened = runCatching {
                    val intent = Intent(AlarmClock.ACTION_SHOW_TIMERS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (opened) return true to "Timers"
            }
            "notification" in lower && "access" in lower -> {
                openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                return true to "Notification Access"
            }
            "dialer" in lower || lower.trim() == "phone" -> {
                if (openDialer("")) return true to "Phone"
            }
        }

        val match = findBestMatch(nameOrCommand)
        if (match != null && launchPackage(match.packageName)) {
            return true to match.label
        }

        return when {
            "youtube" in lower -> {
                openUrl("https://www.youtube.com")
                true to "YouTube (Web)"
            }
            "instagram" in lower -> {
                openUrl("https://www.instagram.com")
                true to "Instagram (Web)"
            }
            "whatsapp" in lower -> {
                openUrl("https://web.whatsapp.com")
                true to "WhatsApp Web"
            }
            "facebook" in lower -> {
                openUrl("https://www.facebook.com")
                true to "Facebook (Web)"
            }
            else -> false to nameOrCommand
        }
    }

    fun openSystemSettings(action: String) {
        runCatching {
            val intent = Intent(action).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS ||
                    action == Settings.ACTION_MANAGE_WRITE_SETTINGS
                ) {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            }
            context.startActivity(intent)
        }
    }

    fun openUrl(url: String): Boolean {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun searchWeb(query: String): Boolean {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return openUrl("https://www.google.com/search?q=$encoded")
    }

    fun searchYouTube(query: String): Boolean {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return openUrl("https://www.youtube.com/results?search_query=$encoded")
    }

    fun searchImages(query: String): Boolean {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return openUrl("https://www.google.com/search?tbm=isch&q=$encoded")
    }

    fun openDialer(phoneNumber: String = ""): Boolean {
        return runCatching {
            val uri = Uri.parse("tel:${phoneNumber.filter { it.isDigit() || it == '+' }}")
            val intent = Intent(Intent.ACTION_DIAL, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openSmsDraft(recipient: String, body: String): Boolean {
        return runCatching {
            val uri = Uri.parse("smsto:${recipient.filter { it.isDigit() || it == '+' }}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun setSystemAlarm(hour: Int, minute: Int, label: String): Boolean {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun setSystemTimer(seconds: Int, label: String): Boolean {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareText(text: String, title: String = "Share from ULTRON"): Boolean {
        return runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(sendIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun openEmailDraft(recipient: String, subject: String, body: String): Boolean {
        return runCatching {
            val uri = Uri.parse("mailto:${Uri.encode(recipient.trim())}")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openCalendarEventDraft(title: String, startMillis: Long, durationMinutes: Int = 45): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = android.provider.CalendarContract.Events.CONTENT_URI
                putExtra(android.provider.CalendarContract.Events.TITLE, title)
                putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                putExtra(
                    android.provider.CalendarContract.EXTRA_EVENT_END_TIME,
                    startMillis + durationMinutes * 60_000L
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAccessibilitySettings(): Boolean {
        return runCatching {
            openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openPlayStore(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            openUrl("https://play.google.com/store/apps/details?id=$packageName")
        }
    }

    fun requestUninstall(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun inspectDefaultRoles(): List<Pair<String, String>> {
        val pm = context.packageManager
        fun labelForIntent(intent: Intent): String {
            val res = pm.resolveActivity(intent, 0) ?: return "Not set"
            return res.loadLabel(pm).toString().ifBlank { res.activityInfo?.packageName ?: "Default" }
        }
        val browser = labelForIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")))
        val dialer = labelForIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:12345")))
        val home = labelForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
        val assistant = labelForIntent(Intent(Intent.ACTION_ASSIST))
        return listOf(
            "Default Browser" to browser,
            "Default Phone" to dialer,
            "Default Home Launcher" to home,
            "Default Assistant" to assistant
        )
    }

    fun openMapsNavigation(destination: String): Boolean {
        val encoded = URLEncoder.encode(destination.trim(), "UTF-8")
        return runCatching {
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (geoIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(geoIntent)
                return@runCatching true
            }
            val gmmIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (gmmIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(gmmIntent)
                true
            } else {
                openUrl("https://www.google.com/maps/dir/?api=1&destination=$encoded")
            }
        }.getOrElse {
            openUrl("https://www.google.com/maps/dir/?api=1&destination=$encoded")
        }
    }

    fun openTranslate(text: String, targetLangCode: String): Boolean {
        val encoded = URLEncoder.encode(text.trim(), "UTF-8")
        val lang = targetLangCode.lowercase().ifBlank { "bn" }
        return openUrl("https://translate.google.com/?sl=auto&tl=$lang&text=$encoded&op=translate")
    }

    fun openOfficialAccountSettings(): Boolean {
        return runCatching {
            openSystemSettings(Settings.ACTION_SYNC_SETTINGS)
            true
        }.getOrElse {
            runCatching {
                openSystemSettings(Settings.ACTION_SETTINGS)
                true
            }.getOrDefault(false)
        }
    }

    fun openAppDeepLink(deepLinkUri: String, fallbackWebUrl: String = ""): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUri)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse {
            if (fallbackWebUrl.isNotBlank()) openUrl(fallbackWebUrl) else false
        }
    }
}
