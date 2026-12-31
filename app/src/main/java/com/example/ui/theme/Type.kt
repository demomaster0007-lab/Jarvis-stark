package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val RajdhaniFontFamily = FontFamily(
    Font(R.font.rajdhani, FontWeight.Normal),
    Font(R.font.rajdhani, FontWeight.Medium),
    Font(R.font.rajdhani, FontWeight.SemiBold),
    Font(R.font.rajdhani, FontWeight.Bold)
)

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

enum class DesktopFontPreset(val id: String, val label: String) {
    ULTRON_SCIFI("ULTRON_SCIFI", "ULTRON Sci-Fi"),
    FLUENT_INTER("FLUENT_INTER", "Windows Fluent Sans"),
    GEOMETRIC_JAKARTA("GEOMETRIC_JAKARTA", "Modern Geometric"),
    MONO_DEV("MONO_DEV", "Terminal Mono");

    companion object {
        fun fromId(raw: String): DesktopFontPreset =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: ULTRON_SCIFI
    }
}

val JarvisTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = 3.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = 2.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = 1.6.sp
    ),
    titleLarge = TextStyle(
        fontFamily = RajdhaniFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = 1.2.sp
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.15.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.8.sp
    )
)

fun typographyForPreset(preset: DesktopFontPreset): Typography {
    return when (preset) {
        DesktopFontPreset.ULTRON_SCIFI -> JarvisTypography
        DesktopFontPreset.FLUENT_INTER -> JarvisTypography.copy(
            displayLarge = JarvisTypography.displayLarge.copy(fontFamily = InterFontFamily, letterSpacing = 0.sp),
            headlineLarge = JarvisTypography.headlineLarge.copy(fontFamily = InterFontFamily, letterSpacing = 0.sp),
            headlineMedium = JarvisTypography.headlineMedium.copy(fontFamily = InterFontFamily, letterSpacing = 0.sp),
            titleLarge = JarvisTypography.titleLarge.copy(fontFamily = InterFontFamily, letterSpacing = 0.sp),
            titleMedium = JarvisTypography.titleMedium.copy(fontFamily = InterFontFamily),
            bodyLarge = JarvisTypography.bodyLarge.copy(fontFamily = InterFontFamily),
            bodyMedium = JarvisTypography.bodyMedium.copy(fontFamily = InterFontFamily),
            labelLarge = JarvisTypography.labelLarge.copy(fontFamily = InterFontFamily, letterSpacing = 0.3.sp),
            labelMedium = JarvisTypography.labelMedium.copy(fontFamily = InterFontFamily, letterSpacing = 0.2.sp),
            labelSmall = JarvisTypography.labelSmall.copy(fontFamily = InterFontFamily, letterSpacing = 0.2.sp)
        )
        DesktopFontPreset.GEOMETRIC_JAKARTA -> JarvisTypography.copy(
            displayLarge = JarvisTypography.displayLarge.copy(fontFamily = PlusJakartaFontFamily, letterSpacing = 0.4.sp),
            headlineLarge = JarvisTypography.headlineLarge.copy(fontFamily = PlusJakartaFontFamily, letterSpacing = 0.2.sp),
            headlineMedium = JarvisTypography.headlineMedium.copy(fontFamily = PlusJakartaFontFamily, letterSpacing = 0.2.sp),
            titleLarge = JarvisTypography.titleLarge.copy(fontFamily = PlusJakartaFontFamily, letterSpacing = 0.2.sp),
            titleMedium = JarvisTypography.titleMedium.copy(fontFamily = PlusJakartaFontFamily),
            bodyLarge = JarvisTypography.bodyLarge.copy(fontFamily = PlusJakartaFontFamily),
            bodyMedium = JarvisTypography.bodyMedium.copy(fontFamily = PlusJakartaFontFamily),
            labelLarge = JarvisTypography.labelLarge.copy(fontFamily = PlusJakartaFontFamily, letterSpacing = 0.4.sp),
            labelMedium = JarvisTypography.labelMedium.copy(fontFamily = PlusJakartaFontFamily, letterSpacing = 0.3.sp),
            labelSmall = JarvisTypography.labelSmall.copy(fontFamily = PlusJakartaFontFamily, letterSpacing = 0.3.sp)
        )
        DesktopFontPreset.MONO_DEV -> JarvisTypography.copy(
            displayLarge = JarvisTypography.displayLarge.copy(fontFamily = JetBrainsMonoFontFamily, letterSpacing = 0.5.sp),
            headlineLarge = JarvisTypography.headlineLarge.copy(fontFamily = JetBrainsMonoFontFamily, letterSpacing = 0.5.sp),
            headlineMedium = JarvisTypography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily, letterSpacing = 0.5.sp),
            titleLarge = JarvisTypography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily, letterSpacing = 0.4.sp),
            titleMedium = JarvisTypography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            bodyLarge = JarvisTypography.bodyLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            bodyMedium = JarvisTypography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily)
        )
    }
}

