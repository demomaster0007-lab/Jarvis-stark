package com.example.engine

enum class UltronFloatingWindowType(val title: String, val defaultWidthDp: Int, val defaultHeightDp: Int) {
    AI_MUSIC_STUDIO("AI Music Studio", 370, 290),
    MEDIA_PLAYER("ULTRON Music & Library", 360, 280),
    VIDEO_PLAYER("ULTRON Video Theater", 390, 275),
    UNIVERSAL_SEARCH("Universal AI Search", 410, 300),
    WEB_BROWSER("ULTRON Browser", 430, 305)
}

data class UltronFloatingWindowState(
    val type: UltronFloatingWindowType,
    val isOpen: Boolean = false,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val xPx: Float = 24f,
    val yPx: Float = 24f,
    val widthDp: Int = type.defaultWidthDp,
    val heightDp: Int = type.defaultHeightDp,
    val zOrder: Float = 10f
)
