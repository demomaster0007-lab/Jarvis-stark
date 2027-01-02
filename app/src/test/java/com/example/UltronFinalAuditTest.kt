package com.example

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConversationEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.engine.DiagnosticsEngine
import com.example.engine.JarvisAiEngine
import com.example.engine.UltronPhoneControlEngine
import com.example.ui.screens.CommandDeckScreen
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.UltronThemeLibrary
import com.example.ui.theme.UltronThemeSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronFinalAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun contrastRatio(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return max(la, lb) / min(la, lb)
    }

    @Test
    fun `all 10 flagship themes maintain at least 4_5 to 1 text contrast ratio`() {
        assertEquals(10, UltronThemeLibrary.FLAGSHIP_TEN.size)
        UltronThemeLibrary.FLAGSHIP_TEN.forEach { spec ->
            val fgOnBg = UltronThemeSpec.ensureReadableOn(spec.textPrimaryColor, spec.backgroundColor)
            val fgOnSurface = UltronThemeSpec.ensureReadableOn(spec.textPrimaryColor, spec.surfaceColor)
            val bgRatio = contrastRatio(fgOnBg, spec.backgroundColor)
            val surfaceRatio = contrastRatio(fgOnSurface, spec.surfaceColor)
            assertTrue("Theme ${spec.id} bg contrast too low: $bgRatio", bgRatio >= 4.5f)
            assertTrue("Theme ${spec.id} surface contrast too low: $surfaceRatio", surfaceRatio >= 4.5f)
        }
    }

    @Test
    fun `command deck renders cleanly at 360dp width under paper light theme`() {
        composeRule.setContent {
            JarvisTheme(
                themeSpec = UltronThemeLibrary.PAPER_LIGHT,
                themeMode = "LIGHT",
                animationLevel = "OFF",
                backgroundStyle = "SOLID",
                glassBlurEnabled = false
            ) {
                Box(modifier = Modifier.width(360.dp)) {
                    CommandDeckScreen(onNavigate = {})
                }
            }
        }
        composeRule.onNodeWithText("COMMAND DECK").assertIsDisplayed()
        composeRule.onNodeWithText("AI Music Studio").assertIsDisplayed()
    }

    @Test
    fun `action tags parse cleanly and are stripped from visible reply`() {
        val samples = listOf(
            "Opening [[ACTION:OPEN_APP|youtube]]",
            "Searching [[ACTION:WEB_SEARCH|weather dhaka]]",
            "Saved [[ACTION:MEMORY|favorite_color::cyan]]",
            "Set [[ACTION:REMINDER|Drink water::15]]",
            "Draft [[ACTION:GMAIL_SEND|a@b.com::Hi::Hello]]",
            "Math [[ACTION:CALC_RUN|10, 20, 30]]",
            "Doc [[ACTION:DOC_SUMMARY|report.pdf]]",
            "Exp [[ACTION:EXPENSE_ADD|250::Food::Lunch]]",
            "Rep [[ACTION:EXPENSE_REPORT|2027-01]]",
            "Deep [[ACTION:DEEP_RESEARCH|AI Safety]]",
            "Rec [[ACTION:RECURRING_REMINDER|Exercise::07:00::DAILY]]",
            "List [[ACTION:REMINDER_LIST|NOW]]",
            "Cancel [[ACTION:REMINDER_CANCEL|Exercise]]",
            "Auto [[ACTION:AUTO_REPLY|ON::Busy]]",
            "Pdf [[ACTION:DOC_EXPORT|Notes]]",
            "Journal [[ACTION:JOURNAL|Great day]]",
            "Track [[ACTION:TRACK_TOPIC|ISRO]]",
            "Fact [[ACTION:FACT_CHECK|Water boils at 100C]]",
            "Trans [[ACTION:LIVE_TRANSLATE|BN::EN]]"
        )
        samples.forEach { line ->
            val actions = JarvisAiEngine.extractActions(line)
            assertEquals("Expected 1 action for: $line", 1, actions.size)
            val stripped = JarvisAiEngine.stripActionTags(line)
            assertFalse("Raw tag leaked in stripped reply: $stripped", stripped.contains("[[ACTION:"))
        }
    }

    @Test
    fun `rule zero failure formatter never claims fake success`() {
        val formatted = UltronPhoneControlEngine.formatFailure("permission missing")
        assertTrue(formatted.startsWith("fail:"))
        assertFalse(formatted.lowercase().contains("success"))
        assertFalse(formatted.lowercase().contains("kore diyechi"))
    }

    @Test
    fun `friendly bangla error formatter covers network quota auth file and permission`() {
        val cases = listOf(
            "Unable to resolve host" to "ইন্টারনেট",
            "HTTP 429 quota exceeded" to "কোটা",
            "401 Invalid API key" to "API কী",
            "FileNotFoundException: ENOENT" to "ফাইল",
            "SecurityException: permission denied" to "পারমিশন"
        )
        cases.forEach { (input, expectedKeyword) ->
            val msg = DiagnosticsEngine.formatFriendlyBanglaError(input)
            assertTrue("Expected '$expectedKeyword' in Bangla message for '$input', got: $msg", msg.contains(expectedKeyword))
        }
    }

    @Test
    fun `chat history and memories persist across database reopen`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("ultron_audit_persist_test.db")
        if (dbFile.exists()) dbFile.delete()

        val db1 = Room.databaseBuilder(context, JarvisDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val convId = db1.conversationDao().insert(ConversationEntity(title = "Audit Session"))
        db1.messageDao().insert(MessageEntity(conversationId = convId, role = "user", content = "Hello Ultron"))
        db1.memoryDao().insert(MemoryEntity(category = "USER_PROFILE", keyLabel = "name", value = "Boss"))
        db1.close()

        val db2 = Room.databaseBuilder(context, JarvisDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val loadedMsgs = db2.messageDao().observeForConversation(convId).first()
        val loadedMems = db2.memoryDao().observeAll().first()
        db2.close()
        dbFile.delete()

        assertEquals(1, loadedMsgs.size)
        assertEquals("Hello Ultron", loadedMsgs.first().content)
        assertEquals(1, loadedMems.size)
        assertEquals("Boss", loadedMems.first().value)
    }

    @Test
    fun `manifest declares all required runtime and special permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val declared = pkgInfo.requestedPermissions?.toSet().orEmpty()
        val expected = listOf(
            android.Manifest.permission.INTERNET,
            android.Manifest.permission.RECORD_AUDIO,
            android.Manifest.permission.CAMERA,
            android.Manifest.permission.POST_NOTIFICATIONS,
            android.Manifest.permission.CALL_PHONE,
            android.Manifest.permission.READ_CONTACTS,
            android.Manifest.permission.SEND_SMS,
            android.Manifest.permission.WRITE_SETTINGS,
            android.Manifest.permission.SYSTEM_ALERT_WINDOW
        )
        expected.forEach { perm ->
            assertTrue("Missing manifest permission: $perm", perm in declared)
        }
    }
}
