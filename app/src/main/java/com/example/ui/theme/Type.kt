package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Single cohesive font family with 3 weights max (Normal, Medium, SemiBold)
val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold)
)

// Backwards-compatible aliases pointing to clean Inter family for restrained single-family UI
val RajdhaniFontFamily = InterFontFamily
val SpaceGroteskFontFamily = InterFontFamily
val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold)
)
val PlusJakartaFontFamily = InterFontFamily

enum class DesktopFontPreset(val id: String, val label: String) {
    ULTRON_SCIFI("ULTRON_SCIFI", "Precision Sans"),
    FLUENT_INTER("FLUENT_INTER", "Inter Clean"),
    GEOMETRIC_JAKARTA("GEOMETRIC_JAKARTA", "Architectural"),
    MONO_DEV("MONO_DEV", "Terminal Mono");

    companion object {
        fun fromId(raw: String): DesktopFontPreset =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: FLUENT_INTER
    }
}

val JarvisTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.2).sp
    ),
    displayMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.1).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.5.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp
    )
)

fun typographyForPreset(preset: DesktopFontPreset): Typography {
    return when (preset) {
        DesktopFontPreset.MONO_DEV -> JarvisTypography.copy(
            displayLarge = JarvisTypography.displayLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            headlineLarge = JarvisTypography.headlineLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            headlineMedium = JarvisTypography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            titleLarge = JarvisTypography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            titleMedium = JarvisTypography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            bodyLarge = JarvisTypography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            bodyMedium = JarvisTypography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily)
        )
        else -> JarvisTypography
    }
}
