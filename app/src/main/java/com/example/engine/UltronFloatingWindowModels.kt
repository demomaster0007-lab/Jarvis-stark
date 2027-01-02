package com.example.engine

import java.util.UUID

enum class UltronWindowLifecycleState {
    OPEN,
    MINIMIZED,
    MAXIMIZED,
    RESTORED,
    CLOSING,
    CLOSED
}

enum class WindowSnapZone(val label: String) {
    NONE("Free"),
    LEFT("Left Half"),
    RIGHT("Right Half"),
    TOP("Top Half"),
    BOTTOM("Bottom Half"),
    TOP_LEFT("Top Left"),
    TOP_RIGHT("Top Right"),
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM_RIGHT("Bottom Right"),
    MAX("Fullscreen")
}

enum class UltronFloatingWindowType(
    val title: String,
    val defaultWidthDp: Int,
    val defaultHeightDp: Int,
    val minWidthDp: Int = 240,
    val minHeightDp: Int = 175
) {
    AI_MUSIC_STUDIO("AI Music Studio", 370, 290),
    MEDIA_PLAYER("ULTRON Music & Library", 370, 295),
    VIDEO_PLAYER("ULTRON Video Theater", 410, 285),
    UNIVERSAL_SEARCH("Universal AI Search", 420, 305),
    WEB_BROWSER("ULTRON Browser", 640, 430, minWidthDp = 320, minHeightDp = 260),
    CALCULATOR("Sci Calculator", 300, 275, minWidthDp = 220, minHeightDp = 210),
    TEXT_EDITOR("Text & Code Editor", 390, 280),
    CLIPBOARD_MANAGER("Clipboard Manager", 330, 250),
    SYSTEM_INFO("System Information", 360, 275),
    IMAGE_VIEWER("Image Viewer", 360, 275),
    FILE_EXPLORER("ULTRON Dual Explorer", 520, 330, minWidthDp = 320, minHeightDp = 220),
    DESKTOP_CONTROL_CENTER("Control Center & Quick Settings", 390, 310),
    NOTIFICATIONS_CENTER("Notification Center", 360, 300),
    SHORTCUTS_GUIDE("Keyboard Shortcuts & Mouse", 400, 300),
    EXTERNAL_DISPLAY("External Display Manager", 400, 300)
}

data class UltronFloatingWindowState(
    val type: UltronFloatingWindowType,
    val windowId: String = "${type.name}_${UUID.randomUUID().toString().take(8)}",
    val appId: String = type.name,
    val title: String = type.title,
    val desktopId: Long = 1L,
    val isOpen: Boolean = false,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val isFocused: Boolean = false,
    val lifecycleState: UltronWindowLifecycleState = if (isOpen) {
        if (isMinimized) UltronWindowLifecycleState.MINIMIZED
        else if (isMaximized) UltronWindowLifecycleState.MAXIMIZED
        else UltronWindowLifecycleState.OPEN
    } else UltronWindowLifecycleState.CLOSED,
    val xPx: Float = 24f,
    val yPx: Float = 20f,
    val widthDp: Int = type.defaultWidthDp,
    val heightDp: Int = type.defaultHeightDp,
    val previousXPx: Float = 24f,
    val previousYPx: Float = 20f,
    val previousWidthDp: Int = type.defaultWidthDp,
    val previousHeightDp: Int = type.defaultHeightDp,
    val zOrder: Float = 10f,
    val opacity: Float = 0.96f,
    val alwaysOnTop: Boolean = false,
    val snapMode: String = "NONE" // matches WindowSnapZone.name
) {
    val snapZone: WindowSnapZone
        get() = runCatching { WindowSnapZone.valueOf(snapMode.uppercase()) }.getOrDefault(WindowSnapZone.NONE)
}
