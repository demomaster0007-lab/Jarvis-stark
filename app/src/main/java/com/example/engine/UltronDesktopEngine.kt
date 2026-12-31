package com.example.engine

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.KeyEvent
import com.example.data.local.DesktopItemEntity
import com.example.data.local.DesktopWidgetEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.VirtualDesktopEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class DesktopWidgetType(
    val id: String,
    val title: String,
    val defaultColSpan: Int,
    val defaultRowSpan: Int
) {
    CLOCK("CLOCK", "Digital Clock", 2, 1),
    CALENDAR("CALENDAR", "Calendar & Agenda", 2, 1),
    WEATHER("WEATHER", "Live Weather", 2, 1),
    BATTERY("BATTERY", "Battery & Power", 1, 1),
    STORAGE("STORAGE", "Storage Usage", 2, 1),
    TELEMETRY("TELEMETRY", "System Telemetry", 2, 1),
    QUICK_AI("QUICK_AI", "Quick AI Prompt", 2, 1),
    ARC_REACTOR("ARC_REACTOR", "Arc Reactor Core", 1, 1);

    companion object {
        fun fromId(id: String): DesktopWidgetType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLOCK
    }
}

enum class DesktopShortcutAction(
    val id: String,
    val label: String,
    val defaultCombo: String,
    val category: String
) {
    TOGGLE_START_MENU("TOGGLE_START_MENU", "Toggle Start Menu", "Win / Meta", "Desktop"),
    OPEN_COMMAND_PALETTE("OPEN_COMMAND_PALETTE", "Command Palette", "Ctrl+K", "Desktop"),
    OPEN_UNIVERSAL_SEARCH("OPEN_UNIVERSAL_SEARCH", "Universal AI Search", "Ctrl+F / Ctrl+Space", "Search"),
    OPEN_FILE_EXPLORER("OPEN_FILE_EXPLORER", "Open Dual-Pane Explorer", "Win+E", "Files"),
    SHOW_DESKTOP_MINIMIZE_ALL("SHOW_DESKTOP_MINIMIZE_ALL", "Show Desktop (Minimize All)", "Win+D", "Windows"),
    SWITCH_NEXT_WINDOW("SWITCH_NEXT_WINDOW", "Cycle Active Windows", "Alt+Tab", "Windows"),
    MINIMIZE_ACTIVE_WINDOW("MINIMIZE_ACTIVE_WINDOW", "Minimize Active Window", "Esc", "Windows"),
    DESKTOP_NEXT("DESKTOP_NEXT", "Next Virtual Desktop", "Ctrl+Win+Right", "Virtual Desktops"),
    DESKTOP_PREV("DESKTOP_PREV", "Previous Virtual Desktop", "Ctrl+Win+Left", "Virtual Desktops"),
    DESKTOP_1("DESKTOP_1", "Switch to Desktop 1", "Ctrl+1", "Virtual Desktops"),
    DESKTOP_2("DESKTOP_2", "Switch to Desktop 2", "Ctrl+2", "Virtual Desktops"),
    DESKTOP_3("DESKTOP_3", "Switch to Desktop 3", "Ctrl+3", "Virtual Desktops"),
    DESKTOP_4("DESKTOP_4", "Switch to Desktop 4", "Ctrl+4", "Virtual Desktops"),
    CLIPBOARD_COPY("CLIPBOARD_COPY", "Copy Selected Item / Text", "Ctrl+C", "Edit"),
    CLIPBOARD_CUT("CLIPBOARD_CUT", "Cut Selected File / Item", "Ctrl+X", "Edit"),
    CLIPBOARD_PASTE("CLIPBOARD_PASTE", "Paste from Clipboard", "Ctrl+V", "Edit"),
    SELECT_ALL("SELECT_ALL", "Select All Items", "Ctrl+A", "Edit"),
    UNDO_ACTION("UNDO_ACTION", "Undo Last Edit", "Ctrl+Z", "Edit"),
    SAVE_ACTIVE("SAVE_ACTIVE", "Save Active Document", "Ctrl+S", "Edit"),
    OPEN_MEDIA_PLAYER("OPEN_MEDIA_PLAYER", "Open Media Player", "Ctrl+M", "Media"),
    SHOW_SHORTCUT_GUIDE("SHOW_SHORTCUT_GUIDE", "Keyboard Shortcut Guide", "Win+/ or F1", "Help");
}

data class ShortcutBinding(
    val action: DesktopShortcutAction,
    val customComboLabel: String = action.defaultCombo,
    val enabled: Boolean = true
)

data class ExternalDisplayInfo(
    val displayId: Int,
    val name: String,
    val isInternal: Boolean,
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val refreshRateHz: Float,
    val supportsPresentation: Boolean
) {
    val resolutionLabel: String get() = "${widthPx}x${heightPx}"
    val refreshLabel: String get() = "${refreshRateHz.toInt()}Hz"
}

data class ExternalDisplayProfile(
    val displayId: Int,
    val displayName: String,
    val scaleFactor: Float = 1.0f,
    val extendDesktopMode: Boolean = true,
    val mirrorHudWidgets: Boolean = true
)

data class DesktopClipboardBuffer(
    val itemId: Long? = null,
    val isCut: Boolean = false,
    val copiedTitle: String = "",
    val copiedKind: String = "",
    val copiedTargetRef: String = ""
)

object UltronDesktopEngine {

    /** Seeds default Virtual Desktops, Icons, Folders, and Widgets idempotently on first run. */
    suspend fun ensureSeeded(db: JarvisDatabase) = withContext(Dispatchers.IO) {
        val vDao = db.virtualDesktopDao()
        if (vDao.count() > 0) return@withContext

        val d1 = vDao.insert(
            VirtualDesktopEntity(
                name = "Main Command",
                sortOrder = 0,
                wallpaperPreset = "COCKPIT_HUD",
                gridCols = 6,
                gridRows = 4
            )
        )
        val d2 = vDao.insert(
            VirtualDesktopEntity(
                name = "Work & Code",
                sortOrder = 1,
                wallpaperPreset = "NEURAL_GRID",
                gridCols = 6,
                gridRows = 4
            )
        )
        val d3 = vDao.insert(
            VirtualDesktopEntity(
                name = "Media Studio",
                sortOrder = 2,
                wallpaperPreset = "QUANTUM_NEBULA",
                gridCols = 6,
                gridRows = 4
            )
        )
        val d4 = vDao.insert(
            VirtualDesktopEntity(
                name = "Files & Vault",
                sortOrder = 3,
                wallpaperPreset = "OBSIDIAN_METAL",
                gridCols = 6,
                gridRows = 4
            )
        )

        val iDao = db.desktopItemDao()
        // Desktop 1 default PC icons + 1 folder
        val toolsFolderId = iDao.insert(
            DesktopItemEntity(
                desktopId = d1,
                kind = "FOLDER",
                title = "System Tools",
                targetRef = "folder_system_tools",
                gridCol = 0,
                gridRow = 1,
                iconTintHex = 0xFFFFB74DL
            )
        )
        listOf(
            DesktopItemEntity(desktopId = d1, kind = "WINDOW_SHORTCUT", title = "This PC / Files", targetRef = UltronFloatingWindowType.FILE_EXPLORER.name, gridCol = 0, gridRow = 0, iconTintHex = 0xFF00E5FFL),
            DesktopItemEntity(desktopId = d1, kind = "WINDOW_SHORTCUT", title = "ULTRON Browser", targetRef = UltronFloatingWindowType.WEB_BROWSER.name, gridCol = 1, gridRow = 0, iconTintHex = 0xFF3DA5FFL),
            DesktopItemEntity(desktopId = d1, kind = "WINDOW_SHORTCUT", title = "AI Search", targetRef = UltronFloatingWindowType.UNIVERSAL_SEARCH.name, gridCol = 2, gridRow = 0, iconTintHex = 0xFFFFB74DL),
            DesktopItemEntity(desktopId = d1, kind = "WINDOW_SHORTCUT", title = "Music Studio", targetRef = UltronFloatingWindowType.AI_MUSIC_STUDIO.name, gridCol = 1, gridRow = 1, iconTintHex = 0xFF00E6A8L),
            DesktopItemEntity(desktopId = d1, kind = "WINDOW_SHORTCUT", title = "Control Center", targetRef = UltronFloatingWindowType.DESKTOP_CONTROL_CENTER.name, gridCol = 2, gridRow = 1, iconTintHex = 0xFFB388FFL),
            DesktopItemEntity(desktopId = d1, kind = "SYSTEM", title = "Android Apps", targetRef = "route:app_launcher", gridCol = 0, gridRow = 2, iconTintHex = 0xFF00E5FFL),
            DesktopItemEntity(desktopId = d1, kind = "SYSTEM", title = "AI Chat", targetRef = "route:chat", gridCol = 1, gridRow = 2, iconTintHex = 0xFF00E6A8L),
            // Items inside System Tools folder
            DesktopItemEntity(desktopId = d1, folderId = toolsFolderId, kind = "WINDOW_SHORTCUT", title = "Calculator", targetRef = UltronFloatingWindowType.CALCULATOR.name, gridCol = 0, gridRow = 0, iconTintHex = 0xFFA8ECFFL),
            DesktopItemEntity(desktopId = d1, folderId = toolsFolderId, kind = "WINDOW_SHORTCUT", title = "Clipboard", targetRef = UltronFloatingWindowType.CLIPBOARD_MANAGER.name, gridCol = 1, gridRow = 0, iconTintHex = 0xFFFFB74DL),
            DesktopItemEntity(desktopId = d1, folderId = toolsFolderId, kind = "WINDOW_SHORTCUT", title = "System Info", targetRef = UltronFloatingWindowType.SYSTEM_INFO.name, gridCol = 2, gridRow = 0, iconTintHex = 0xFF00E5FFL),
            DesktopItemEntity(desktopId = d1, folderId = toolsFolderId, kind = "WINDOW_SHORTCUT", title = "Text Editor", targetRef = UltronFloatingWindowType.TEXT_EDITOR.name, gridCol = 0, gridRow = 1, iconTintHex = 0xFF00E6A8L),
            // Desktop 2 icons
            DesktopItemEntity(desktopId = d2, kind = "WINDOW_SHORTCUT", title = "Code Editor", targetRef = UltronFloatingWindowType.TEXT_EDITOR.name, gridCol = 0, gridRow = 0, iconTintHex = 0xFF00E6A8L),
            DesktopItemEntity(desktopId = d2, kind = "SYSTEM", title = "Dev Studio", targetRef = "route:developer_studio", gridCol = 1, gridRow = 0, iconTintHex = 0xFF00E5FFL),
            DesktopItemEntity(desktopId = d2, kind = "SYSTEM", title = "Knowledge Base", targetRef = "route:knowledge_base", gridCol = 2, gridRow = 0, iconTintHex = 0xFF3DA5FFL),
            // Desktop 3 icons
            DesktopItemEntity(desktopId = d3, kind = "WINDOW_SHORTCUT", title = "AI Music Studio", targetRef = UltronFloatingWindowType.AI_MUSIC_STUDIO.name, gridCol = 0, gridRow = 0, iconTintHex = 0xFF00E6A8L),
            DesktopItemEntity(desktopId = d3, kind = "WINDOW_SHORTCUT", title = "Video Theater", targetRef = UltronFloatingWindowType.VIDEO_PLAYER.name, gridCol = 1, gridRow = 0, iconTintHex = 0xFFFF263DL),
            DesktopItemEntity(desktopId = d3, kind = "WINDOW_SHORTCUT", title = "Music Player", targetRef = UltronFloatingWindowType.MEDIA_PLAYER.name, gridCol = 2, gridRow = 0, iconTintHex = 0xFF00E5FFL),
            // Desktop 4 icons
            DesktopItemEntity(desktopId = d4, kind = "WINDOW_SHORTCUT", title = "Dual Explorer", targetRef = UltronFloatingWindowType.FILE_EXPLORER.name, gridCol = 0, gridRow = 0, iconTintHex = 0xFF00E5FFL),
            DesktopItemEntity(desktopId = d4, kind = "SYSTEM", title = "Privacy Vault", targetRef = "route:privacy", gridCol = 1, gridRow = 0, iconTintHex = 0xFFFF263DL)
        ).forEach { iDao.insert(it) }

        val wDao = db.desktopWidgetDao()
        listOf(
            DesktopWidgetEntity(desktopId = d1, widgetType = DesktopWidgetType.CLOCK.id, title = "Digital Clock", gridCol = 4, gridRow = 0, colSpan = 2, rowSpan = 1),
            DesktopWidgetEntity(desktopId = d1, widgetType = DesktopWidgetType.WEATHER.id, title = "Live Weather", gridCol = 4, gridRow = 1, colSpan = 2, rowSpan = 1),
            DesktopWidgetEntity(desktopId = d1, widgetType = DesktopWidgetType.BATTERY.id, title = "Battery", gridCol = 4, gridRow = 2, colSpan = 1, rowSpan = 1),
            DesktopWidgetEntity(desktopId = d1, widgetType = DesktopWidgetType.ARC_REACTOR.id, title = "Arc Core", gridCol = 5, gridRow = 2, colSpan = 1, rowSpan = 1),
            DesktopWidgetEntity(desktopId = d2, widgetType = DesktopWidgetType.TELEMETRY.id, title = "System Telemetry", gridCol = 4, gridRow = 0, colSpan = 2, rowSpan = 1),
            DesktopWidgetEntity(desktopId = d2, widgetType = DesktopWidgetType.QUICK_AI.id, title = "Quick AI Prompt", gridCol = 4, gridRow = 1, colSpan = 2, rowSpan = 1),
            DesktopWidgetEntity(desktopId = d3, widgetType = DesktopWidgetType.STORAGE.id, title = "Storage Usage", gridCol = 4, gridRow = 0, colSpan = 2, rowSpan = 1),
            DesktopWidgetEntity(desktopId = d4, widgetType = DesktopWidgetType.CALENDAR.id, title = "Calendar & Agenda", gridCol = 4, gridRow = 0, colSpan = 2, rowSpan = 1)
        ).forEach { wDao.insert(it) }
    }

    /** Finds the first unoccupied (col, row) grid slot on a desktop canvas. */
    fun findNextFreeGridCell(
        existingItems: List<DesktopItemEntity>,
        cols: Int = 6,
        rows: Int = 4
    ): Pair<Int, Int> {
        val occupied = existingItems.filter { it.folderId == null }.map { it.gridCol to it.gridRow }.toSet()
        for (c in 0 until cols.coerceAtLeast(1)) {
            for (r in 0 until rows.coerceAtLeast(1)) {
                if ((c to r) !in occupied) return c to r
            }
        }
        val idx = occupied.size
        return (idx % cols.coerceAtLeast(1)) to ((idx / cols.coerceAtLeast(1)) % rows.coerceAtLeast(1))
    }

    /** Re-packs desktop icons cleanly in grid order without overlapping. */
    fun autoAlignItems(
        items: List<DesktopItemEntity>,
        cols: Int = 6,
        rows: Int = 4
    ): List<DesktopItemEntity> {
        val topLevel = items.filter { it.folderId == null }
            .sortedWith(compareBy<DesktopItemEntity> { it.gridCol }.thenBy { it.gridRow }.thenBy { it.id })
        var col = 0
        var row = 0
        val maxR = rows.coerceAtLeast(1)
        val maxC = cols.coerceAtLeast(1)
        return topLevel.map { item ->
            val updated = item.copy(gridCol = col, gridRow = row)
            row++
            if (row >= maxR) {
                row = 0
                col = (col + 1).coerceAtMost(maxC - 1)
            }
            updated
        }
    }

    // ---- Customizable Keyboard Shortcuts ----

    fun loadShortcutBindings(rawJson: String): List<ShortcutBinding> {
        val overrides = mutableMapOf<String, Pair<String, Boolean>>()
        if (rawJson.isNotBlank()) {
            runCatching {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    overrides[o.optString("id")] = o.optString("combo") to o.optBoolean("enabled", true)
                }
            }
        }
        return DesktopShortcutAction.entries.map { act ->
            val ov = overrides[act.id]
            ShortcutBinding(
                action = act,
                customComboLabel = ov?.first?.ifBlank { act.defaultCombo } ?: act.defaultCombo,
                enabled = ov?.second ?: true
            )
        }
    }

    fun serializeShortcutBindings(bindings: List<ShortcutBinding>): String {
        val arr = JSONArray()
        bindings.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.action.id)
                put("combo", b.customComboLabel)
                put("enabled", b.enabled)
            })
        }
        return arr.toString()
    }

    fun matchKeyEvent(event: KeyEvent, bindings: List<ShortcutBinding>): DesktopShortcutAction? {
        if (event.action != KeyEvent.ACTION_DOWN) return null
        val enabledMap = bindings.associateBy { it.action }
        fun isEnabled(action: DesktopShortcutAction): Boolean = enabledMap[action]?.enabled ?: true

        val ctrl = event.isCtrlPressed
        val alt = event.isAltPressed
        val meta = event.isMetaPressed
        val code = event.keyCode

        val matched: DesktopShortcutAction? = when {
            (code == KeyEvent.KEYCODE_WINDOW || (meta && !ctrl && !alt && code == KeyEvent.KEYCODE_META_LEFT)) ->
                DesktopShortcutAction.TOGGLE_START_MENU
            meta && code == KeyEvent.KEYCODE_D -> DesktopShortcutAction.SHOW_DESKTOP_MINIMIZE_ALL
            meta && code == KeyEvent.KEYCODE_E -> DesktopShortcutAction.OPEN_FILE_EXPLORER
            (meta && code == KeyEvent.KEYCODE_SLASH) || code == KeyEvent.KEYCODE_F1 -> DesktopShortcutAction.SHOW_SHORTCUT_GUIDE
            ctrl && meta && code == KeyEvent.KEYCODE_DPAD_RIGHT -> DesktopShortcutAction.DESKTOP_NEXT
            ctrl && meta && code == KeyEvent.KEYCODE_DPAD_LEFT -> DesktopShortcutAction.DESKTOP_PREV
            ctrl && code == KeyEvent.KEYCODE_K -> DesktopShortcutAction.OPEN_COMMAND_PALETTE
            ctrl && (code == KeyEvent.KEYCODE_F || code == KeyEvent.KEYCODE_SPACE) -> DesktopShortcutAction.OPEN_UNIVERSAL_SEARCH
            ctrl && code == KeyEvent.KEYCODE_M -> DesktopShortcutAction.OPEN_MEDIA_PLAYER
            ctrl && code == KeyEvent.KEYCODE_C -> DesktopShortcutAction.CLIPBOARD_COPY
            ctrl && code == KeyEvent.KEYCODE_X -> DesktopShortcutAction.CLIPBOARD_CUT
            ctrl && code == KeyEvent.KEYCODE_V -> DesktopShortcutAction.CLIPBOARD_PASTE
            ctrl && code == KeyEvent.KEYCODE_A -> DesktopShortcutAction.SELECT_ALL
            ctrl && code == KeyEvent.KEYCODE_Z -> DesktopShortcutAction.UNDO_ACTION
            ctrl && code == KeyEvent.KEYCODE_S -> DesktopShortcutAction.SAVE_ACTIVE
            ctrl && code == KeyEvent.KEYCODE_1 -> DesktopShortcutAction.DESKTOP_1
            ctrl && code == KeyEvent.KEYCODE_2 -> DesktopShortcutAction.DESKTOP_2
            ctrl && code == KeyEvent.KEYCODE_3 -> DesktopShortcutAction.DESKTOP_3
            ctrl && code == KeyEvent.KEYCODE_4 -> DesktopShortcutAction.DESKTOP_4
            alt && code == KeyEvent.KEYCODE_TAB -> DesktopShortcutAction.SWITCH_NEXT_WINDOW
            code == KeyEvent.KEYCODE_ESCAPE -> DesktopShortcutAction.MINIMIZE_ACTIVE_WINDOW
            else -> null
        }
        return matched?.takeIf { isEnabled(it) }
    }

    // ---- Real DisplayManager External Display Inspection & Multi-Display Launch ----

    @Suppress("DEPRECATION")
    fun inspectConnectedDisplays(context: Context): List<ExternalDisplayInfo> {
        val dm = context.getSystemService(DisplayManager::class.java) ?: return emptyList()
        val presentationSet = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .map { it.displayId }
            .toSet()
        return dm.displays.map { d ->
            val metrics = DisplayMetrics()
            runCatching { d.getRealMetrics(metrics) }.onFailure { d.getMetrics(metrics) }
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) d.mode else null
            val width = mode?.physicalWidth ?: metrics.widthPixels
            val height = mode?.physicalHeight ?: metrics.heightPixels
            val hz = mode?.refreshRate ?: d.refreshRate
            ExternalDisplayInfo(
                displayId = d.displayId,
                name = d.name?.takeIf { it.isNotBlank() } ?: "Display ${d.displayId}",
                isInternal = d.displayId == Display.DEFAULT_DISPLAY,
                widthPx = width,
                heightPx = height,
                densityDpi = metrics.densityDpi,
                refreshRateHz = hz,
                supportsPresentation = d.displayId in presentationSet && d.displayId != Display.DEFAULT_DISPLAY
            )
        }
    }

    fun observeDisplaysFlow(context: Context): Flow<List<ExternalDisplayInfo>> = callbackFlow {
        val dm = context.getSystemService(DisplayManager::class.java)
        trySend(inspectConnectedDisplays(context))
        if (dm == null) {
            close()
            return@callbackFlow
        }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                trySend(inspectConnectedDisplays(context))
            }
            override fun onDisplayRemoved(displayId: Int) {
                trySend(inspectConnectedDisplays(context))
            }
            override fun onDisplayChanged(displayId: Int) {
                trySend(inspectConnectedDisplays(context))
            }
        }
        dm.registerDisplayListener(listener, null)
        awaitClose { dm.unregisterDisplayListener(listener) }
    }

    fun launchPackageOnDisplay(context: Context, packageName: String, displayId: Int): Pair<Boolean, String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return false to "Target display launch requires Android 8.0+."
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false to "No launcher activity found for $packageName."
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        return runCatching {
            val opts = ActivityOptions.makeBasic().apply {
                setLaunchDisplayId(displayId)
            }
            context.startActivity(launchIntent, opts.toBundle())
            true to "Launched $packageName on Display #$displayId."
        }.getOrElse { err ->
            false to "External display launch blocked by OS: ${err.localizedMessage ?: "Security/Display policy"}"
        }
    }

    fun serializeDisplayProfiles(profiles: List<ExternalDisplayProfile>): String {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(JSONObject().apply {
                put("displayId", p.displayId)
                put("displayName", p.displayName)
                put("scaleFactor", p.scaleFactor.toDouble())
                put("extendDesktopMode", p.extendDesktopMode)
                put("mirrorHudWidgets", p.mirrorHudWidgets)
            })
        }
        return arr.toString()
    }

    fun deserializeDisplayProfiles(raw: String): List<ExternalDisplayProfile> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ExternalDisplayProfile(
                            displayId = o.optInt("displayId", 0),
                            displayName = o.optString("displayName", "Display"),
                            scaleFactor = o.optDouble("scaleFactor", 1.0).toFloat().coerceIn(0.75f, 1.6f),
                            extendDesktopMode = o.optBoolean("extendDesktopMode", true),
                            mirrorHudWidgets = o.optBoolean("mirrorHudWidgets", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
