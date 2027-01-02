package com.example

import android.content.Context
import android.view.KeyEvent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DesktopItemEntity
import com.example.data.local.JarvisDatabase
import com.example.engine.DesktopShortcutAction
import com.example.engine.FileManagerEngine
import com.example.engine.UltronDesktopEngine
import com.example.ui.theme.ThemeCategory
import com.example.ui.theme.UltronThemeLibrary
import kotlinx.coroutines.runBlocking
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
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronDesktopEnvironmentTest {

    private lateinit var context: Context
    private lateinit var db: JarvisDatabase
    private lateinit var fileEngine: FileManagerEngine

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fileEngine = FileManagerEngine(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `database schema v6 seeds virtual desktops items and widgets correctly`() = runBlocking {
        UltronDesktopEngine.ensureSeeded(db)
        val desktops = db.virtualDesktopDao().getAllSnapshot()
        assertEquals(4, desktops.size)
        assertEquals("Main Command", desktops[0].name)

        val d1Id = desktops[0].id
        val items = db.desktopItemDao().getForDesktop(d1Id)
        assertTrue(items.size >= 5)
        assertTrue(items.any { it.title == "This PC / Files" && it.kind == "WINDOW_SHORTCUT" })
        assertTrue(items.any { it.kind == "FOLDER" && it.title == "System Tools" })

        val widgets = db.desktopWidgetDao().getForDesktop(d1Id)
        assertTrue(widgets.isNotEmpty())
        assertTrue(widgets.any { it.widgetType == "ARC_REACTOR" })
        assertTrue(widgets.any { it.widgetType == "CLOCK" })
    }

    @Test
    fun `auto align desktop icons assigns compact 2d grid coordinates`() {
        val testItems = (1..6).map { i ->
            DesktopItemEntity(
                id = i.toLong(),
                desktopId = 1L,
                kind = "APP",
                title = "App $i",
                gridRow = 0,
                gridCol = 0
            )
        }

        val aligned = UltronDesktopEngine.autoAlignItems(testItems, cols = 6, rows = 4)
        assertEquals(6, aligned.size)
        assertEquals(0, aligned[0].gridCol)
        assertEquals(0, aligned[0].gridRow)
        assertEquals(1, aligned[4].gridCol)
        assertEquals(0, aligned[4].gridRow)
        assertEquals(1, aligned[5].gridCol)
        assertEquals(1, aligned[5].gridRow)
    }

    @Test
    fun `matchKeyEvent resolves key combinations to desktop OS actions`() {
        val bindings = UltronDesktopEngine.loadShortcutBindings("")

        val searchEvent = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SPACE, 0, KeyEvent.META_CTRL_ON)
        assertEquals(DesktopShortcutAction.OPEN_UNIVERSAL_SEARCH, UltronDesktopEngine.matchKeyEvent(searchEvent, bindings))

        val explorerEvent = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_E, 0, KeyEvent.META_META_ON)
        assertEquals(DesktopShortcutAction.OPEN_FILE_EXPLORER, UltronDesktopEngine.matchKeyEvent(explorerEvent, bindings))

        val desktop1Event = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_1, 0, KeyEvent.META_CTRL_ON)
        assertEquals(DesktopShortcutAction.DESKTOP_1, UltronDesktopEngine.matchKeyEvent(desktop1Event, bindings))

        val showDesktopEvent = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_D, 0, KeyEvent.META_META_ON)
        assertEquals(DesktopShortcutAction.SHOW_DESKTOP_MINIMIZE_ALL, UltronDesktopEngine.matchKeyEvent(showDesktopEvent, bindings))

        val cycleEvent = KeyEvent(0L, 0L, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB, 0, KeyEvent.META_ALT_ON)
        assertEquals(DesktopShortcutAction.SWITCH_NEXT_WINDOW, UltronDesktopEngine.matchKeyEvent(cycleEvent, bindings))
    }

    @Test
    fun `inspectConnectedDisplays reports displays properly via DisplayManager`() {
        val displays = UltronDesktopEngine.inspectConnectedDisplays(context)
        assertTrue(displays.isNotEmpty())
        val internalDisplay = displays.firstOrNull { it.isInternal }
        assertNotNull(internalDisplay)
        assertTrue(internalDisplay!!.widthPx > 0)
        assertTrue(internalDisplay.heightPx > 0)
    }

    @Test
    fun `theme library includes 34 built in themes including 4 windows themes`() {
        val allThemes = UltronThemeLibrary.ALL_BUILT_IN
        assertEquals(34, allThemes.size)

        val windowsThemes = allThemes.filter { it.category == ThemeCategory.WINDOWS }
        assertEquals(4, windowsThemes.size)
        assertTrue(windowsThemes.any { it.id == "WINDOWS_11_DARK" })
        assertTrue(windowsThemes.any { it.id == "WINDOWS_11_LIGHT" })
        assertTrue(windowsThemes.any { it.id == "WINDOWS_10_FLUENT" })
        assertTrue(windowsThemes.any { it.id == "WINDOWS_7_AERO" })
    }

    @Test
    fun `dual pane file engine creates archives extracts files and blocks zip-slip traversal`() = runBlocking {
        val vaultDir = fileEngine.vaultDir
        assertTrue(vaultDir.exists())

        val fileA = File(vaultDir, "test_doc_a.txt").apply {
            writeText("ULTRON Desktop Environment File A Content")
        }
        val fileB = File(vaultDir, "test_doc_b.txt").apply {
            writeText("ULTRON Desktop Environment File B Content")
        }

        val listing = fileEngine.listVaultDirectory(vaultDir)
        val managedA = listing.first { it.name == "test_doc_a.txt" }
        val managedB = listing.first { it.name == "test_doc_b.txt" }

        val zipResult = fileEngine.createZipArchive(listOf(managedA, managedB), "test_archive.zip", vaultDir)
        assertTrue(zipResult.isSuccess)
        val zipItem = zipResult.getOrThrow()
        assertTrue(zipItem.sizeBytes > 0L)

        val extractResult = fileEngine.extractZipArchive(zipItem, "extracted_test", vaultDir)
        assertTrue(extractResult.isSuccess)
        val extractedFiles = extractResult.getOrThrow()
        assertEquals(2, extractedFiles.size)
        val extractedA = File(vaultDir, "extracted_test/test_doc_a.txt")
        assertTrue(extractedA.exists())
        assertEquals("ULTRON Desktop Environment File A Content", extractedA.readText())

        val props = fileEngine.inspectProperties(managedA)
        val sha = props["SHA-256"]
        assertNotNull(sha)
        assertEquals(64, sha!!.length)

        val maliciousZipFile = File(vaultDir, "malicious.zip")
        ZipOutputStream(FileOutputStream(maliciousZipFile)).use { zos ->
            val entry = ZipEntry("../../escaped_file.txt")
            zos.putNextEntry(entry)
            zos.write("HACK ATTEMPT".toByteArray())
            zos.closeEntry()
        }
        val maliciousItem = fileEngine.listVaultDirectory(vaultDir).first { it.name == "malicious.zip" }
        val zipSlipResult = fileEngine.extractZipArchive(maliciousItem, "safe_extract_target", vaultDir)
        assertTrue(zipSlipResult.isFailure)
        assertFalse(File(vaultDir.parentFile, "escaped_file.txt").exists())

        // Clean up
        fileA.delete()
        fileB.delete()
        File(vaultDir, "test_archive.zip").delete()
        maliciousZipFile.delete()
        File(vaultDir, "extracted_test").deleteRecursively()
        File(vaultDir, "safe_extract_target").deleteRecursively()
        Unit
    }
}
