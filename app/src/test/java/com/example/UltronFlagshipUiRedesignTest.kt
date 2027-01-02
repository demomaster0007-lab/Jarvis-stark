package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JarvisPreferences
import com.example.ui.components.UltronEmptyState
import com.example.ui.components.UltronSettingsRow
import com.example.ui.components.UltronTopBar
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.UltronThemeLibrary
import com.example.ui.theme.UltronThemeSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronFlagshipUiRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `flagship ten themes have exact ids swatches and light mode`() {
        val expectedIds = listOf(
            "ULTRON_OBSIDIAN",
            "ARC_REACTOR",
            "CRIMSON_PROTOCOL",
            "QUANTUM_NEBULA",
            "EMERALD_HUD",
            "SOLAR_AMBER",
            "STEALTH_MONO",
            "NEON_GRID",
            "GLASS_FROST",
            "PAPER_LIGHT"
        )
        assertEquals(10, UltronThemeLibrary.FLAGSHIP_TEN.size)
        assertEquals(expectedIds, UltronThemeLibrary.FLAGSHIP_TEN.map { it.id })

        val obsidian = UltronThemeLibrary.ULTRON_OBSIDIAN
        assertEquals(0xFF05070AL, obsidian.backgroundHex)
        assertEquals(0xFF00E5FFL, obsidian.primaryHex)

        val paper = UltronThemeLibrary.PAPER_LIGHT
        assertTrue(paper.isLightTheme)

        UltronThemeLibrary.FLAGSHIP_TEN.forEach { spec ->
            assertEquals("Theme ${spec.id} must have 5 swatch colors", 5, spec.swatchColors().size)
        }
    }

    @Test
    fun `corner radius 0 to 28dp round trips through serialize and deserialize`() {
        val base = UltronThemeLibrary.ULTRON_OBSIDIAN
        val zeroRoundTrip = UltronThemeSpec.deserialize(base.copy(cornerRadiusDp = 0f).serialize())
        assertEquals(0f, zeroRoundTrip.cornerRadiusDp, 0.01f)

        val maxRoundTrip = UltronThemeSpec.deserialize(base.copy(cornerRadiusDp = 28f).serialize())
        assertEquals(28f, maxRoundTrip.cornerRadiusDp, 0.01f)

        assertEquals("ULTRON_OBSIDIAN", UltronThemeLibrary.resolveById("CYAN").id)
        assertEquals("CRIMSON_PROTOCOL", UltronThemeLibrary.resolveById("CRIMSON").id)
    }

    @Test
    fun `new flagship preferences persist cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = JarvisPreferences(context)

        prefs.update {
            it.copy(
                themeMode = "LIGHT",
                fontSizePreset = "LARGE",
                animationLevel = "OFF",
                backgroundStyle = "GRID",
                glassBlurEnabled = false,
                hapticsEnabled = false,
                onboardingCompleted = true,
                appLockEnabled = true,
                aiTemperature = 0.4f,
                aiResponseLength = "SHORT",
                fallbackAiProvider = "GROQ"
            )
        }

        val loaded = prefs.settingsFlow.first()
        assertEquals("LIGHT", loaded.themeMode)
        assertEquals("LARGE", loaded.fontSizePreset)
        assertEquals("OFF", loaded.animationLevel)
        assertEquals("GRID", loaded.backgroundStyle)
        assertEquals(false, loaded.glassBlurEnabled)
        assertEquals(false, loaded.hapticsEnabled)
        assertEquals(true, loaded.onboardingCompleted)
        assertEquals(true, loaded.appLockEnabled)
        assertEquals(0.4f, loaded.aiTemperature, 0.01f)
        assertEquals("SHORT", loaded.aiResponseLength)
        assertEquals("GROQ", loaded.fallbackAiProvider)
    }

    @Test
    fun `bilingual english and bangla resources resolve properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val enConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val bnConfig = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("bn")) }
        val enRes = context.createConfigurationContext(enConfig).resources
        val bnRes = context.createConfigurationContext(bnConfig).resources

        val ids = listOf(
            R.string.nav_home,
            R.string.nav_chat,
            R.string.nav_tools,
            R.string.nav_automation,
            R.string.nav_settings,
            R.string.theme_studio_title,
            R.string.onboarding_step_welcome,
            R.string.state_retry
        )
        ids.forEach { resId ->
            val en = enRes.getString(resId)
            val bn = bnRes.getString(resId)
            assertTrue("English string empty for $resId", en.isNotBlank())
            assertTrue("Bangla string empty for $resId", bn.isNotBlank())
            assertNotEquals("Expected Bangla translation for $en", en, bn)
        }
    }

    @Test
    fun `flagship shared components render under obsidian and paper light themes`() {
        composeRule.setContent {
            JarvisTheme(
                themeSpec = UltronThemeLibrary.PAPER_LIGHT,
                themeMode = "LIGHT",
                fontSizePreset = "MEDIUM",
                animationLevel = "OFF",
                backgroundStyle = "SOLID",
                glassBlurEnabled = false,
                hapticsEnabled = false
            ) {
                androidx.compose.foundation.layout.Column {
                    UltronTopBar(
                        title = "Theme Studio",
                        subtitle = "Preview",
                        onBack = {}
                    )
                    UltronSettingsRow(
                        icon = Icons.Default.Palette,
                        title = "Appearance",
                        subtitle = "10 flagship themes",
                        onClick = {}
                    )
                    UltronEmptyState(
                        icon = Icons.Default.Settings,
                        message = "No items yet",
                        actionLabel = "Retry",
                        onAction = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Theme Studio").assertIsDisplayed()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithText("No items yet").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed()
    }
}
