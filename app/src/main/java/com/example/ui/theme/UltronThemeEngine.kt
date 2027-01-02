package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeCategory(val label: String) {
    FUTURISTIC("Futuristic"),
    PROFESSIONAL("Professional"),
    ENERGY("Energy"),
    WINDOWS("Windows OS"),
    CUSTOM("Custom")
}

enum class DesktopIconPackStyle(val id: String, val label: String) {
    ULTRON_HOLO("ULTRON_HOLO", "ULTRON Holo"),
    WINDOWS_FLUENT("WINDOWS_FLUENT", "Windows Fluent"),
    MINIMAL_LINE("MINIMAL_LINE", "Minimal Line"),
    METALLIC_MONO("METALLIC_MONO", "Metallic Mono");

    companion object {
        fun fromId(raw: String): DesktopIconPackStyle =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: ULTRON_HOLO
    }
}

enum class UltronPanelStyle(val id: String, val label: String) {
    GLASS_TRANSLUCENT("GLASS_TRANSLUCENT", "Glass"),
    HOLO_ANGULAR("HOLO_ANGULAR", "Angular HUD"),
    MATTE_SLATE("MATTE_SLATE", "Matte Slate");

    companion object {
        fun fromId(raw: String): UltronPanelStyle =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: GLASS_TRANSLUCENT
    }
}

/**
 * One-tap cinematic identity bundle combining theme, reactor, avatar lighting, icons, panel style, and sound.
 */
enum class UltronExperienceMode(val id: String, val title: String, val subtitle: String) {
    JARVIS("JARVIS", "JARVIS Mode", "Cyan, thin rings, calm glass & crisp telemetry"),
    ULTRON("ULTRON", "ULTRON Mode", "Graphite & silver, crimson/electric blue, angular");

    companion object {
        fun fromId(raw: String): UltronExperienceMode =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: JARVIS
    }
}

data class UltronModeBundle(
    val mode: UltronExperienceMode,
    val themeId: String,
    val reactorDesign: String,
    val reactorCoreHex: Long,
    val reactorRingHex: Long,
    val avatarStyle: String,
    val avatarEyeColor: String,
    val iconPackStyle: String,
    val panelStyle: String,
    val soundProfile: String
) {
    fun serialize(): String = JSONObject().apply {
        put("mode", mode.id)
        put("themeId", themeId)
        put("reactorDesign", reactorDesign)
        put("reactorCoreHex", reactorCoreHex)
        put("reactorRingHex", reactorRingHex)
        put("avatarStyle", avatarStyle)
        put("avatarEyeColor", avatarEyeColor)
        put("iconPackStyle", iconPackStyle)
        put("panelStyle", panelStyle)
        put("soundProfile", soundProfile)
    }.toString()

    companion object {
        fun defaultFor(mode: UltronExperienceMode): UltronModeBundle = when (mode) {
            UltronExperienceMode.JARVIS -> UltronModeBundle(
                mode = UltronExperienceMode.JARVIS,
                themeId = "ARC_REACTOR_CYAN",
                reactorDesign = "CLASSIC_CIRCULAR",
                reactorCoreHex = 0xFFEAFBFF,
                reactorRingHex = 0xFF4F8CFF,
                avatarStyle = "AVATAR_HOLO",
                avatarEyeColor = "CYAN",
                iconPackStyle = "MINIMAL_LINE",
                panelStyle = "GLASS_TRANSLUCENT",
                soundProfile = "CALM"
            )
            UltronExperienceMode.ULTRON -> UltronModeBundle(
                mode = UltronExperienceMode.ULTRON,
                themeId = "ULTRON_CRIMSON",
                reactorDesign = "ULTRON_SIGNATURE",
                reactorCoreHex = 0xFFFF5A5A,
                reactorRingHex = 0xFF4F8CFF,
                avatarStyle = "AVATAR_ULTRON_3D",
                avatarEyeColor = "CRIMSON",
                iconPackStyle = "METALLIC_MONO",
                panelStyle = "HOLO_ANGULAR",
                soundProfile = "TACTICAL"
            )
        }

        fun deserialize(raw: String?, mode: UltronExperienceMode): UltronModeBundle {
            val fallback = defaultFor(mode)
            if (raw.isNullOrBlank()) return fallback
            return runCatching {
                val o = JSONObject(raw)
                UltronModeBundle(
                    mode = mode,
                    themeId = o.optString("themeId", fallback.themeId).ifBlank { fallback.themeId },
                    reactorDesign = o.optString("reactorDesign", fallback.reactorDesign).ifBlank { fallback.reactorDesign },
                    reactorCoreHex = o.optLong("reactorCoreHex", fallback.reactorCoreHex),
                    reactorRingHex = o.optLong("reactorRingHex", fallback.reactorRingHex),
                    avatarStyle = o.optString("avatarStyle", fallback.avatarStyle).ifBlank { fallback.avatarStyle },
                    avatarEyeColor = o.optString("avatarEyeColor", fallback.avatarEyeColor).ifBlank { fallback.avatarEyeColor },
                    iconPackStyle = o.optString("iconPackStyle", fallback.iconPackStyle).ifBlank { fallback.iconPackStyle },
                    panelStyle = o.optString("panelStyle", fallback.panelStyle).ifBlank { fallback.panelStyle },
                    soundProfile = o.optString("soundProfile", fallback.soundProfile).ifBlank { fallback.soundProfile }
                )
            }.getOrDefault(fallback)
        }
    }
}

enum class ThemeMaterial(val label: String) {
    BRUSHED_TITANIUM("Brushed Titanium"),
    DARK_GUNMETAL("Dark Gunmetal"),
    MATTE_BLACK("Matte Black"),
    POLISHED_METAL("Polished Metal"),
    CARBON_FIBRE("Carbon Fibre"),
    FROSTED_GLASS("Frosted Glass"),
    HOLOGRAPHIC_GLASS("Holographic Glass"),
    CERAMIC_TECH("Ceramic Tech")
}

enum class ThemeAnimationStyle(val label: String, val speedMultiplier: Float) {
    PRECISION("Precision", 1.0f),
    HOLOGRAPHIC("Holographic", 0.9f),
    PLASMA_FLOW("Plasma Flow", 1.25f),
    QUANTUM_DRIFT("Quantum Drift", 0.8f),
    EXECUTIVE_CALM("Executive Calm", 0.55f),
    CRIMSON_PULSE("Crimson Pulse", 1.1f)
}

enum class WallpaperPreset(val label: String) {
    COCKPIT_HUD("Cockpit HUD"),
    QUANTUM_NEBULA("Quantum Nebula"),
    OBSIDIAN_METAL("Obsidian Metal"),
    HOLO_EARTH("Holographic Globe"),
    NEURAL_GRID("Neural Grid"),
    PURE_VOID("Pure Dark Void"),
    PROCEDURAL_CARBON("Carbon Fibre"),
    PROCEDURAL_ARCTIC("Arctic Minimal"),
    CUSTOM_URI("Device Photo")
}

enum class WallpaperFitMode(val label: String) {
    FILL_CROP("Fill Crop"),
    FIT("Fit"),
    STRETCH("Stretch")
}

/**
 * Complete centralized specification driving every visual surface, material,
 * wallpaper, typography scale, border, corner radius, shadow, glow, animation,
 * avatar environment, and Arc Reactor palette across the entire ULTRON AI OS.
 */
data class UltronThemeSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: ThemeCategory,
    val isLightTheme: Boolean = false,
    val isBuiltIn: Boolean = true,
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long,
    val backgroundHex: Long,
    val secondaryBgHex: Long,
    val surfaceHex: Long,
    val surfaceElevatedHex: Long,
    val textPrimaryHex: Long,
    val textSecondaryHex: Long,
    val textMutedHex: Long,
    val borderHex: Long,
    val glowHex: Long,
    val reactorCoreHex: Long,
    val reactorRingHex: Long,
    val material: ThemeMaterial = ThemeMaterial.BRUSHED_TITANIUM,
    val animationStyle: ThemeAnimationStyle = ThemeAnimationStyle.PRECISION,
    val wallpaperPreset: WallpaperPreset = WallpaperPreset.COCKPIT_HUD,
    val customWallpaperUri: String = "",
    val wallpaperFit: WallpaperFitMode = WallpaperFitMode.FILL_CROP,
    val wallpaperBlur: Float = 0f,               // 0..1 -> 0..16dp
    val wallpaperBrightness: Float = 0.65f,      // 0.1..1.0
    val wallpaperOverlayAlpha: Float = 0.55f,    // 0.0..0.95
    // Fine-grained customization controls
    val backgroundBrightness: Float = 1.0f,      // 0.6..1.25
    val surfaceOpacity: Float = 0.86f,           // 0.35..1.0
    val borderThicknessDp: Float = 1.0f,         // 0.5..2.5
    val cornerRadiusDp: Float = 14.0f,           // 4..24
    val shadowIntensity: Float = 0.55f,          // 0..1
    val blurIntensity: Float = 0.25f,            // 0..1
    val glowIntensity: Float = 0.72f,            // 0..1.5
    val animationSpeed: Float = 1.0f,            // 0.2..2.2
    val particleDensity: Float = 0.65f,          // 0..1
    val windowTransparency: Float = 0.92f,       // 0.45..1.0
    val taskbarOpacity: Float = 0.94f,           // 0.45..1.0
    val iconScale: Float = 1.0f,                 // 0.85..1.25
    val fontScale: Float = 1.0f,                 // 0.85..1.20
    val fontWeightLevel: Int = 1,                // 0 = light, 1 = normal, 2 = medium/bold
    val uiSpacingDp: Float = 12.0f,              // 6..20
    val panelDensity: Float = 1.0f               // 0.8..1.25
) {
    val primaryColor: Color get() = Color(primaryHex.toInt())
    val secondaryColor: Color get() = Color(secondaryHex.toInt())
    val accentColor: Color get() = Color(accentHex.toInt())
    val backgroundColor: Color get() = Color(backgroundHex.toInt())
    val secondaryBgColor: Color get() = Color(secondaryBgHex.toInt())
    val surfaceColor: Color get() = Color(surfaceHex.toInt())
    val surfaceElevatedColor: Color get() = Color(surfaceElevatedHex.toInt())
    val textPrimaryColor: Color get() = Color(textPrimaryHex.toInt())
    val textSecondaryColor: Color get() = Color(textSecondaryHex.toInt())
    val textMutedColor: Color get() = Color(textMutedHex.toInt())
    val borderColor: Color get() = Color(borderHex.toInt())
    val glowColor: Color get() = Color(glowHex.toInt())
    val reactorCoreColor: Color get() = Color(reactorCoreHex.toInt())
    val reactorRingColor: Color get() = Color(reactorRingHex.toInt())

    /** 5 representative colors for theme preview cards: [bg, surface, primary, secondary, accent]. */
    fun swatchColors(): List<Color> = listOf(
        backgroundColor,
        surfaceElevatedColor,
        primaryColor,
        secondaryColor,
        accentColor
    )

    fun serialize(): String = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("subtitle", subtitle)
        put("category", category.name)
        put("isLightTheme", isLightTheme)
        put("isBuiltIn", isBuiltIn)
        put("primaryHex", primaryHex)
        put("secondaryHex", secondaryHex)
        put("accentHex", accentHex)
        put("backgroundHex", backgroundHex)
        put("secondaryBgHex", secondaryBgHex)
        put("surfaceHex", surfaceHex)
        put("surfaceElevatedHex", surfaceElevatedHex)
        put("textPrimaryHex", textPrimaryHex)
        put("textSecondaryHex", textSecondaryHex)
        put("textMutedHex", textMutedHex)
        put("borderHex", borderHex)
        put("glowHex", glowHex)
        put("reactorCoreHex", reactorCoreHex)
        put("reactorRingHex", reactorRingHex)
        put("material", material.name)
        put("animationStyle", animationStyle.name)
        put("wallpaperPreset", wallpaperPreset.name)
        put("customWallpaperUri", customWallpaperUri)
        put("wallpaperFit", wallpaperFit.name)
        put("wallpaperBlur", wallpaperBlur.toDouble())
        put("wallpaperBrightness", wallpaperBrightness.toDouble())
        put("wallpaperOverlayAlpha", wallpaperOverlayAlpha.toDouble())
        put("backgroundBrightness", backgroundBrightness.toDouble())
        put("surfaceOpacity", surfaceOpacity.toDouble())
        put("borderThicknessDp", borderThicknessDp.toDouble())
        put("cornerRadiusDp", cornerRadiusDp.toDouble())
        put("shadowIntensity", shadowIntensity.toDouble())
        put("blurIntensity", blurIntensity.toDouble())
        put("glowIntensity", glowIntensity.toDouble())
        put("animationSpeed", animationSpeed.toDouble())
        put("particleDensity", particleDensity.toDouble())
        put("windowTransparency", windowTransparency.toDouble())
        put("taskbarOpacity", taskbarOpacity.toDouble())
        put("iconScale", iconScale.toDouble())
        put("fontScale", fontScale.toDouble())
        put("fontWeightLevel", fontWeightLevel)
        put("uiSpacingDp", uiSpacingDp.toDouble())
        put("panelDensity", panelDensity.toDouble())
    }.toString()

    companion object {
        val BUILT_IN_COLOR_SWATCHES: List<Pair<String, Long>> = listOf(
            "Cyan" to 0xFF00CFFF,
            "Blue" to 0xFF3DA5FF,
            "Ice" to 0xFFA8ECFF,
            "Crimson" to 0xFFFF263D,
            "Emerald" to 0xFF00E6A8,
            "Amber" to 0xFFFFB74D,
            "Gold" to 0xFFFFC145,
            "Violet" to 0xFFB388FF,
            "Silver" to 0xFFC5D5E4,
            "Graphite" to 0xFF7B8FA6,
            "White" to 0xFFF3F8FF,
            "Deep Black" to 0xFF05080D
        )

        fun deserialize(raw: String, fallback: UltronThemeSpec = UltronThemeLibrary.ULTRON_SIGNATURE): UltronThemeSpec {
            if (raw.isBlank()) return fallback
            return runCatching {
                val o = JSONObject(raw)
                UltronThemeSpec(
                    id = o.optString("id", fallback.id).ifBlank { fallback.id },
                    name = o.optString("name", fallback.name).ifBlank { fallback.name },
                    subtitle = o.optString("subtitle", fallback.subtitle),
                    category = runCatching { ThemeCategory.valueOf(o.optString("category")) }.getOrDefault(fallback.category),
                    isLightTheme = o.optBoolean("isLightTheme", fallback.isLightTheme),
                    isBuiltIn = o.optBoolean("isBuiltIn", false),
                    primaryHex = o.optLong("primaryHex", fallback.primaryHex),
                    secondaryHex = o.optLong("secondaryHex", fallback.secondaryHex),
                    accentHex = o.optLong("accentHex", fallback.accentHex),
                    backgroundHex = o.optLong("backgroundHex", fallback.backgroundHex),
                    secondaryBgHex = o.optLong("secondaryBgHex", fallback.secondaryBgHex),
                    surfaceHex = o.optLong("surfaceHex", fallback.surfaceHex),
                    surfaceElevatedHex = o.optLong("surfaceElevatedHex", fallback.surfaceElevatedHex),
                    textPrimaryHex = o.optLong("textPrimaryHex", fallback.textPrimaryHex),
                    textSecondaryHex = o.optLong("textSecondaryHex", fallback.textSecondaryHex),
                    textMutedHex = o.optLong("textMutedHex", fallback.textMutedHex),
                    borderHex = o.optLong("borderHex", fallback.borderHex),
                    glowHex = o.optLong("glowHex", fallback.glowHex),
                    reactorCoreHex = o.optLong("reactorCoreHex", fallback.reactorCoreHex),
                    reactorRingHex = o.optLong("reactorRingHex", fallback.reactorRingHex),
                    material = runCatching { ThemeMaterial.valueOf(o.optString("material")) }.getOrDefault(fallback.material),
                    animationStyle = runCatching { ThemeAnimationStyle.valueOf(o.optString("animationStyle")) }.getOrDefault(fallback.animationStyle),
                    wallpaperPreset = runCatching { WallpaperPreset.valueOf(o.optString("wallpaperPreset")) }.getOrDefault(fallback.wallpaperPreset),
                    customWallpaperUri = o.optString("customWallpaperUri", ""),
                    wallpaperFit = runCatching { WallpaperFitMode.valueOf(o.optString("wallpaperFit")) }.getOrDefault(fallback.wallpaperFit),
                    wallpaperBlur = o.optDouble("wallpaperBlur", fallback.wallpaperBlur.toDouble()).toFloat().coerceIn(0f, 1f),
                    wallpaperBrightness = o.optDouble("wallpaperBrightness", fallback.wallpaperBrightness.toDouble()).toFloat().coerceIn(0.1f, 1f),
                    wallpaperOverlayAlpha = o.optDouble("wallpaperOverlayAlpha", fallback.wallpaperOverlayAlpha.toDouble()).toFloat().coerceIn(0f, 0.95f),
                    backgroundBrightness = o.optDouble("backgroundBrightness", fallback.backgroundBrightness.toDouble()).toFloat().coerceIn(0.6f, 1.25f),
                    surfaceOpacity = o.optDouble("surfaceOpacity", fallback.surfaceOpacity.toDouble()).toFloat().coerceIn(0.35f, 1f),
                    borderThicknessDp = o.optDouble("borderThicknessDp", fallback.borderThicknessDp.toDouble()).toFloat().coerceIn(0.5f, 2.5f),
                    cornerRadiusDp = o.optDouble("cornerRadiusDp", fallback.cornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 28f),
                    shadowIntensity = o.optDouble("shadowIntensity", fallback.shadowIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                    blurIntensity = o.optDouble("blurIntensity", fallback.blurIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
                    glowIntensity = o.optDouble("glowIntensity", fallback.glowIntensity.toDouble()).toFloat().coerceIn(0f, 1.5f),
                    animationSpeed = o.optDouble("animationSpeed", fallback.animationSpeed.toDouble()).toFloat().coerceIn(0.2f, 2.2f),
                    particleDensity = o.optDouble("particleDensity", fallback.particleDensity.toDouble()).toFloat().coerceIn(0f, 1f),
                    windowTransparency = o.optDouble("windowTransparency", fallback.windowTransparency.toDouble()).toFloat().coerceIn(0.45f, 1f),
                    taskbarOpacity = o.optDouble("taskbarOpacity", fallback.taskbarOpacity.toDouble()).toFloat().coerceIn(0.45f, 1f),
                    iconScale = o.optDouble("iconScale", fallback.iconScale.toDouble()).toFloat().coerceIn(0.85f, 1.25f),
                    fontScale = o.optDouble("fontScale", fallback.fontScale.toDouble()).toFloat().coerceIn(0.85f, 1.20f),
                    fontWeightLevel = o.optInt("fontWeightLevel", fallback.fontWeightLevel).coerceIn(0, 2),
                    uiSpacingDp = o.optDouble("uiSpacingDp", fallback.uiSpacingDp.toDouble()).toFloat().coerceIn(6f, 20f),
                    panelDensity = o.optDouble("panelDensity", fallback.panelDensity.toDouble()).toFloat().coerceIn(0.8f, 1.25f)
                )
            }.getOrDefault(fallback)
        }

        fun serializeList(list: List<UltronThemeSpec>): String {
            val arr = JSONArray()
            list.forEach { arr.put(JSONObject(it.serialize())) }
            return arr.toString()
        }

        fun deserializeList(raw: String): List<UltronThemeSpec> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        add(deserialize(arr.getJSONObject(i).toString()))
                    }
                }
            }.getOrDefault(emptyList())
        }

        /** Computes the WCAG luminance contrast ratio between foreground and background (1.0 .. 21.0). */
        fun contrastRatio(foreground: Color, background: Color): Float {
            val bgLum = background.luminance()
            val fgLum = foreground.luminance()
            val lighter = maxOf(bgLum, fgLum)
            val darker = minOf(bgLum, fgLum)
            return (lighter + 0.05f) / (darker + 0.05f)
        }

        /** Formats an ARGB Long hex color into a crisp #RRGGBB string. */
        fun formatHex(argb: Long): String = "#%06X".format(argb and 0x00FFFFFFL)

        /** Ensures legible WCAG contrast (>= 4.5:1) for foreground labels against any custom surface color. */
        fun ensureReadableOn(foreground: Color, background: Color): Color {
            val ratio = contrastRatio(foreground, background)
            if (ratio >= 4.5f) return foreground
            return if (background.luminance() > 0.45f) Color(0xFF0B1220) else Color(0xFFE8F1FF)
        }

        fun contrastRatio(fgHex: Long, bgHex: Long): Float =
            contrastRatio(Color(fgHex.toInt()), Color(bgHex.toInt()))

        fun hasReadableContrast(fgHex: Long, bgHex: Long, minRatio: Float = 4.5f): Boolean =
            contrastRatio(fgHex, bgHex) >= minRatio
    }
}

/**
 * Resolved immutable tokens exposed via CompositionLocal for ultra-fast,
 * allocation-free reads inside every Card, Window, Taskbar, Header, and Canvas.
 */
data class UltronThemeTokens(
    val spec: UltronThemeSpec,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val background: Color,
    val secondaryBg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val border: Color,
    val glow: Color,
    val reactorCore: Color,
    val reactorRing: Color,
    val isLight: Boolean,
    val material: ThemeMaterial,
    val cornerRadius: Dp,
    val borderThickness: Dp,
    val uiSpacing: Dp,
    val shadowElevation: Dp,
    val surfaceOpacity: Float,
    val windowOpacity: Float,
    val taskbarOpacity: Float,
    val glowIntensity: Float,
    val particleDensity: Float,
    val iconScale: Float,
    val fontSizeScale: Float = 1.0f,
    val backgroundStyle: String = "GRADIENT",
    val glassBlurEnabled: Boolean = true,
    val animationLevel: String = "NORMAL",
    val hapticsEnabled: Boolean = true,
    val themeMode: String = "DARK",
    val panelStyle: UltronPanelStyle = UltronPanelStyle.GLASS_TRANSLUCENT,
    val blurSupported: Boolean = false
) {
    val spaceXs: Dp get() = 4.dp
    val spaceSm: Dp get() = 8.dp
    val spaceMd: Dp get() = 12.dp
    val spaceLg: Dp get() = 16.dp
    val spaceXl: Dp get() = 24.dp
    val bubbleRadius: Dp get() = 16.dp
    val touchTargetMin: Dp get() = 48.dp
    val borderStrong: Color get() = primary.copy(alpha = 0.55f)
    val borderSubtleHairline: Color get() = if (isLight) Color(0x1A0B1220) else Color(0x1AE8F1FF)
    val success: Color get() = if (isLight) Color(0xFF1A8A4A) else Color(0xFF2ECC71)
    val warning: Color get() = if (isLight) Color(0xFF9A6700) else Color(0xFFFFB020)
    val error: Color get() = if (isLight) Color(0xFFC82828) else Color(0xFFFF5A5A)
}

/**
 * Complete library of 20 original, carefully engineered themes spanning
 * Futuristic Technology (8), Premium Professional (7), and Advanced Energy (5).
 */
object UltronThemeLibrary {

    // ---- A. FUTURISTIC TECHNOLOGY THEMES (8) ----

    val ULTRON_SIGNATURE = UltronThemeSpec(
        id = "ULTRON_SIGNATURE",
        name = "ULTRON Signature",
        subtitle = "Dark metallic black, titanium silver & electric cyan",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF00CFFF,
        secondaryHex = 0xFFFF263D,
        accentHex = 0xFFA8ECFF,
        backgroundHex = 0xFF03070D,
        secondaryBgHex = 0xFF091019,
        surfaceHex = 0xFF0D1620,
        surfaceElevatedHex = 0xFF152230,
        textPrimaryHex = 0xFFF3F8FF,
        textSecondaryHex = 0xFFB3C7DA,
        textMutedHex = 0xFF6B859E,
        borderHex = 0x5E00CFFF,
        glowHex = 0xFF00CFFF,
        reactorCoreHex = 0xFF00CFFF,
        reactorRingHex = 0xFFFF263D,
        material = ThemeMaterial.BRUSHED_TITANIUM,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.COCKPIT_HUD
    )

    val IRON_TECH = UltronThemeSpec(
        id = "IRON_TECH",
        name = "Iron Technology",
        subtitle = "Metallic gunmetal & industrial cyan energy",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF42D6FF,
        secondaryHex = 0xFFFFB74D,
        accentHex = 0xFF9FB8CC,
        backgroundHex = 0xFF070B10,
        secondaryBgHex = 0xFF101821,
        surfaceHex = 0xFF141D27,
        surfaceElevatedHex = 0xFF1D2936,
        textPrimaryHex = 0xFFF2F7FC,
        textSecondaryHex = 0xFFB0C1D1,
        textMutedHex = 0xFF6E8296,
        borderHex = 0x6242D6FF,
        glowHex = 0xFF42D6FF,
        reactorCoreHex = 0xFF6BE3FF,
        reactorRingHex = 0xFFFFB74D,
        material = ThemeMaterial.DARK_GUNMETAL,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_METAL,
        cornerRadiusDp = 10f,
        borderThicknessDp = 1.2f
    )

    val STARK_INSPIRED = UltronThemeSpec(
        id = "STARK_INSPIRED",
        name = "Apex Aero Navy",
        subtitle = "Original silver, deep navy & precision circular HUD",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF5CE1FF,
        secondaryHex = 0xFFCFE2F3,
        accentHex = 0xFF3DA5FF,
        backgroundHex = 0xFF020814,
        secondaryBgHex = 0xFF071326,
        surfaceHex = 0xFF0B1A30,
        surfaceElevatedHex = 0xFF122642,
        textPrimaryHex = 0xFFF4F9FF,
        textSecondaryHex = 0xFFB8CCE0,
        textMutedHex = 0xFF6E8AAD,
        borderHex = 0x665CE1FF,
        glowHex = 0xFF3DA5FF,
        reactorCoreHex = 0xFF8BEAFF,
        reactorRingHex = 0xFF3DA5FF,
        material = ThemeMaterial.POLISHED_METAL,
        animationStyle = ThemeAnimationStyle.HOLOGRAPHIC,
        wallpaperPreset = WallpaperPreset.HOLO_EARTH,
        cornerRadiusDp = 16f
    )

    val QUANTUM_CORE = UltronThemeSpec(
        id = "QUANTUM_CORE",
        name = "Quantum Core",
        subtitle = "Deep navy, blue-white energy & quantum particles",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF7AE8FF,
        secondaryHex = 0xFF5E8BFF,
        accentHex = 0xFFE3F7FF,
        backgroundHex = 0xFF030714,
        secondaryBgHex = 0xFF091229,
        surfaceHex = 0xFF0C1730,
        surfaceElevatedHex = 0xFF142447,
        textPrimaryHex = 0xFFF2F8FF,
        textSecondaryHex = 0xFFB6C9E6,
        textMutedHex = 0xFF6B84B0,
        borderHex = 0x5C7AE8FF,
        glowHex = 0xFF7AE8FF,
        reactorCoreHex = 0xFFE3F7FF,
        reactorRingHex = 0xFF5E8BFF,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.QUANTUM_DRIFT,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        particleDensity = 0.9f
    )

    val CYBERNETIC = UltronThemeSpec(
        id = "CYBERNETIC",
        name = "Cybernetic Intelligence",
        subtitle = "Black titanium, cyan circuits & precision geometry",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF00F0D8,
        secondaryHex = 0xFF00B8FF,
        accentHex = 0xFF8CF7EE,
        backgroundHex = 0xFF04080A,
        secondaryBgHex = 0xFF0B1217,
        surfaceHex = 0xFF0E171C,
        surfaceElevatedHex = 0xFF16242B,
        textPrimaryHex = 0xFFEFFFFC,
        textSecondaryHex = 0xFFA5CCC8,
        textMutedHex = 0xFF5E8C88,
        borderHex = 0x6000F0D8,
        glowHex = 0xFF00F0D8,
        reactorCoreHex = 0xFF00F0D8,
        reactorRingHex = 0xFF00B8FF,
        material = ThemeMaterial.CARBON_FIBRE,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.NEURAL_GRID,
        cornerRadiusDp = 6f,
        borderThicknessDp = 1.15f
    )

    val HOLOGRAPHIC_OS = UltronThemeSpec(
        id = "HOLOGRAPHIC_OS",
        name = "Holographic OS",
        subtitle = "Translucent glass panels & luminous blue outlines",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF69D2FF,
        secondaryHex = 0xFFAEEBFF,
        accentHex = 0xFF3E9BFF,
        backgroundHex = 0xFF040B16,
        secondaryBgHex = 0xFF0A1829,
        surfaceHex = 0xFF0D2036,
        surfaceElevatedHex = 0xFF15304D,
        textPrimaryHex = 0xFFF5FAFF,
        textSecondaryHex = 0xFFBCD8F0,
        textMutedHex = 0xFF7097B8,
        borderHex = 0x7A69D2FF,
        glowHex = 0xFF69D2FF,
        reactorCoreHex = 0xFF9EE8FF,
        reactorRingHex = 0xFF3E9BFF,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.HOLOGRAPHIC,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        surfaceOpacity = 0.64f,
        windowTransparency = 0.78f,
        blurIntensity = 0.65f,
        cornerRadiusDp = 18f
    )

    val DARK_MATTER = UltronThemeSpec(
        id = "DARK_MATTER",
        name = "Dark Matter",
        subtitle = "Deep void surfaces & subtle indigo-violet depth",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF8C9EFF,
        secondaryHex = 0xFF7C4DFF,
        accentHex = 0xFFC5CAE9,
        backgroundHex = 0xFF030308,
        secondaryBgHex = 0xFF090814,
        surfaceHex = 0xFF0D0C1C,
        surfaceElevatedHex = 0xFF16142C,
        textPrimaryHex = 0xFFF1F2FF,
        textSecondaryHex = 0xFFB0B3D6,
        textMutedHex = 0xFF686C96,
        borderHex = 0x568C9EFF,
        glowHex = 0xFF7C4DFF,
        reactorCoreHex = 0xFFB388FF,
        reactorRingHex = 0xFF536DFE,
        material = ThemeMaterial.MATTE_BLACK,
        animationStyle = ThemeAnimationStyle.QUANTUM_DRIFT,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        glowIntensity = 0.58f
    )

    val PLASMA_ENERGY = UltronThemeSpec(
        id = "PLASMA_ENERGY",
        name = "Plasma Energy",
        subtitle = "Deep black, controlled plasma blue & flowing arcs",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF29B6FF,
        secondaryHex = 0xFF70FFFF,
        accentHex = 0xFFD9F7FF,
        backgroundHex = 0xFF02060E,
        secondaryBgHex = 0xFF081121,
        surfaceHex = 0xFF0B1629,
        surfaceElevatedHex = 0xFF132440,
        textPrimaryHex = 0xFFF0F9FF,
        textSecondaryHex = 0xFFACCBE6,
        textMutedHex = 0xFF6285A8,
        borderHex = 0x6E29B6FF,
        glowHex = 0xFF29B6FF,
        reactorCoreHex = 0xFF70FFFF,
        reactorRingHex = 0xFF2979FF,
        material = ThemeMaterial.POLISHED_METAL,
        animationStyle = ThemeAnimationStyle.PLASMA_FLOW,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        glowIntensity = 0.95f,
        particleDensity = 0.85f
    )

    // ---- B. PREMIUM PROFESSIONAL THEMES (7) ----

    val OBSIDIAN_BLACK = UltronThemeSpec(
        id = "OBSIDIAN_BLACK",
        name = "Obsidian Black",
        subtitle = "Deep obsidian, brushed metal & crisp silver trim",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFFC5D2DF,
        secondaryHex = 0xFF6B859E,
        accentHex = 0xFFEAF1F8,
        backgroundHex = 0xFF040507,
        secondaryBgHex = 0xFF0A0C10,
        surfaceHex = 0xFF101318,
        surfaceElevatedHex = 0xFF181C24,
        textPrimaryHex = 0xFFF2F5F8,
        textSecondaryHex = 0xFFB0B8C2,
        textMutedHex = 0xFF6C7682,
        borderHex = 0x45C5D2DF,
        glowHex = 0xFF9FB2C6,
        reactorCoreHex = 0xFFD9E6F2,
        reactorRingHex = 0xFF6B859E,
        material = ThemeMaterial.BRUSHED_TITANIUM,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_METAL,
        glowIntensity = 0.4f,
        particleDensity = 0.25f
    )

    val TITANIUM_SILVER = UltronThemeSpec(
        id = "TITANIUM_SILVER",
        name = "Titanium Silver",
        subtitle = "Graphite housing, metallic silver & crisp white",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFFDCE6F0,
        secondaryHex = 0xFF8AA4BF,
        accentHex = 0xFFFFFFFF,
        backgroundHex = 0xFF0E1217,
        secondaryBgHex = 0xFF161C24,
        surfaceHex = 0xFF1B222B,
        surfaceElevatedHex = 0xFF252E3A,
        textPrimaryHex = 0xFFF8FAFC,
        textSecondaryHex = 0xFFC4D0DC,
        textMutedHex = 0xFF8292A3,
        borderHex = 0x5ADCE6F0,
        glowHex = 0xFFBFD4E8,
        reactorCoreHex = 0xFFF3F8FF,
        reactorRingHex = 0xFF8AA4BF,
        material = ThemeMaterial.POLISHED_METAL,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_METAL,
        glowIntensity = 0.45f
    )

    val MIDNIGHT_BLUE = UltronThemeSpec(
        id = "MIDNIGHT_BLUE",
        name = "Midnight Blue",
        subtitle = "Tailored navy surfaces & restrained sapphire glow",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFF4A9EFF,
        secondaryHex = 0xFF8CC5FF,
        accentHex = 0xFFD6E9FF,
        backgroundHex = 0xFF040A18,
        secondaryBgHex = 0xFF09142B,
        surfaceHex = 0xFF0E1C36,
        surfaceElevatedHex = 0xFF16294D,
        textPrimaryHex = 0xFFF2F7FF,
        textSecondaryHex = 0xFFB0C6E0,
        textMutedHex = 0xFF6B85A8,
        borderHex = 0x564A9EFF,
        glowHex = 0xFF4A9EFF,
        reactorCoreHex = 0xFF7EC2FF,
        reactorRingHex = 0xFF2962FF,
        material = ThemeMaterial.CERAMIC_TECH,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.COCKPIT_HUD,
        glowIntensity = 0.55f
    )

    val CARBON_FIBRE = UltronThemeSpec(
        id = "CARBON_FIBRE",
        name = "Carbon Fibre",
        subtitle = "Woven carbon texture & controlled cyan accents",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFF00C2E0,
        secondaryHex = 0xFF90A4AE,
        accentHex = 0xFFE0F7FA,
        backgroundHex = 0xFF060708,
        secondaryBgHex = 0xFF0D0F12,
        surfaceHex = 0xFF121519,
        surfaceElevatedHex = 0xFF1B1F26,
        textPrimaryHex = 0xFFF0F4F7,
        textSecondaryHex = 0xFFADB8C2,
        textMutedHex = 0xFF6D7A86,
        borderHex = 0x5200C2E0,
        glowHex = 0xFF00C2E0,
        reactorCoreHex = 0xFF00D8F5,
        reactorRingHex = 0xFF78909C,
        material = ThemeMaterial.CARBON_FIBRE,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.PROCEDURAL_CARBON,
        cornerRadiusDp = 10f
    )

    val FROSTED_GLASS = UltronThemeSpec(
        id = "FROSTED_GLASS",
        name = "Frosted Glass",
        subtitle = "Layered translucent panes & soft specular highlights",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFFB8E2FF,
        secondaryHex = 0xFF7CB8E8,
        accentHex = 0xFFFFFFFF,
        backgroundHex = 0xFF0B131C,
        secondaryBgHex = 0xFF14202E,
        surfaceHex = 0xFF182636,
        surfaceElevatedHex = 0xFF223447,
        textPrimaryHex = 0xFFF7FBFF,
        textSecondaryHex = 0xFFC5D8E8,
        textMutedHex = 0xFF7C95AB,
        borderHex = 0x62E6F2FF,
        glowHex = 0xFFB8E2FF,
        reactorCoreHex = 0xFFE8F6FF,
        reactorRingHex = 0xFF68B5F0,
        material = ThemeMaterial.FROSTED_GLASS,
        animationStyle = ThemeAnimationStyle.HOLOGRAPHIC,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        surfaceOpacity = 0.72f,
        blurIntensity = 0.75f,
        cornerRadiusDp = 18f
    )

    val EXECUTIVE_DARK = UltronThemeSpec(
        id = "EXECUTIVE_DARK",
        name = "Executive Dark",
        subtitle = "Minimalist studio black & crisp architectural silver",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFFE6EDF5,
        secondaryHex = 0xFF6BA8C7,
        accentHex = 0xFFFFFFFF,
        backgroundHex = 0xFF080A0D,
        secondaryBgHex = 0xFF0E1217,
        surfaceHex = 0xFF13171D,
        surfaceElevatedHex = 0xFF1B2028,
        textPrimaryHex = 0xFFF5F8FB,
        textSecondaryHex = 0xFFB4BFCC,
        textMutedHex = 0xFF73808E,
        borderHex = 0x3DFFFFFF,
        glowHex = 0xFF9EB4C7,
        reactorCoreHex = 0xFFEAF2FA,
        reactorRingHex = 0xFF6BA8C7,
        material = ThemeMaterial.MATTE_BLACK,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        glowIntensity = 0.30f,
        particleDensity = 0.15f,
        cornerRadiusDp = 10f
    )

    val ARCTIC_WHITE = UltronThemeSpec(
        id = "ARCTIC_WHITE",
        name = "Arctic White",
        subtitle = "Clean studio white, cool silver & precision blue",
        category = ThemeCategory.PROFESSIONAL,
        isLightTheme = true,
        primaryHex = 0xFF0077B6,
        secondaryHex = 0xFF455A64,
        accentHex = 0xFF00A8E8,
        backgroundHex = 0xFFF0F4F8,
        secondaryBgHex = 0xFFE4EBF2,
        surfaceHex = 0xFFFFFFFF,
        surfaceElevatedHex = 0xFFF7FAFC,
        textPrimaryHex = 0xFF0F1A26,
        textSecondaryHex = 0xFF3E5266,
        textMutedHex = 0xFF6B7F94,
        borderHex = 0x450077B6,
        glowHex = 0xFF0096C7,
        reactorCoreHex = 0xFF0096C7,
        reactorRingHex = 0xFF023E8A,
        material = ThemeMaterial.CERAMIC_TECH,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PROCEDURAL_ARCTIC,
        wallpaperOverlayAlpha = 0.15f,
        surfaceOpacity = 0.96f,
        windowTransparency = 0.97f,
        taskbarOpacity = 0.96f,
        glowIntensity = 0.32f,
        particleDensity = 0.2f
    )

    // ---- C. ADVANCED ENERGY THEMES (5) ----

    val ELECTRIC_CYAN = UltronThemeSpec(
        id = "ELECTRIC_CYAN",
        name = "Electric Cyan",
        subtitle = "High-voltage cyan luminescence & dark alloy frames",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFF00E5FF,
        secondaryHex = 0xFF00B8D4,
        accentHex = 0xFFB8FFFF,
        backgroundHex = 0xFF02090D,
        secondaryBgHex = 0xFF06161F,
        surfaceHex = 0xFF091E2A,
        surfaceElevatedHex = 0xFF102C3D,
        textPrimaryHex = 0xFFF0FEFF,
        textSecondaryHex = 0xFFA2DCE6,
        textMutedHex = 0xFF5694A1,
        borderHex = 0x7A00E5FF,
        glowHex = 0xFF00E5FF,
        reactorCoreHex = 0xFF00E5FF,
        reactorRingHex = 0xFF84FFFF,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.PLASMA_FLOW,
        wallpaperPreset = WallpaperPreset.COCKPIT_HUD,
        glowIntensity = 1.0f,
        particleDensity = 0.9f
    )

    val PLASMA_BLUE = UltronThemeSpec(
        id = "PLASMA_BLUE",
        name = "Plasma Blue",
        subtitle = "Blue-white ionized plasma & dynamic arc rings",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFF3D9BFF,
        secondaryHex = 0xFF9ED4FF,
        accentHex = 0xFFEBF6FF,
        backgroundHex = 0xFF020712,
        secondaryBgHex = 0xFF08142E,
        surfaceHex = 0xFF0B1A38,
        surfaceElevatedHex = 0xFF132954,
        textPrimaryHex = 0xFFF2F8FF,
        textSecondaryHex = 0xFFADC9EA,
        textMutedHex = 0xFF6386B5,
        borderHex = 0x753D9BFF,
        glowHex = 0xFF3D9BFF,
        reactorCoreHex = 0xFFD9F0FF,
        reactorRingHex = 0xFF2979FF,
        material = ThemeMaterial.POLISHED_METAL,
        animationStyle = ThemeAnimationStyle.PLASMA_FLOW,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        glowIntensity = 1.0f
    )

    val CRIMSON_REACTOR = UltronThemeSpec(
        id = "CRIMSON_REACTOR",
        name = "Crimson Reactor",
        subtitle = "Dark titanium armor & controlled red core energy",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFFFF263D,
        secondaryHex = 0xFFFF6E40,
        accentHex = 0xFFFFB0B8,
        backgroundHex = 0xFF090305,
        secondaryBgHex = 0xFF17070A,
        surfaceHex = 0xFF1A090D,
        surfaceElevatedHex = 0xFF290E15,
        textPrimaryHex = 0xFFFFF4F5,
        textSecondaryHex = 0xFFE0B4B9,
        textMutedHex = 0xFFA16870,
        borderHex = 0x6EFF263D,
        glowHex = 0xFFFF263D,
        reactorCoreHex = 0xFFFF3D50,
        reactorRingHex = 0xFFFF9100,
        material = ThemeMaterial.DARK_GUNMETAL,
        animationStyle = ThemeAnimationStyle.CRIMSON_PULSE,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_METAL,
        glowIntensity = 0.88f
    )

    val EMERALD_QUANTUM = UltronThemeSpec(
        id = "EMERALD_QUANTUM",
        name = "Emerald Quantum",
        subtitle = "Deep black alloy & precision emerald harmonics",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFF00E6A8,
        secondaryHex = 0xFF00B8D4,
        accentHex = 0xFFB9FFE9,
        backgroundHex = 0xFF030A08,
        secondaryBgHex = 0xFF081A15,
        surfaceHex = 0xFF0B211B,
        surfaceElevatedHex = 0xFF12332A,
        textPrimaryHex = 0xFFF0FFF9,
        textSecondaryHex = 0xFFA8DBD0,
        textMutedHex = 0xFF5D968A,
        borderHex = 0x6A00E6A8,
        glowHex = 0xFF00E6A8,
        reactorCoreHex = 0xFF00E6A8,
        reactorRingHex = 0xFF00BFA5,
        material = ThemeMaterial.CARBON_FIBRE,
        animationStyle = ThemeAnimationStyle.QUANTUM_DRIFT,
        wallpaperPreset = WallpaperPreset.NEURAL_GRID,
        glowIntensity = 0.82f
    )

    val VIOLET_SINGULARITY = UltronThemeSpec(
        id = "VIOLET_SINGULARITY",
        name = "Violet Singularity",
        subtitle = "Ultraviolet quantum horizon & deep obsidian panes",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFFB388FF,
        secondaryHex = 0xFF651FFF,
        accentHex = 0xFFEA80FC,
        backgroundHex = 0xFF06030D,
        secondaryBgHex = 0xFF120824,
        surfaceHex = 0xFF160B2B,
        surfaceElevatedHex = 0xFF221240,
        textPrimaryHex = 0xFFF8F2FF,
        textSecondaryHex = 0xFFCBB6EB,
        textMutedHex = 0xFF836BA8,
        borderHex = 0x6AB388FF,
        glowHex = 0xFF9E66FF,
        reactorCoreHex = 0xFFE0B3FF,
        reactorRingHex = 0xFF651FFF,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.QUANTUM_DRIFT,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        glowIntensity = 0.90f
    )

    // ---- D. WINDOWS DESKTOP OS THEMES (4) ----

    val WINDOWS_11_DARK = UltronThemeSpec(
        id = "WINDOWS_11_DARK",
        name = "Windows 11 Mica Dark",
        subtitle = "Fluent Mica acrylic surfaces, rounded corners & cobalt bloom",
        category = ThemeCategory.WINDOWS,
        primaryHex = 0xFF60CDFF,
        secondaryHex = 0xFF0078D4,
        accentHex = 0xFF99EBFF,
        backgroundHex = 0xFF111827,
        secondaryBgHex = 0xFF182234,
        surfaceHex = 0xFF1F242D,
        surfaceElevatedHex = 0xFF2B313D,
        textPrimaryHex = 0xFFFFFFFF,
        textSecondaryHex = 0xFFD0D7DE,
        textMutedHex = 0xFF8B949E,
        borderHex = 0x4560CDFF,
        glowHex = 0xFF0078D4,
        reactorCoreHex = 0xFF60CDFF,
        reactorRingHex = 0xFF0078D4,
        material = ThemeMaterial.FROSTED_GLASS,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        cornerRadiusDp = 12f,
        borderThicknessDp = 1.0f,
        glowIntensity = 0.42f,
        windowTransparency = 0.94f,
        taskbarOpacity = 0.92f
    )

    val WINDOWS_11_LIGHT = UltronThemeSpec(
        id = "WINDOWS_11_LIGHT",
        name = "Windows 11 Fluent Light",
        subtitle = "Crisp Mica day glass, clean slate typography & Fluent blue",
        category = ThemeCategory.WINDOWS,
        isLightTheme = true,
        primaryHex = 0xFF0067C0,
        secondaryHex = 0xFF2B88D8,
        accentHex = 0xFF0099BC,
        backgroundHex = 0xFFF3F6FB,
        secondaryBgHex = 0xFFE6EDF7,
        surfaceHex = 0xFFFFFFFF,
        surfaceElevatedHex = 0xFFF7F9FC,
        textPrimaryHex = 0xFF1B1F23,
        textSecondaryHex = 0xFF424A53,
        textMutedHex = 0xFF6E7781,
        borderHex = 0x3D0067C0,
        glowHex = 0xFF0078D4,
        reactorCoreHex = 0xFF0067C0,
        reactorRingHex = 0xFF60CDFF,
        material = ThemeMaterial.FROSTED_GLASS,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PROCEDURAL_ARCTIC,
        wallpaperOverlayAlpha = 0.14f,
        cornerRadiusDp = 12f,
        surfaceOpacity = 0.96f,
        windowTransparency = 0.97f,
        taskbarOpacity = 0.94f,
        glowIntensity = 0.30f
    )

    val WINDOWS_10_FLUENT = UltronThemeSpec(
        id = "WINDOWS_10_FLUENT",
        name = "Windows 10 Acrylic Pro",
        subtitle = "Sharp architectural tiles, dark slate acrylic & precision blue",
        category = ThemeCategory.WINDOWS,
        primaryHex = 0xFF0078D7,
        secondaryHex = 0xFF00B7C3,
        accentHex = 0xFF4CC2FF,
        backgroundHex = 0xFF0C1118,
        secondaryBgHex = 0xFF141C27,
        surfaceHex = 0xFF191F28,
        surfaceElevatedHex = 0xFF242B36,
        textPrimaryHex = 0xFFF7F9FB,
        textSecondaryHex = 0xFFC5CDD6,
        textMutedHex = 0xFF7D8894,
        borderHex = 0x5A0078D7,
        glowHex = 0xFF0078D7,
        reactorCoreHex = 0xFF4CC2FF,
        reactorRingHex = 0xFF0078D7,
        material = ThemeMaterial.MATTE_BLACK,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_METAL,
        cornerRadiusDp = 6f,
        borderThicknessDp = 1.0f,
        glowIntensity = 0.38f
    )

    val WINDOWS_7_AERO = UltronThemeSpec(
        id = "WINDOWS_7_AERO",
        name = "Windows 7 Aero Glass",
        subtitle = "Translucent crystal glass borders, sky glow & metallic chrome",
        category = ThemeCategory.WINDOWS,
        primaryHex = 0xFF38BDF8,
        secondaryHex = 0xFF7DD3FC,
        accentHex = 0xFFE0F2FE,
        backgroundHex = 0xFF091B2C,
        secondaryBgHex = 0xFF10314D,
        surfaceHex = 0xFF132F4A,
        surfaceElevatedHex = 0xFF1B4166,
        textPrimaryHex = 0xFFF8FCFF,
        textSecondaryHex = 0xFFCCE6FA,
        textMutedHex = 0xFF83ABC7,
        borderHex = 0x8CE0F2FE,
        glowHex = 0xFF38BDF8,
        reactorCoreHex = 0xFFE0F2FE,
        reactorRingHex = 0xFF38BDF8,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.HOLOGRAPHIC,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        cornerRadiusDp = 14f,
        borderThicknessDp = 1.5f,
        surfaceOpacity = 0.78f,
        windowTransparency = 0.84f,
        taskbarOpacity = 0.82f,
        glowIntensity = 0.80f
    )

    // ---- E. FLAGSHIP 10 THEMES (Requested Core Collection) ----

    val ULTRON_OBSIDIAN = UltronThemeSpec(
        id = "ULTRON_OBSIDIAN",
        name = "ULTRON Obsidian",
        subtitle = "Near-black #05070A with sharp cyan #00E5FF accent",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF00E5FF,
        secondaryHex = 0xFF00A8CC,
        accentHex = 0xFF80F3FF,
        backgroundHex = 0xFF05070A,
        secondaryBgHex = 0xFF0A0F16,
        surfaceHex = 0xFF0E141D,
        surfaceElevatedHex = 0xFF151E2B,
        textPrimaryHex = 0xFFF4F8FC,
        textSecondaryHex = 0xFFB0C2D4,
        textMutedHex = 0xFF70859C,
        borderHex = 0x5500E5FF,
        glowHex = 0xFF00E5FF,
        reactorCoreHex = 0xFF00E5FF,
        reactorRingHex = 0xFF80F3FF,
        material = ThemeMaterial.BRUSHED_TITANIUM,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        cornerRadiusDp = 16f
    )

    val ARC_REACTOR = UltronThemeSpec(
        id = "ARC_REACTOR",
        name = "Arc Reactor",
        subtitle = "Deep blue-black with glowing cyan-white core",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFFA8F5FF,
        secondaryHex = 0xFF38BDF8,
        accentHex = 0xFFFFFFFF,
        backgroundHex = 0xFF030A18,
        secondaryBgHex = 0xFF07152D,
        surfaceHex = 0xFF0B1C38,
        surfaceElevatedHex = 0xFF12294E,
        textPrimaryHex = 0xFFF5FAFF,
        textSecondaryHex = 0xFFBCD4EE,
        textMutedHex = 0xFF7393B8,
        borderHex = 0x6AA8F5FF,
        glowHex = 0xFF7CEEFF,
        reactorCoreHex = 0xFFFFFFFF,
        reactorRingHex = 0xFF38BDF8,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.PLASMA_FLOW,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        cornerRadiusDp = 18f,
        glowIntensity = 1.0f
    )

    val CRIMSON_PROTOCOL = UltronThemeSpec(
        id = "CRIMSON_PROTOCOL",
        name = "Crimson Protocol",
        subtitle = "Obsidian black & tactical red #FF2D55",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFFFF2D55,
        secondaryHex = 0xFFFF6B81,
        accentHex = 0xFFFFB3C1,
        backgroundHex = 0xFF060406,
        secondaryBgHex = 0xFF13070C,
        surfaceHex = 0xFF17090F,
        surfaceElevatedHex = 0xFF240F17,
        textPrimaryHex = 0xFFFFF5F7,
        textSecondaryHex = 0xFFDEB4BE,
        textMutedHex = 0xFF9E6B77,
        borderHex = 0x66FF2D55,
        glowHex = 0xFFFF2D55,
        reactorCoreHex = 0xFFFF2D55,
        reactorRingHex = 0xFFFF6B81,
        material = ThemeMaterial.DARK_GUNMETAL,
        animationStyle = ThemeAnimationStyle.CRIMSON_PULSE,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_METAL,
        cornerRadiusDp = 14f
    )

    val QUANTUM_NEBULA = UltronThemeSpec(
        id = "QUANTUM_NEBULA",
        name = "Quantum Nebula",
        subtitle = "Purple-indigo gradient with vivid violet accent",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFFA855F7,
        secondaryHex = 0xFF6366F1,
        accentHex = 0xFFE9D5FF,
        backgroundHex = 0xFF0A0618,
        secondaryBgHex = 0xFF181038,
        surfaceHex = 0xFF1B1336,
        surfaceElevatedHex = 0xFF281D4D,
        textPrimaryHex = 0xFFF7F4FF,
        textSecondaryHex = 0xFFCBBCEB,
        textMutedHex = 0xFF8A76B5,
        borderHex = 0x64A855F7,
        glowHex = 0xFFA855F7,
        reactorCoreHex = 0xFFC084FC,
        reactorRingHex = 0xFF6366F1,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.QUANTUM_DRIFT,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        cornerRadiusDp = 18f
    )

    val EMERALD_HUD = UltronThemeSpec(
        id = "EMERALD_HUD",
        name = "Emerald HUD",
        subtitle = "Dark green-black with crisp mint accent",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFF2EF2A4,
        secondaryHex = 0xFF10B981,
        accentHex = 0xFFB2FCE0,
        backgroundHex = 0xFF040E0A,
        secondaryBgHex = 0xFF081C14,
        surfaceHex = 0xFF0B2219,
        surfaceElevatedHex = 0xFF133326,
        textPrimaryHex = 0xFFF0FFF8,
        textSecondaryHex = 0xFFAAD9C6,
        textMutedHex = 0xFF629983,
        borderHex = 0x5C2EF2A4,
        glowHex = 0xFF2EF2A4,
        reactorCoreHex = 0xFF2EF2A4,
        reactorRingHex = 0xFF10B981,
        material = ThemeMaterial.CARBON_FIBRE,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.NEURAL_GRID,
        cornerRadiusDp = 14f
    )

    val SOLAR_AMBER = UltronThemeSpec(
        id = "SOLAR_AMBER",
        name = "Solar Amber",
        subtitle = "Warm charcoal with glowing amber #FFB300",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFFFFB300,
        secondaryHex = 0xFFFF7A00,
        accentHex = 0xFFFFE08A,
        backgroundHex = 0xFF110E08,
        secondaryBgHex = 0xFF1B150B,
        surfaceHex = 0xFF1F190F,
        surfaceElevatedHex = 0xFF2E2516,
        textPrimaryHex = 0xFFFFFAF0,
        textSecondaryHex = 0xFFD9C7A3,
        textMutedHex = 0xFF998460,
        borderHex = 0x5EFFB300,
        glowHex = 0xFFFFB300,
        reactorCoreHex = 0xFFFFCA28,
        reactorRingHex = 0xFFFF7A00,
        material = ThemeMaterial.BRUSHED_TITANIUM,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.OBSIDIAN_METAL,
        cornerRadiusDp = 14f
    )

    val STEALTH_MONO = UltronThemeSpec(
        id = "STEALTH_MONO",
        name = "Stealth Mono",
        subtitle = "Pure black & crisp white — zero color distractions",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFFFFFFFF,
        secondaryHex = 0xFFB0B0B0,
        accentHex = 0xFFE5E5E5,
        backgroundHex = 0xFF000000,
        secondaryBgHex = 0xFF0A0A0A,
        surfaceHex = 0xFF111111,
        surfaceElevatedHex = 0xFF1C1C1C,
        textPrimaryHex = 0xFFFFFFFF,
        textSecondaryHex = 0xFFC4C4C4,
        textMutedHex = 0xFF808080,
        borderHex = 0x42FFFFFF,
        glowHex = 0xFFFFFFFF,
        reactorCoreHex = 0xFFFFFFFF,
        reactorRingHex = 0xFF8A8A8A,
        material = ThemeMaterial.MATTE_BLACK,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        cornerRadiusDp = 12f,
        glowIntensity = 0.2f,
        particleDensity = 0.0f
    )

    val NEON_GRID = UltronThemeSpec(
        id = "NEON_GRID",
        name = "Neon Grid",
        subtitle = "Cyberpunk pink/cyan horizon with grid backdrop",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFFFF2A85,
        secondaryHex = 0xFF00F0FF,
        accentHex = 0xFFFF9BD0,
        backgroundHex = 0xFF090414,
        secondaryBgHex = 0xFF160829,
        surfaceHex = 0xFF180A2E,
        surfaceElevatedHex = 0xFF251042,
        textPrimaryHex = 0xFFFFF5FC,
        textSecondaryHex = 0xFFD9B8E6,
        textMutedHex = 0xFF966DA8,
        borderHex = 0x70FF2A85,
        glowHex = 0xFF00F0FF,
        reactorCoreHex = 0xFF00F0FF,
        reactorRingHex = 0xFFFF2A85,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.PLASMA_FLOW,
        wallpaperPreset = WallpaperPreset.NEURAL_GRID,
        cornerRadiusDp = 10f,
        glowIntensity = 1.0f
    )

    val GLASS_FROST = UltronThemeSpec(
        id = "GLASS_FROST",
        name = "Glass Frost",
        subtitle = "Translucent frosted glassmorphism cards & soft blur",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFF8EE3FF,
        secondaryHex = 0xFFC4B5FD,
        accentHex = 0xFFFFFFFF,
        backgroundHex = 0xFF0C1622,
        secondaryBgHex = 0xFF162538,
        surfaceHex = 0xFF192B40,
        surfaceElevatedHex = 0xFF243B55,
        textPrimaryHex = 0xFFF7FBFF,
        textSecondaryHex = 0xFFC7DAEC,
        textMutedHex = 0xFF84A0BA,
        borderHex = 0x6EFFFFFF,
        glowHex = 0xFFB8ECFF,
        reactorCoreHex = 0xFFFFFFFF,
        reactorRingHex = 0xFF8EE3FF,
        material = ThemeMaterial.FROSTED_GLASS,
        animationStyle = ThemeAnimationStyle.HOLOGRAPHIC,
        wallpaperPreset = WallpaperPreset.QUANTUM_NEBULA,
        surfaceOpacity = 0.56f,
        windowTransparency = 0.72f,
        blurIntensity = 0.85f,
        cornerRadiusDp = 22f
    )

    val PAPER_LIGHT = UltronThemeSpec(
        id = "PAPER_LIGHT",
        name = "Paper Light",
        subtitle = "Clean crisp white daylight theme with high contrast",
        category = ThemeCategory.PROFESSIONAL,
        isLightTheme = true,
        primaryHex = 0xFF0066CC,
        secondaryHex = 0xFF0F766E,
        accentHex = 0xFF0091EA,
        backgroundHex = 0xFFF4F6F9,
        secondaryBgHex = 0xFFE9EEF5,
        surfaceHex = 0xFFFFFFFF,
        surfaceElevatedHex = 0xFFFFFFFF,
        textPrimaryHex = 0xFF111827,
        textSecondaryHex = 0xFF374151,
        textMutedHex = 0xFF6B7280,
        borderHex = 0x260F172A,
        glowHex = 0xFF0066CC,
        reactorCoreHex = 0xFF0066CC,
        reactorRingHex = 0xFF0F766E,
        material = ThemeMaterial.CERAMIC_TECH,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PROCEDURAL_ARCTIC,
        wallpaperOverlayAlpha = 0.12f,
        surfaceOpacity = 1.0f,
        windowTransparency = 0.98f,
        taskbarOpacity = 0.98f,
        cornerRadiusDp = 16f,
        glowIntensity = 0.15f,
        particleDensity = 0.0f
    )

    // ---- F. PROFESSIONAL FILM-ACCURATE PALETTES (4) ----

    val PRO_ARC_CYAN = UltronThemeSpec(
        id = "PRO_ARC_CYAN",
        name = "Arc Cyan",
        subtitle = "Primary dark glass #0B1220, accent #4F8CFF, core #EAFBFF",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFF4F8CFF,
        secondaryHex = 0xFF8FE9FF,
        accentHex = 0xFFEAFBFF,
        backgroundHex = 0xFF05080F,
        secondaryBgHex = 0xFF080D18,
        surfaceHex = 0xFF0B1220,
        surfaceElevatedHex = 0xFF101A2C,
        textPrimaryHex = 0xFFE8F1FF,
        textSecondaryHex = 0xB8E8F1FF,
        textMutedHex = 0x99E8F1FF,
        borderHex = 0x1AE8F1FF,
        glowHex = 0xFF8FE9FF,
        reactorCoreHex = 0xFFEAFBFF,
        reactorRingHex = 0xFF8FE9FF,
        material = ThemeMaterial.FROSTED_GLASS,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.92f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.55f,
        glowIntensity = 0.24f,
        particleDensity = 0.0f
    )

    val PRO_MIDNIGHT = UltronThemeSpec(
        id = "PRO_MIDNIGHT",
        name = "Midnight",
        subtitle = "Deep obsidian #07070C with restrained indigo #7C6BFF",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFF7C6BFF,
        secondaryHex = 0xFFB7AEFF,
        accentHex = 0xFFECEBFF,
        backgroundHex = 0xFF07070C,
        secondaryBgHex = 0xFF0C0C14,
        surfaceHex = 0xFF12121C,
        surfaceElevatedHex = 0xFF181826,
        textPrimaryHex = 0xFFECEBFF,
        textSecondaryHex = 0xB8ECEBFF,
        textMutedHex = 0x99ECEBFF,
        borderHex = 0x1AECEBFF,
        glowHex = 0xFFB7AEFF,
        reactorCoreHex = 0xFFECEBFF,
        reactorRingHex = 0xFFB7AEFF,
        material = ThemeMaterial.MATTE_BLACK,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.94f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.55f,
        glowIntensity = 0.22f,
        particleDensity = 0.0f
    )

    val PRO_AMBER_HUD = UltronThemeSpec(
        id = "PRO_AMBER_HUD",
        name = "Amber HUD",
        subtitle = "Warm cockpit #0A0805 with tactical amber #FFB020",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFFFFB020,
        secondaryHex = 0xFFFFD98A,
        accentHex = 0xFFFFF3DE,
        backgroundHex = 0xFF0A0805,
        secondaryBgHex = 0xFF120E09,
        surfaceHex = 0xFF1A140C,
        surfaceElevatedHex = 0xFF231B11,
        textPrimaryHex = 0xFFFFF3DE,
        textSecondaryHex = 0xB8FFF3DE,
        textMutedHex = 0x99FFF3DE,
        borderHex = 0x1AFFF3DE,
        glowHex = 0xFFFFD98A,
        reactorCoreHex = 0xFFFFF3DE,
        reactorRingHex = 0xFFFFD98A,
        material = ThemeMaterial.DARK_GUNMETAL,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.94f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.55f,
        glowIntensity = 0.22f,
        particleDensity = 0.0f
    )

    val PRO_GRAPHITE_LIGHT = UltronThemeSpec(
        id = "PRO_GRAPHITE_LIGHT",
        name = "Graphite",
        subtitle = "Crisp daylight #F4F6FA, white glass & precision #1E6BFF",
        category = ThemeCategory.PROFESSIONAL,
        isLightTheme = true,
        primaryHex = 0xFF1E6BFF,
        secondaryHex = 0xFF4F8CFF,
        accentHex = 0xFF0B1220,
        backgroundHex = 0xFFF4F6FA,
        secondaryBgHex = 0xFFEBEEF5,
        surfaceHex = 0xFFFFFFFF,
        surfaceElevatedHex = 0xFFFAFBFD,
        textPrimaryHex = 0xFF0B1220,
        textSecondaryHex = 0xB80B1220,
        textMutedHex = 0x990B1220,
        borderHex = 0x1A0B1220,
        glowHex = 0xFF1E6BFF,
        reactorCoreHex = 0xFF1E6BFF,
        reactorRingHex = 0xFF4F8CFF,
        material = ThemeMaterial.CERAMIC_TECH,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        wallpaperOverlayAlpha = 0.08f,
        surfaceOpacity = 1.0f,
        windowTransparency = 0.98f,
        taskbarOpacity = 0.98f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.35f,
        glowIntensity = 0.15f,
        particleDensity = 0.0f
    )

    // ---- FINAL 8 SIGNATURE PRESETS (Arc Reactor Cyan default; zero rainbow) ----

    val ARC_REACTOR_CYAN = UltronThemeSpec(
        id = "ARC_REACTOR_CYAN",
        name = "Arc Reactor Cyan",
        subtitle = "Default dark HUD, ice-cyan rings & electric blue accent",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFF4F8CFF,
        secondaryHex = 0xFF8FE9FF,
        accentHex = 0xFFEAFBFF,
        backgroundHex = 0xFF05080F,
        secondaryBgHex = 0xFF080E1A,
        surfaceHex = 0xFF0B1220,
        surfaceElevatedHex = 0xFF101A2C,
        textPrimaryHex = 0xFFE8F1FF,
        textSecondaryHex = 0xB8E8F1FF,
        textMutedHex = 0x99E8F1FF,
        borderHex = 0x1AE8F1FF,
        glowHex = 0xFF8FE9FF,
        reactorCoreHex = 0xFFEAFBFF,
        reactorRingHex = 0xFF4F8CFF,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.92f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.50f,
        glowIntensity = 0.24f,
        particleDensity = 0.0f
    )

    val CLASSIC_JARVIS_BLUE = UltronThemeSpec(
        id = "CLASSIC_JARVIS_BLUE",
        name = "Classic JARVIS Blue",
        subtitle = "Clean cobalt glass, warm-white telemetry & hairline rings",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF38BDF8,
        secondaryHex = 0xFF7DD3FC,
        accentHex = 0xFFF0F9FF,
        backgroundHex = 0xFF060B14,
        secondaryBgHex = 0xFF0A1322,
        surfaceHex = 0xFF0E1A2E,
        surfaceElevatedHex = 0xFF152540,
        textPrimaryHex = 0xFFECF4FF,
        textSecondaryHex = 0xB8ECF4FF,
        textMutedHex = 0x99ECF4FF,
        borderHex = 0x1A7DD3FC,
        glowHex = 0xFF38BDF8,
        reactorCoreHex = 0xFFF0F9FF,
        reactorRingHex = 0xFF38BDF8,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.92f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.45f,
        glowIntensity = 0.22f,
        particleDensity = 0.0f
    )

    val ULTRON_CRIMSON = UltronThemeSpec(
        id = "ULTRON_CRIMSON",
        name = "ULTRON Crimson",
        subtitle = "Brushed graphite, crimson core & electric blue edge",
        category = ThemeCategory.ENERGY,
        primaryHex = 0xFFFF4D5A,
        secondaryHex = 0xFF4F8CFF,
        accentHex = 0xFFC0CAD8,
        backgroundHex = 0xFF090A0E,
        secondaryBgHex = 0xFF101218,
        surfaceHex = 0xFF14171F,
        surfaceElevatedHex = 0xFF1C202B,
        textPrimaryHex = 0xFFECEFF4,
        textSecondaryHex = 0xB8ECEFF4,
        textMutedHex = 0x99ECEFF4,
        borderHex = 0x24FF4D5A,
        glowHex = 0xFFFF4D5A,
        reactorCoreHex = 0xFFFF5A5A,
        reactorRingHex = 0xFF4F8CFF,
        material = ThemeMaterial.DARK_GUNMETAL,
        animationStyle = ThemeAnimationStyle.CRIMSON_PULSE,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.94f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 14f,
        shadowIntensity = 0.60f,
        glowIntensity = 0.26f,
        particleDensity = 0.0f
    )

    val PLATINUM_SILVER = UltronThemeSpec(
        id = "PLATINUM_SILVER",
        name = "Platinum Silver",
        subtitle = "Machined titanium alloy with restrained ice highlights",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFFC8D4E3,
        secondaryHex = 0xFF8FA3BA,
        accentHex = 0xFFF2F6FA,
        backgroundHex = 0xFF0C0F14,
        secondaryBgHex = 0xFF12161D,
        surfaceHex = 0xFF161B24,
        surfaceElevatedHex = 0xFF1E2531,
        textPrimaryHex = 0xFFF0F4F8,
        textSecondaryHex = 0xB8F0F4F8,
        textMutedHex = 0x99F0F4F8,
        borderHex = 0x22C8D4E3,
        glowHex = 0xFFC8D4E3,
        reactorCoreHex = 0xFFF2F6FA,
        reactorRingHex = 0xFF8FA3BA,
        material = ThemeMaterial.BRUSHED_TITANIUM,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.94f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 14f,
        shadowIntensity = 0.50f,
        glowIntensity = 0.18f,
        particleDensity = 0.0f
    )

    val DARK_GRAPHITE = UltronThemeSpec(
        id = "DARK_GRAPHITE",
        name = "Dark Graphite",
        subtitle = "Matte carbon neutral with subtle steel-blue controls",
        category = ThemeCategory.PROFESSIONAL,
        primaryHex = 0xFF6B8BB8,
        secondaryHex = 0xFF94A3B8,
        accentHex = 0xFFE2E8F0,
        backgroundHex = 0xFF0B0C0F,
        secondaryBgHex = 0xFF111318,
        surfaceHex = 0xFF15181E,
        surfaceElevatedHex = 0xFF1D2129,
        textPrimaryHex = 0xFFE6EBF2,
        textSecondaryHex = 0xB8E6EBF2,
        textMutedHex = 0x99E6EBF2,
        borderHex = 0x1CE2E8F0,
        glowHex = 0xFF6B8BB8,
        reactorCoreHex = 0xFFE2E8F0,
        reactorRingHex = 0xFF6B8BB8,
        material = ThemeMaterial.CARBON_FIBRE,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.96f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 14f,
        shadowIntensity = 0.45f,
        glowIntensity = 0.16f,
        particleDensity = 0.0f
    )

    val QUANTUM_PURPLE = UltronThemeSpec(
        id = "QUANTUM_PURPLE",
        name = "Quantum Purple",
        subtitle = "Deep slate indigo with restrained violet telemetry",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF8B7CFF,
        secondaryHex = 0xFFB8AEFF,
        accentHex = 0xFFEFEDFF,
        backgroundHex = 0xFF080710,
        secondaryBgHex = 0xFF0E0C1A,
        surfaceHex = 0xFF131123,
        surfaceElevatedHex = 0xFF1B1830,
        textPrimaryHex = 0xFFEFEDFF,
        textSecondaryHex = 0xB8EFEDFF,
        textMutedHex = 0x99EFEDFF,
        borderHex = 0x208B7CFF,
        glowHex = 0xFFB8AEFF,
        reactorCoreHex = 0xFFEFEDFF,
        reactorRingHex = 0xFF8B7CFF,
        material = ThemeMaterial.HOLOGRAPHIC_GLASS,
        animationStyle = ThemeAnimationStyle.QUANTUM_DRIFT,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.93f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.50f,
        glowIntensity = 0.24f,
        particleDensity = 0.0f
    )

    val ICE_WHITE = UltronThemeSpec(
        id = "ICE_WHITE",
        name = "Ice White",
        subtitle = "High-contrast daylight glass with crisp slate & blue",
        category = ThemeCategory.PROFESSIONAL,
        isLightTheme = true,
        primaryHex = 0xFF1A64E8,
        secondaryHex = 0xFF3E7FF5,
        accentHex = 0xFF0D1729,
        backgroundHex = 0xFFF2F6FC,
        secondaryBgHex = 0xFFE6ECF5,
        surfaceHex = 0xFFFFFFFF,
        surfaceElevatedHex = 0xFFF8FAFE,
        textPrimaryHex = 0xFF0D1729,
        textSecondaryHex = 0xCC0D1729,
        textMutedHex = 0x990D1729,
        borderHex = 0x1F0D1729,
        glowHex = 0xFF1A64E8,
        reactorCoreHex = 0xFF1A64E8,
        reactorRingHex = 0xFF3E7FF5,
        material = ThemeMaterial.CERAMIC_TECH,
        animationStyle = ThemeAnimationStyle.EXECUTIVE_CALM,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        wallpaperOverlayAlpha = 0.06f,
        surfaceOpacity = 1.0f,
        windowTransparency = 0.98f,
        taskbarOpacity = 0.98f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.30f,
        glowIntensity = 0.15f,
        particleDensity = 0.0f
    )

    val DEEP_SPACE = UltronThemeSpec(
        id = "DEEP_SPACE",
        name = "Deep Space",
        subtitle = "True OLED void black with cool sapphire hairline HUD",
        category = ThemeCategory.FUTURISTIC,
        primaryHex = 0xFF5FA8FF,
        secondaryHex = 0xFF9ACBFF,
        accentHex = 0xFFEBF4FF,
        backgroundHex = 0xFF020408,
        secondaryBgHex = 0xFF050A12,
        surfaceHex = 0xFF08101C,
        surfaceElevatedHex = 0xFF0D1728,
        textPrimaryHex = 0xFFEBF4FF,
        textSecondaryHex = 0xB8EBF4FF,
        textMutedHex = 0x99EBF4FF,
        borderHex = 0x1C5FA8FF,
        glowHex = 0xFF5FA8FF,
        reactorCoreHex = 0xFFEBF4FF,
        reactorRingHex = 0xFF5FA8FF,
        material = ThemeMaterial.MATTE_BLACK,
        animationStyle = ThemeAnimationStyle.PRECISION,
        wallpaperPreset = WallpaperPreset.PURE_VOID,
        surfaceOpacity = 0.92f,
        borderThicknessDp = 1.0f,
        cornerRadiusDp = 16f,
        shadowIntensity = 0.55f,
        glowIntensity = 0.20f,
        particleDensity = 0.0f
    )

    /** The 8 requested cinematic presets (Arc Reactor Cyan default). */
    val FINAL_EIGHT: List<UltronThemeSpec> = listOf(
        ARC_REACTOR_CYAN,
        CLASSIC_JARVIS_BLUE,
        ULTRON_CRIMSON,
        PLATINUM_SILVER,
        DARK_GRAPHITE,
        QUANTUM_PURPLE,
        ICE_WHITE,
        DEEP_SPACE
    )

    /** The 4 film-accurate restrained palettes (retained for compatibility). */
    val PROFESSIONAL_FOUR: List<UltronThemeSpec> = listOf(
        PRO_ARC_CYAN,
        PRO_MIDNIGHT,
        PRO_AMBER_HUD,
        PRO_GRAPHITE_LIGHT
    )

    /** The 10 flagship themes requested for the Theme Studio showcase. */
    val FLAGSHIP_TEN: List<UltronThemeSpec> = listOf(
        ULTRON_OBSIDIAN,
        ARC_REACTOR,
        CRIMSON_PROTOCOL,
        QUANTUM_NEBULA,
        EMERALD_HUD,
        SOLAR_AMBER,
        STEALTH_MONO,
        NEON_GRID,
        GLASS_FROST,
        PAPER_LIGHT
    )

    val ALL_BUILT_IN: List<UltronThemeSpec> = FINAL_EIGHT + PROFESSIONAL_FOUR + FLAGSHIP_TEN + listOf(
        // Futuristic (8)
        ULTRON_SIGNATURE,
        IRON_TECH,
        STARK_INSPIRED,
        QUANTUM_CORE,
        CYBERNETIC,
        HOLOGRAPHIC_OS,
        DARK_MATTER,
        PLASMA_ENERGY,
        // Professional (7)
        OBSIDIAN_BLACK,
        TITANIUM_SILVER,
        MIDNIGHT_BLUE,
        CARBON_FIBRE,
        FROSTED_GLASS,
        EXECUTIVE_DARK,
        ARCTIC_WHITE,
        // Energy (5)
        ELECTRIC_CYAN,
        PLASMA_BLUE,
        CRIMSON_REACTOR,
        EMERALD_QUANTUM,
        VIOLET_SINGULARITY,
        // Windows OS (4)
        WINDOWS_11_DARK,
        WINDOWS_11_LIGHT,
        WINDOWS_10_FLUENT,
        WINDOWS_7_AERO
    )

    /** Backward-compatible lookup mapping legacy hudTheme strings onto full UltronThemeSpecs. */
    fun resolveById(rawId: String, customThemes: List<UltronThemeSpec> = emptyList()): UltronThemeSpec {
        val key = rawId.trim().uppercase()
        customThemes.firstOrNull { it.id.equals(rawId, ignoreCase = true) }?.let { return it }
        ALL_BUILT_IN.firstOrNull { it.id == key }?.let { return it }
        return when (key) {
            "ARC_CYAN", "PRO_CYAN" -> PRO_ARC_CYAN
            "MIDNIGHT" -> PRO_MIDNIGHT
            "AMBER_HUD" -> PRO_AMBER_HUD
            "GRAPHITE", "GRAPHITE_LIGHT" -> PRO_GRAPHITE_LIGHT
            "CYAN" -> ULTRON_OBSIDIAN
            "CRIMSON" -> CRIMSON_PROTOCOL
            "EMERALD" -> EMERALD_HUD
            "AMBER", "IRON_GOLD" -> SOLAR_AMBER
            "JARVIS_BLUE" -> CLASSIC_JARVIS_BLUE
            "CYBERPUNK" -> NEON_GRID
            "TITANIUM" -> STEALTH_MONO
            "HOLO_SILVER" -> GLASS_FROST
            "MINIMAL_HUD" -> PAPER_LIGHT
            else -> ARC_REACTOR_CYAN
        }
    }
}
