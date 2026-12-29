package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AutomationEntity
import com.example.data.local.CustomCommandEntity
import com.example.data.local.DiagnosticEventEntity
import com.example.data.local.FileHistoryEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.MemoryEntity
import com.example.data.local.NoteEntity
import com.example.data.local.TaskLogEntity
import com.example.engine.BackupManager
import com.example.engine.DeveloperWorkspaceEngine
import com.example.engine.DiagnosticsEngine
import com.example.engine.FileManagerEngine
import com.example.ui.screens.CommandDeckScreen
import com.example.ui.theme.JarvisTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronPlatformRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: JarvisDatabase
    private lateinit var prefs: JarvisPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = JarvisPreferences(context)
    }

    @After
    fun tearDown() {
        db.close()
        File(context.filesDir, "ultron_vault").deleteRecursively()
        File(context.filesDir, "ultron_projects").deleteRecursively()
        File(context.filesDir, "ultron_project_snapshots").deleteRecursively()
        DiagnosticsEngine.clearLastCrashReport(context)
    }

    @Test
    fun `file manager vault CRUD and duplicate sha256 detection work`() = runTest {
        val engine = FileManagerEngine(context)
        val sampleA = File(engine.vaultDir, "alpha.txt").apply { writeText("identical-ultron-payload-123") }
        val itemA = engine.listVaultFiles().first { it.name == "alpha.txt" }

        val copied = engine.duplicateVaultFile(itemA, "alpha_copy.txt").getOrThrow()
        assertEquals(2, engine.listVaultFiles().size)

        val dupGroups = engine.findDuplicates(engine.listVaultFiles())
        assertEquals(1, dupGroups.size)
        assertEquals(2, dupGroups.first().items.size)

        val renamed = engine.renameVaultFile(copied, "beta.txt").getOrThrow()
        assertEquals("beta.txt", renamed.name)

        assertTrue(engine.deleteFile(renamed))
        assertTrue(sampleA.exists())
        assertEquals(1, engine.listVaultFiles().size)
    }

    @Test
    fun `developer workspace saves files, creates snapshots, and rolls back`() {
        val dev = DeveloperWorkspaceEngine(context)
        dev.saveFile("Main.kt", "fun v1() = 1")
        dev.saveFile("Main.kt", "fun v2() = 2", createSnapshot = true)

        val snapshots = dev.listSnapshotsFor("Main.kt")
        assertEquals(1, snapshots.size)

        val restored = dev.restoreSnapshot("Main.kt", snapshots.first().snapshotName).getOrThrow()
        assertEquals("fun v1() = 1", restored.content)
        assertTrue(dev.analyzeProjectStructure().contains("Main.kt"))
    }

    @Test
    fun `room entities and json backup export import roundtrip cleanly`() = runTest {
        db.memoryDao().insert(MemoryEntity(category = "Project", keyLabel = "Codename", value = "ULTRON"))
        db.noteDao().insert(NoteEntity(kind = "TODO", title = "Finish verification", priority = 2))
        db.automationDao().insert(AutomationEntity(name = "Morning Brief", triggerType = "DAILY_BRIEFING", actionType = "BRIEFING"))
        db.customCommandDao().insert(CustomCommandEntity(triggerPhrase = "night mode", agentRole = "AUTOMATION", actionSteps = "mute volume then torch off"))
        db.taskLogDao().insert(TaskLogEntity(planId = "p1", stepOrder = 1, agentName = "Main ULTRON Core", title = "Ping", actionType = "SYSTEM", status = "SUCCESS"))
        db.fileHistoryDao().insert(FileHistoryEntity(uriOrPath = "file:///a", displayName = "a.txt", mimeType = "text/plain", sizeBytes = 10, action = "IMPORTED"))
        db.diagnosticEventDao().insert(DiagnosticEventEntity(category = "SYSTEM", severity = "INFO", title = "Boot", details = "Nominal"))

        assertEquals(1, db.taskLogDao().observeRecent().first().size)
        assertEquals(1, db.fileHistoryDao().observeRecent().first().size)
        assertEquals(1, db.diagnosticEventDao().getRecentSnapshot().size)

        val json = BackupManager.exportToJson(db, prefs)
        assertTrue(json.contains("ULTRON"))
        assertTrue(json.contains("night mode"))

        // Clear all restorable tables and re-import
        db.memoryDao().deleteAll()
        db.noteDao().deleteAll()
        val summary = BackupManager.importFromJson(json, db, prefs).getOrThrow()
        assertEquals(1, summary.memoriesCount)
        assertEquals(1, summary.notesCount)
        assertNotNull(db.memoryDao().getAllSnapshot().firstOrNull { it.value == "ULTRON" })
    }

    @Test
    fun `command deck screen renders ultron expansion modules and navigates`() {
        var clickedRoute: String? = null
        composeRule.setContent {
            JarvisTheme {
                CommandDeckScreen(onNavigate = { clickedRoute = it })
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("COMMAND DECK").assertIsDisplayed()
        composeRule.onNodeWithTag("deck_task_manager").assertIsDisplayed()
        composeRule.onNodeWithTag("deck_file_manager").assertIsDisplayed()
        composeRule.onNodeWithTag("command_deck_grid").performScrollToNode(hasTestTag("deck_desktop_workspace"))
        composeRule.onNodeWithTag("deck_desktop_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("command_deck_grid").performScrollToNode(hasTestTag("deck_developer_studio"))
        composeRule.onNodeWithTag("deck_developer_studio").assertIsDisplayed()
        composeRule.onNodeWithTag("command_deck_grid").performScrollToNode(hasTestTag("deck_diagnostics"))
        composeRule.onNodeWithTag("deck_diagnostics").assertIsDisplayed()
        composeRule.onNodeWithTag("command_deck_grid").performScrollToNode(hasTestTag("deck_task_manager"))
        composeRule.onNodeWithTag("deck_task_manager").performClick()
        assertEquals("task_manager", clickedRoute)
    }

    @Test
    fun `wake listening modes privacy mute and barge in preferences persist`() = runTest {
        prefs.update {
            it.copy(
                wakeWordEnabled = true,
                wakeListeningMode = "CHARGING",
                wakePrivacyMuted = true,
                bargeInEnabled = false
            )
        }
        val saved = prefs.current()
        assertTrue(saved.wakeWordEnabled)
        assertEquals("CHARGING", saved.wakeListeningMode)
        assertTrue(saved.wakePrivacyMuted)
        assertEquals(false, saved.bargeInEnabled)
    }
}
