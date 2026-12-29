package com.example.engine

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
    UNIVERSAL_SEARCH("Universal AI Search", 410, 300),
    WEB_BROWSER("ULTRON Browser", 440, 310),
    CALCULATOR("Sci Calculator", 300, 275, minWidthDp = 220, minHeightDp = 210),
    TEXT_EDITOR("Text & Code Editor", 390, 280),
    CLIPBOARD_MANAGER("Clipboard Manager", 330, 250),
    SYSTEM_INFO("System Information", 360, 275),
    IMAGE_VIEWER("Image Viewer", 360, 275)
}

data class UltronFloatingWindowState(
    val type: UltronFloatingWindowType,
    val isOpen: Boolean = false,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val xPx: Float = 24f,
    val yPx: Float = 20f,
    val widthDp: Int = type.defaultWidthDp,
    val heightDp: Int = type.defaultHeightDp,
    val zOrder: Float = 10f,
    val opacity: Float = 0.96f,
    val alwaysOnTop: Boolean = false,
    val snapMode: String = "NONE" // "NONE" | "LEFT" | "RIGHT" | "MAX"
)
