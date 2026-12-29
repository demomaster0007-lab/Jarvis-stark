package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JarvisDatabase
import com.example.data.local.MessageEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NotificationLogEntity
import com.example.data.local.TaskLogEntity
import com.example.engine.AutomationConditionEvaluator
import com.example.engine.BackupManager
import com.example.engine.DeveloperWorkspaceEngine
import com.example.engine.JarvisTools
import com.example.engine.LiveWebIntelligence
import com.example.engine.MediaCatalogEngine
import com.example.engine.ResultSortMode
import com.example.engine.SearchIntentType
import com.example.engine.SyntaxTokenKind
import com.example.engine.UltronQrEncoder
import com.example.engine.UniversalSearchEngine
import com.example.engine.VideoMediaTools
import com.example.engine.WavAudioTrimmer
import kotlinx.coroutines.test.runTest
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
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronExpansionPackTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `encrypted backup AES-256-GCM roundtrip works and rejects wrong passphrase`() {
        val sampleJson = """{"schemaVersion":4,"memories":[{"keyLabel":"Owner","value":"Tony"}]}"""
        val encrypted = BackupManager.encryptBackupJson(sampleJson, "UltronStrongPass#99")
        assertTrue(BackupManager.isEncryptedBackup(encrypted))
        assertFalse(encrypted.contains("Tony"))

        val decrypted = BackupManager.decryptBackupJson(encrypted, "UltronStrongPass#99").getOrThrow()
        assertEquals(sampleJson, decrypted)

        val wrong = BackupManager.decryptBackupJson(encrypted, "WrongPass123")
        assertTrue(wrong.isFailure)
    }

    @Test
    fun `csv export escapes quotes and preserves columns cleanly`() {
        val notesCsv = BackupManager.exportNotesToCsv(
            listOf(
                NoteEntity(id = 7L, kind = "NOTE", title = "Review \"Project\"", details = "Line 1, item A", priority = 2, isCompleted = true, createdAt = 1000L)
            )
        )
        assertTrue(notesCsv.startsWith("id,kind,title,details,priority,completed,createdAt"))
        assertTrue(notesCsv.contains("\"Review \"\"Project\"\"\""))
        assertTrue(notesCsv.contains("\"Line 1, item A\""))

        val logsCsv = BackupManager.exportTaskLogsToCsv(
            listOf(
                TaskLogEntity(id = 3L, planId = "p9", stepOrder = 1, agentName = "Research", title = "Query", actionType = "SEARCH", status = "SUCCESS", resultMessage = "OK", timestamp = 2000L)
            )
        )
        assertTrue(logsCsv.contains("\"Research\",\"Query\",\"SEARCH\",\"SUCCESS\",\"OK\""))
    }

    @Test
    fun `wav trimmer writes valid RIFF header and expected trimmed byte length`() {
        val tempDir = File(context.cacheDir, "wav_test_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val sampleRate = 16000
            val channels = 1
            val bitsPerSample = 16
            val bytesPerSec = sampleRate * channels * (bitsPerSample / 8)
            val totalSeconds = 2
            val pcmSize = bytesPerSec * totalSeconds
            val src = File(tempDir, "source.wav")
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray())
                putInt(36 + pcmSize)
                put("WAVE".toByteArray())
                put("fmt ".toByteArray())
                putInt(16)
                putShort(1)
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(bytesPerSec)
                putShort((channels * (bitsPerSample / 8)).toShort())
                putShort(bitsPerSample.toShort())
                put("data".toByteArray())
                putInt(pcmSize)
            }.array()
            src.writeBytes(header + ByteArray(pcmSize) { (it % 120).toByte() })

            val dst = File(tempDir, "trimmed.wav")
            WavAudioTrimmer.trimWavFile(src, dst, startMs = 500L, endMs = 1500L).getOrThrow()
            val outBytes = dst.readBytes()
            val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("RIFF", String(outBytes.copyOfRange(0, 4)))
            assertEquals("WAVE", String(outBytes.copyOfRange(8, 12)))
            val reportedDataSize = outBuf.getInt(40)
            assertEquals(outBytes.size - 44, reportedDataSize)
            assertEquals(bytesPerSec, reportedDataSize) // 1 second trimmed from 2s file
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `subtitle parser handles SRT and VTT timestamps and active cue lookup`() {
        val srt = """
            1
            00:00:01,000 --> 00:00:04,500
            Welcome to ULTRON Desktop.

            2
            00:00:06,000 --> 00:00:09,000
            Diagnostics nominal.
        """.trimIndent()
        val cues = VideoMediaTools.parseSrtOrVtt(srt)
        assertEquals(2, cues.size)
        assertEquals("Welcome to ULTRON Desktop.", VideoMediaTools.activeSubtitleAt(cues, 2500L))
        assertEquals(null, VideoMediaTools.activeSubtitleAt(cues, 5000L))
        assertEquals("Diagnostics nominal.", VideoMediaTools.activeSubtitleAt(cues, 7000L))

        val vtt = """
            WEBVTT

            00:10.000 --> 00:12.500
            Short VTT cue
        """.trimIndent()
        val vttCues = VideoMediaTools.parseSrtOrVtt(vtt)
        assertEquals(1, vttCues.size)
        assertEquals(10_000L, vttCues.first().startMs)
        assertEquals(12_500L, vttCues.first().endMs)
    }

    @Test
    fun `qr encoder generates valid version 1 and 2 matrices and rejects oversized payloads`() {
        val small = UltronQrEncoder.encodeToMatrix("https://ultron.ai").getOrThrow()
        assertEquals(21, small.size) // Version 1 -> 21x21
        assertTrue(small[0][0] && small[0][6] && small[6][0] && small[6][6]) // Top-left finder
        assertTrue(small[0][20] && small[20][0]) // Top-right and bottom-left finders

        val med = UltronQrEncoder.encodeToMatrix("ULTRON-TOKEN-1234567890-ABCDEF").getOrThrow()
        assertEquals(25, med.size) // Version 2 -> 25x25

        val bmp = UltronQrEncoder.renderBitmap("ULTRON", pixelSize = 250).getOrThrow()
        assertTrue(bmp.width >= 100 && bmp.height == bmp.width)

        assertTrue(UltronQrEncoder.encodeToMatrix("").isFailure)
        assertTrue(UltronQrEncoder.encodeToMatrix("X".repeat(120)).isFailure)
    }

    @Test
    fun `notification intelligence, quiet hours, blocked keywords, and risk scanner behave accurately`() {
        val (otpCat, otpScore) = JarvisTools.classifyNotification("com.android.mms", "Bank", "Your OTP 482910 for UPI payment")
        assertEquals("OTP_FINANCE", otpCat)
        assertEquals(3, otpScore)

        val (promoCat, promoScore) = JarvisTools.classifyNotification("com.shop.app", "Deal", "Flash sale 50% off promo today")
        assertEquals("PROMO_SPAM", promoCat)
        assertEquals(1, promoScore)

        val (msgCat, msgScore) = JarvisTools.classifyNotification("com.whatsapp", "Alice", "Urgent meeting updated", "urgent,meeting")
        assertEquals("MESSAGE", msgCat)
        assertEquals(3, msgScore)

        assertTrue(JarvisTools.matchesBlockedKeywords("Special casino bonus inside", "lottery, casino, spam"))
        assertFalse(JarvisTools.matchesBlockedKeywords("Meeting at 10 AM", "lottery, casino"))

        // Overnight wrap 23:00 -> 07:00
        assertTrue(JarvisTools.isWithinQuietHours(true, "23:00", "07:00", 23 * 60 + 30))
        assertTrue(JarvisTools.isWithinQuietHours(true, "23:00", "07:00", 2 * 60))
        assertFalse(JarvisTools.isWithinQuietHours(true, "23:00", "07:00", 14 * 60))
        assertFalse(JarvisTools.isWithinQuietHours(false, "23:00", "07:00", 2 * 60))

        assertEquals("https://example.com/auth", JarvisTools.extractFirstUrl("Please visit https://example.com/auth now"))
        assertTrue(JarvisTools.analyzeMessageRisk("Verify KYC immediately at bit.ly/claim").contains("CAUTION"))
    }

    @Test
    fun `automation condition evaluator gates charging, battery, and wifi accurately`() {
        assertTrue(AutomationConditionEvaluator.evaluate("CHARGING", 40, true, false).first)
        assertFalse(AutomationConditionEvaluator.evaluate("CHARGING", 40, false, true).first)
        assertTrue(AutomationConditionEvaluator.evaluate("BATTERY_ABOVE_30", 55, false, false).first)
        assertFalse(AutomationConditionEvaluator.evaluate("BATTERY_ABOVE_30", 18, true, true).first)
        assertTrue(AutomationConditionEvaluator.evaluate("BATTERY_LOW", 15, false, false).first)
        assertFalse(AutomationConditionEvaluator.evaluate("BATTERY_LOW", 60, false, false).first)
        assertTrue(AutomationConditionEvaluator.evaluate("WIFI_CONNECTED", 50, false, true).first)
        assertFalse(AutomationConditionEvaluator.evaluate("WIFI_CONNECTED", 50, true, false).first)
    }

    @Test
    fun `developer workspace engine formats JSON, tokenizes syntax, and searches across files`() {
        val dev = DeveloperWorkspaceEngine(context)
        dev.saveFile("Config.json", "{\"alpha\":1,\"flag\":true}", createSnapshot = false)
        val pretty = DeveloperWorkspaceEngine.formatJson("{\"alpha\":1}").getOrThrow()
        assertTrue(pretty.contains("\n"))

        val kotlinTokens = DeveloperWorkspaceEngine.tokenizeSyntaxLine("fun test() = \"ok\" // 42", isJson = false)
        assertTrue(kotlinTokens.any { it.text == "fun" && it.kind == SyntaxTokenKind.KEYWORD })
        assertTrue(kotlinTokens.any { it.text == "\"ok\"" && it.kind == SyntaxTokenKind.STRING })

        val matches = dev.searchAcrossFiles("alpha")
        assertTrue(matches.any { it.fileName == "Config.json" && it.lineNumber == 1 })
    }

    @Test
    fun `universal search finds local notes, notifications, messages and honors newest sort`() = runTest {
        val engine = UniversalSearchEngine(MediaCatalogEngine(context), LiveWebIntelligence())
        val notes = listOf(
            NoteEntity(id = 1, kind = "NOTE", title = "Ultron blueprint older", createdAt = 100L),
            NoteEntity(id = 2, kind = "TODO", title = "Ultron blueprint newer", createdAt = 900L)
        )
        val notifs = listOf(
            NotificationLogEntity(id = 1, packageName = "com.app", appLabel = "Mail", sender = "Sam", message = "Ultron specs attached", receivedAt = 500L)
        )
        val msgs = listOf(
            MessageEntity(id = 1, conversationId = 1, role = "user", content = "Check ultron status", timestamp = 600L)
        )

        val bundle = engine.executeSearch(
            rawQuery = "find files about ultron",
            forcedIntent = SearchIntentType.FILE,
            localNotes = notes,
            localNotifications = notifs,
            localMessages = msgs,
            sortMode = ResultSortMode.NEWEST
        )
        assertEquals(2, bundle.noteHits.size)
        assertEquals("Ultron blueprint newer", bundle.noteHits.first().title)
        assertEquals(1, bundle.notificationHits.size)
        assertEquals(1, bundle.messageHits.size)
    }

    @Test
    fun `room MIGRATION_3_4 preserves v3 data and creates v4 columns and tables`() {
        val dbName = "migration_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE automations (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, triggerType TEXT NOT NULL, actionType TEXT NOT NULL, parameter TEXT NOT NULL, scheduledTime TEXT NOT NULL, isEnabled INTEGER NOT NULL, lastRunAt INTEGER)")
                        db.execSQL("CREATE TABLE notifications_log (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, packageName TEXT NOT NULL, appLabel TEXT NOT NULL, sender TEXT NOT NULL, message TEXT NOT NULL, isSensitiveOtp INTEGER NOT NULL, summary TEXT, receivedAt INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO automations (name, triggerType, actionType, parameter, scheduledTime, isEnabled) VALUES ('Existing Rule', 'DAILY_BRIEFING', 'BRIEFING', '', '08:00', 1)")
                        db.execSQL("INSERT INTO notifications_log (packageName, appLabel, sender, message, isSensitiveOtp, receivedAt) VALUES ('com.sms', 'Messages', 'Bank', 'Alert', 0, 12345)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        JarvisDatabase.MIGRATION_3_4.migrate(rawDb)

        rawDb.query("SELECT name, conditionType, delaySeconds FROM automations").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Existing Rule", c.getString(0))
            assertEquals("ANY", c.getString(1))
            assertEquals(0, c.getInt(2))
        }
        rawDb.query("SELECT sender, category, priorityScore FROM notifications_log").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Bank", c.getString(0))
            assertEquals("GENERAL", c.getString(1))
            assertEquals(1, c.getInt(2))
        }
        rawDb.execSQL("INSERT INTO knowledge_items (folder, tags, title, content, summary, sourceRef, linkedIds, createdAt, updatedAt) VALUES ('Work', 'tag', 'Title', 'Body', '', '', '', 1, 1)")
        rawDb.execSQL("INSERT INTO clipboard_snippets (content, isPinned, isFavorite, isSensitive, createdAt) VALUES ('Hello', 1, 0, 0, 1)")
        rawDb.execSQL("INSERT INTO automation_logs (ruleId, ruleName, status, details, timestamp) VALUES (1, 'Rule', 'EXECUTED', 'Done', 1)")
        rawDb.execSQL("INSERT INTO research_entries (topic, summary, verifiedFacts, inferences, citations, createdAt) VALUES ('AI', 'Sum', 'Fact', 'Inf', 'Cit', 1)")

        rawDb.query("SELECT COUNT(*) FROM knowledge_items").use { c -> assertTrue(c.moveToFirst()); assertEquals(1, c.getInt(0)) }
        rawDb.query("SELECT COUNT(*) FROM clipboard_snippets").use { c -> assertTrue(c.moveToFirst()); assertEquals(1, c.getInt(0)) }
        rawDb.query("SELECT COUNT(*) FROM automation_logs").use { c -> assertTrue(c.moveToFirst()); assertEquals(1, c.getInt(0)) }
        rawDb.query("SELECT COUNT(*) FROM research_entries").use { c -> assertTrue(c.moveToFirst()); assertEquals(1, c.getInt(0)) }

        rawDb.close()
        helper.close()
        SQLiteDatabase.deleteDatabase(context.getDatabasePath(dbName))
    }
}
