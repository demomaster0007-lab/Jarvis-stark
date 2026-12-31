package com.example

import android.content.ClipboardManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JarvisDatabase
import com.example.data.local.NotificationLogEntity
import com.example.engine.FileManagerEngine
import com.example.engine.MissionPhase
import com.example.engine.RiskLevel
import com.example.engine.UltronAutonomousMissionEngine
import com.example.engine.UltronRiskEvaluator
import com.example.engine.UltronScreenIntelligence
import com.example.service.ScreenSnapshot
import com.example.service.ScreenUiElement
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronAutonomousMissionTest {

    private lateinit var context: Context
    private lateinit var db: JarvisDatabase
    private lateinit var tempVault: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempVault = File(context.cacheDir, "test_ultron_vault_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        db.close()
        tempVault.deleteRecursively()
    }

    @Test
    fun `emergency stop recognizes English Banglish Hindi and Bengali stop phrases`() {
        assertTrue(UltronAutonomousMissionEngine.isEmergencyStopCommand("ULTRON STOP"))
        assertTrue(UltronAutonomousMissionEngine.isEmergencyStopCommand("ultron stop!"))
        assertTrue(UltronAutonomousMissionEngine.isEmergencyStopCommand("emergency stop"))
        assertTrue(UltronAutonomousMissionEngine.isEmergencyStopCommand("stop everything"))
        assertTrue(UltronAutonomousMissionEngine.isEmergencyStopCommand("thamo ultron"))
        assertTrue(UltronAutonomousMissionEngine.isEmergencyStopCommand("ultron ruko"))
        assertFalse(UltronAutonomousMissionEngine.isEmergencyStopCommand("please open youtube"))
    }

    @Test
    fun `screen intelligence blocks financial screens and detects safe popup dismiss labels`() {
        val paymentSnap = ScreenSnapshot(
            activePackage = "com.google.android.apps.nbu.paisa.user",
            windowTitle = "Pay ₹500",
            visibleTextSummary = "Enter UPI PIN | Confirm payment | Cancel",
            elements = listOf(
                ScreenUiElement("Enter UPI PIN", "EditText", clickable = true, editable = true),
                ScreenUiElement("Confirm payment", "Button", clickable = true, editable = false)
            )
        )
        val finReport = UltronScreenIntelligence.analyze(paymentSnap)
        assertTrue(finReport.isSensitiveFinancialScreen)
        assertNotNull(finReport.sensitiveReason)

        val popupSnap = ScreenSnapshot(
            activePackage = "com.instagram.android",
            windowTitle = "Turn on notifications",
            visibleTextSummary = "Turn on notifications | Allow | Not now",
            elements = listOf(
                ScreenUiElement("Allow", "Button", clickable = true, editable = false),
                ScreenUiElement("Not now", "Button", clickable = true, editable = false)
            )
        )
        val popReport = UltronScreenIntelligence.analyze(popupSnap)
        assertFalse(popReport.isSensitiveFinancialScreen)
        assertTrue(popReport.hasPopupDialog)
        assertEquals("Not now", popReport.safeDismissCandidate)
        assertTrue(popReport.interactiveMap.contains("[0] Button \"Allow\""))
    }

    @Test
    fun `screen decision parser handles structured model output cleanly`() {
        val parsed = UltronScreenIntelligence.parseDecision(
            """
            ACTION: CLICK_TEXT
            TARGET: "Like"
            REASON: Like the latest visible post.
            """.trimIndent()
        )
        assertEquals("CLICK_TEXT", parsed.action)
        assertEquals("Like", parsed.target)
        assertTrue(parsed.reason.contains("latest"))
    }

    @Test
    fun `risk evaluator requires confirmation for UPI payments and private sends`() {
        val payRisk = UltronRiskEvaluator.evaluate("pay 500 via upi right now")
        assertEquals(RiskLevel.HIGH, payRisk.level)
        assertTrue(payRisk.requiresConfirmation)

        val waRisk = UltronRiskEvaluator.evaluate("send whatsapp to Rahul")
        assertEquals(RiskLevel.HIGH, waRisk.level)
        assertTrue(waRisk.requiresConfirmation)
    }

    @Test
    fun `organize downloads sorts real files into category folders without deleting any`() = runTest {
        File(tempVault, "report.pdf").writeText("pdf-data")
        File(tempVault, "photo.jpg").writeText("img-data")
        File(tempVault, "clip.mp4").writeText("vid-data")
        File(tempVault, "song.mp3").writeText("aud-data")
        File(tempVault, "bundle.zip").writeText("zip-data")

        val res = UltronAutonomousMissionEngine.executeOrganizeDownloads(
            vaultDir = tempVault,
            safRootLinked = false,
            taskLogDao = db.taskLogDao()
        )
        assertEquals(5, res.movedCount)
        assertEquals(0, res.skippedCount)
        assertTrue(File(tempVault, "Documents/report.pdf").exists())
        assertTrue(File(tempVault, "Images/photo.jpg").exists())
        assertTrue(File(tempVault, "Videos/clip.mp4").exists())
        assertTrue(File(tempVault, "Audio/song.mp3").exists())
        assertTrue(File(tempVault, "Archives/bundle.zip").exists())
    }

    @Test
    fun `spam audit separates phishing and promo alerts from protected OTP notifications`() = runTest {
        val dao = db.notificationLogDao()
        dao.insert(NotificationLogEntity(appLabel = "Bank", packageName = "com.bank", sender = "OTP Alert", message = "Your OTP is 482910", isSensitiveOtp = true, category = "OTP_FINANCE"))
        dao.insert(NotificationLogEntity(appLabel = "Shop", packageName = "com.shop", sender = "Mega Sale 70% off", message = "Exclusive discount offer & cashback promo!", category = "PROMO_SPAM"))
        dao.insert(NotificationLogEntity(appLabel = "Alert", packageName = "com.unknown", sender = "KYC Suspended", message = "Urgent! Update KYC immediately at https://bit.ly/fake123 to avoid blocked account", category = "GENERAL"))

        val audit = UltronAutonomousMissionEngine.executeSpamAudit(dao)
        assertEquals(3, audit.totalScanned)
        assertTrue("Expected promo item in spam list", audit.spamItems.any { it.sender.contains("Mega Sale") })
        assertTrue("Expected OTP protected in important list", audit.importantItems.any { it.sender.contains("OTP") })
        assertTrue("Expected phishing link flagged high-risk", audit.highRiskItems.isNotEmpty())
    }

    @Test
    fun `prepare video upload locates video copies caption to clipboard and pauses before publishing`() = runTest {
        val engine = FileManagerEngine(context)
        val vid = File(engine.vaultDir, "demo_reel.mp4").apply { writeBytes(ByteArray(2048)) }
        try {
            var lastPhase: MissionPhase? = null
            val res = UltronAutonomousMissionEngine.executePrepareVideoUpload(
                context = context,
                fileManager = engine,
                safGrantedTreeUris = emptyList(),
                targetAppName = "Instagram",
                videoQuery = "demo_reel",
                generateCaptionAndTags = { _, _, _ ->
                    Triple("Demo Launch", "Built with ULTRON autonomous core.", "#ultron #ai #android")
                },
                onMissionUpdate = { lastPhase = it.phase }
            )
            assertTrue(res.success)
            assertTrue(res.clipboardCopied)
            assertEquals(MissionPhase.NEEDS_APPROVAL, lastPhase)
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
            assertTrue(clipText.contains("Demo Launch"))
            assertTrue(clipText.contains("#ultron"))
        } finally {
            vid.delete()
        }
    }
}
