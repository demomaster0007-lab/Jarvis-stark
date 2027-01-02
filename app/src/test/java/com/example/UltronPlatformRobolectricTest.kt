package com.example

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AutomationEntity
import com.example.data.local.CustomCommandEntity
import com.example.data.local.DiagnosticEventEntity
import com.example.data.local.FileHistoryEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.JarvisSettings
import com.example.data.local.MemoryEntity
import com.example.data.local.NoteEntity
import com.example.data.local.TaskLogEntity
import com.example.engine.BackupManager
import com.example.engine.DeveloperWorkspaceEngine
import com.example.engine.DiagnosticsEngine
import com.example.engine.FileManagerEngine
import com.example.engine.VoiceCoreState
import com.example.ui.components.HolographicPedestalCanvas
import com.example.ui.components.UltronAvatarCanvas
import com.example.ui.components.UltronHexEmblemCanvas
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
        File(context.filesDir, "ultron_generated_music").deleteRecursively()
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

        val customTheme = com.example.ui.theme.UltronThemeLibrary.ARCTIC_WHITE.copy(
            id = "CUSTOM_BACKUP_THEME",
            name = "Backup Arctic",
            isBuiltIn = false
        )
        val customReactor = com.example.engine.ArcReactorConfig.DEFAULT.copy(presetName = "Backup Core")
        prefs.update {
            it.copy(
                activeThemeJson = customTheme.serialize(),
                customThemesJson = com.example.ui.theme.UltronThemeSpec.serializeList(listOf(customTheme)),
                favoriteThemeIds = setOf("ARCTIC_WHITE", "ULTRON_SIGNATURE"),
                recentThemeIds = "CUSTOM_BACKUP_THEME",
                themeSyncAvatar = false,
                themeSyncReactor = true,
                arcReactorConfigJson = customReactor.serialize(),
                floatingAvatarEnabled = true,
                highContrastMode = true
            )
        }

        val json = BackupManager.exportToJson(db, prefs)
        assertTrue(json.contains("\"schemaVersion\": 3"))
        assertTrue(json.contains("ULTRON"))
        assertTrue(json.contains("night mode"))
        assertTrue(json.contains("CUSTOM_BACKUP_THEME"))
        assertTrue(json.contains("Backup Core"))

        // Clear restorable tables and reset preferences before re-importing
        db.memoryDao().deleteAll()
        db.noteDao().deleteAll()
        prefs.update {
            it.copy(
                activeThemeJson = "",
                customThemesJson = "",
                favoriteThemeIds = emptySet(),
                recentThemeIds = "",
                themeSyncAvatar = true,
                themeSyncReactor = false,
                arcReactorConfigJson = "",
                floatingAvatarEnabled = false,
                highContrastMode = false
            )
        }
        val summary = BackupManager.importFromJson(json, db, prefs).getOrThrow()
        assertEquals(1, summary.memoriesCount)
        assertEquals(1, summary.notesCount)
        assertNotNull(db.memoryDao().getAllSnapshot().firstOrNull { it.value == "ULTRON" })
        val restored = prefs.current()
        assertEquals("CUSTOM_BACKUP_THEME", com.example.ui.theme.UltronThemeSpec.deserialize(restored.activeThemeJson).id)
        assertEquals(1, com.example.ui.theme.UltronThemeSpec.deserializeList(restored.customThemesJson).size)
        assertTrue("ARCTIC_WHITE" in restored.favoriteThemeIds)
        assertEquals(false, restored.themeSyncAvatar)
        assertTrue(restored.themeSyncReactor)
        assertEquals("Backup Core", com.example.engine.ArcReactorConfig.deserialize(restored.arcReactorConfigJson).presetName)
        assertTrue(restored.floatingAvatarEnabled)
        assertTrue(restored.highContrastMode)
    }

    @Test
    fun `jarvis theme exposes accurate dark and light ultron tokens`() {
        var darkIsLight = true
        var lightIsLight = false
        composeRule.setContent {
            JarvisTheme(themeSpec = com.example.ui.theme.UltronThemeLibrary.ULTRON_SIGNATURE) {
                darkIsLight = com.example.ui.theme.LocalUltronThemeTokens.current.isLight
            }
        }
        composeRule.waitForIdle()
        assertEquals(false, darkIsLight)

        val lightSpec = com.example.ui.theme.UltronThemeLibrary.ARCTIC_WHITE
        assertEquals(true, lightSpec.isLightTheme)
        assertTrue(lightSpec.surfaceColor != com.example.ui.theme.UltronThemeLibrary.ULTRON_SIGNATURE.surfaceColor)
        lightIsLight = lightSpec.isLightTheme
        assertTrue(lightIsLight)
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
        composeRule.onNodeWithTag("command_deck_grid").performScrollToNode(hasTestTag("deck_task_manager"))
        composeRule.onNodeWithTag("deck_task_manager").assertIsDisplayed()
        composeRule.onNodeWithTag("command_deck_grid").performScrollToNode(hasTestTag("deck_file_manager"))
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

    @Test
    fun `default ultron cyan theme and 3d avatar components render cleanly`() = runTest {
        val defaults = JarvisSettings()
        assertEquals("CYAN", defaults.hudTheme)
        assertEquals("AVATAR_ULTRON_3D", defaults.avatarStyle)
        assertEquals(false, defaults.autoSnapEnabled)
        assertEquals(true, defaults.backgroundPlaybackOnMinimize)
        assertEquals(false, defaults.keepAudioOnClose)

        composeRule.setContent {
            JarvisTheme(hudTheme = defaults.hudTheme) {
                androidx.compose.foundation.layout.Column {
                    UltronHexEmblemCanvas(modifier = androidx.compose.ui.Modifier.size(36.dp))
                    listOf("AVATAR_ULTRON_3D", "AVATAR_ANDROID", "AVATAR_HOLO", "AVATAR_MALE", "AVATAR_FEMALE").forEach { style ->
                        UltronAvatarCanvas(
                            state = VoiceCoreState.LISTENING,
                            audioLevel = 0.6f,
                            feminineProfile = style == "AVATAR_FEMALE",
                            avatarStyle = style,
                            eyeColorId = "CRIMSON",
                            avatarScale = 0.95f,
                            modifier = androidx.compose.ui.Modifier.size(120.dp)
                        )
                    }
                    HolographicPedestalCanvas(
                        audioLevel = 0.5f,
                        isActive = true,
                        modifier = androidx.compose.ui.Modifier.size(200.dp, 24.dp)
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `manifest defaults MainActivity to portrait with orientation configChanges`() {
        val pm = context.packageManager
        val component = android.content.ComponentName(context, MainActivity::class.java)
        val info = pm.getActivityInfo(component, 0)
        assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, info.screenOrientation)
        val requiredFlags = android.content.pm.ActivityInfo.CONFIG_ORIENTATION or
            android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE or
            android.content.pm.ActivityInfo.CONFIG_SCREEN_LAYOUT or
            android.content.pm.ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE
        assertEquals(requiredFlags, info.configChanges and requiredFlags)
    }

    @Test
    @Config(qualifiers = "w840dp-h380dp-land")
    fun `landscape phone qualifier renders command deck and sensitive delete contract holds`() {
        val fileItem = com.example.engine.ManagedFileItem(
            id = "f1",
            name = "secret_plan.txt",
            mimeType = "text/plain",
            sizeBytes = 256L,
            lastModified = 1000L,
            uriString = "file:///secret_plan.txt",
            isInVault = true
        )
        val pending = com.example.viewmodel.PendingSensitiveAction.DeleteFile(fileItem)
        assertEquals("secret_plan.txt", pending.item.name)

        val ctx = com.example.viewmodel.VoiceExecutionContext(
            lastCommandRaw = "Open Instagram, search for Google",
            lastOpenedAppName = "Instagram",
            lastOpenedAppPackage = "com.instagram.android",
            lastSearchQuery = "Google",
            lastNavigatedRoute = "core"
        )
        assertEquals("Instagram", ctx.lastOpenedAppName)

        var selectedRoute: String? = null
        composeRule.setContent {
            JarvisTheme(hudTheme = "CYAN") {
                CommandDeckScreen(onNavigate = { selectedRoute = it })
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("COMMAND DECK").assertIsDisplayed()
        composeRule.onNodeWithTag("deck_file_manager").performClick()
        assertEquals("file_manager", selectedRoute)
    }

    @Test
    fun `room v3 media, playlist, browser, and search history daos persist properly`() = runTest {
        val track = com.example.data.local.MediaTrackEntity(
            id = "gen_001",
            title = "Midnight Cyan",
            artist = "ULTRON Studio",
            sourceType = "GENERATED",
            mediaKind = "AUDIO",
            uriString = "file:///midnight.wav",
            genre = "Cinematic",
            bpm = 96,
            durationMs = 24000L,
            isSaved = false
        )
        db.mediaTrackDao().upsert(track)
        db.mediaTrackDao().updateSaved("gen_001", true)
        db.mediaTrackDao().updatePlaybackProgress("gen_001", positionMs = 12500L, playedAt = 5000L)

        val storedTrack = db.mediaTrackDao().getById("gen_001")
        assertNotNull(storedTrack)
        assertEquals(true, storedTrack!!.isSaved)
        assertEquals(12500L, storedTrack.lastPositionMs)
        assertEquals(1, storedTrack.playCount)
        assertEquals(1, db.mediaTrackDao().observeRecentlyPlayed().first().size)

        val playlistId = db.playlistDao().insertPlaylist(
            com.example.data.local.PlaylistEntity(name = "Night Focus", description = "AI & Ambient")
        )
        db.playlistDao().insertItem(
            com.example.data.local.PlaylistItemEntity(playlistId = playlistId, trackId = "gen_001", sortOrder = 0)
        )
        val playlistItems = db.playlistDao().observeItems(playlistId).first()
        assertEquals(1, playlistItems.size)
        assertEquals("gen_001", playlistItems.first().trackId)

        db.browserDao().insertBookmark(com.example.data.local.BrowserBookmarkEntity(title = "Android", url = "https://developer.android.com"))
        db.browserDao().insertHistory(com.example.data.local.BrowserHistoryEntity(title = "DuckDuckGo", url = "https://duckduckgo.com"))
        assertEquals(1, db.browserDao().observeBookmarks().first().size)
        assertEquals(1, db.browserDao().observeHistory().first().size)

        db.searchHistoryDao().insert(
            com.example.data.local.SearchHistoryEntity(
                query = "Search for latest technology news",
                intentKind = "WEB",
                summary = "AI and Jetpack Media3 updates",
                topResultUrl = "https://developer.android.com"
            )
        )
        assertEquals(1, db.searchHistoryDao().getRecentSnapshot().size)
    }

    @Test
    @Config(qualifiers = "w840dp-h380dp-land")
    fun `command deck launches floating media windows and window chrome actions respond`() {
        var launchedTarget: String? = null
        composeRule.setContent {
            JarvisTheme(hudTheme = "CYAN") {
                CommandDeckScreen(onNavigate = { launchedTarget = it })
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("command_deck_grid").performScrollToNode(hasTestTag("deck_music_studio"))
        composeRule.onNodeWithTag("deck_music_studio").performClick()
        assertEquals("music_studio", launchedTarget)

        composeRule.onNodeWithTag("command_deck_grid").performScrollToNode(hasTestTag("deck_web_browser"))
        composeRule.onNodeWithTag("deck_web_browser").performClick()
        assertEquals("web_browser", launchedTarget)
    }

    @Test
    @Config(qualifiers = "w840dp-h380dp-land")
    fun `floating desktop window chrome triggers minimize, maximize, pin, opacity, snap, and close`() {
        var minimized = false
        var maximized = false
        var closed = false
        var pinned = false
        var snapped: String? = null
        val winState = com.example.engine.UltronFloatingWindowState(
            type = com.example.engine.UltronFloatingWindowType.MEDIA_PLAYER,
            isOpen = true
        )
        composeRule.setContent {
            JarvisTheme(hudTheme = "CYAN") {
                com.example.ui.components.UltronDesktopWindowFrame(
                    windowState = winState,
                    areaWidthPx = 1800f,
                    areaHeightPx = 900f,
                    areaWidthDp = 820,
                    areaHeightDp = 360,
                    onFocus = {},
                    onMove = { _, _ -> },
                    onResize = { _, _ -> },
                    onSnap = { snapped = it },
                    onToggleAlwaysOnTop = { pinned = true },
                    onMinimize = { minimized = true },
                    onToggleMaximize = { maximized = true },
                    onClose = { closed = true }
                ) {
                    androidx.compose.material3.Text("Media Body Ready")
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floating_win_MEDIA_PLAYER").assertIsDisplayed()
        composeRule.onNodeWithTag("win_resize_br_MEDIA_PLAYER", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("win_pin_MEDIA_PLAYER").performClick()
        composeRule.onNodeWithTag("win_opacity_MEDIA_PLAYER").performClick()
        composeRule.onNodeWithTag("win_snap_MEDIA_PLAYER").performClick()
        composeRule.onNodeWithTag("win_min_MEDIA_PLAYER").performClick()
        composeRule.onNodeWithTag("win_max_MEDIA_PLAYER").performClick()
        composeRule.onNodeWithTag("win_close_MEDIA_PLAYER").performClick()
        assertTrue(pinned)
        assertNotNull(snapped)
        assertTrue(minimized)
        assertTrue(maximized)
        assertTrue(closed)
    }

    @Test
    @Config(qualifiers = "w840dp-h380dp-land")
    fun `calculator floating window evaluates expression cleanly`() {
        composeRule.setContent {
            JarvisTheme(hudTheme = "CYAN") {
                com.example.ui.components.CalculatorWindowBody()
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calc_btn_7").performClick()
        composeRule.onNodeWithTag("calc_btn_+").performClick()
        composeRule.onNodeWithTag("calc_btn_8").performClick()
        composeRule.onNodeWithTag("calc_btn_=").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("15", substring = true).assertIsDisplayed()
    }

    @Test
    fun `plugin registry persists toggle state and update inspector reports real version`() {
        val registry = com.example.engine.UltronPluginRegistry(context)
        val initial = registry.listPlugins()
        assertTrue(initial.size >= 6)
        registry.setPluginEnabled("web_intel", false)
        assertEquals(false, registry.isPluginEnabled("web_intel"))
        registry.setPluginEnabled("web_intel", true)
        assertEquals(true, registry.isPluginEnabled("web_intel"))

        val updateInfo = com.example.engine.UltronUpdateInspector.getInfo(context)
        assertTrue(updateInfo.versionName.isNotBlank())
        assertTrue(updateInfo.roomSchemaVersion == 6)
        assertTrue(updateInfo.updatePolicyNote.contains("prohibits silent"))
    }

    @Test
    fun `desktop os settings persist avatar customization and window behavior`() = runTest {
        prefs.update {
            it.copy(
                avatarStyle = "AVATAR_HOLO",
                avatarEyeColor = "EMERALD",
                avatarScale = 1.1f,
                autoSnapEnabled = false,
                backgroundPlaybackOnMinimize = false,
                keepAudioOnClose = true,
                hudTheme = "IRON_GOLD"
            )
        }
        val saved = prefs.current()
        assertEquals("AVATAR_HOLO", saved.avatarStyle)
        assertEquals("EMERALD", saved.avatarEyeColor)
        assertEquals(1.1f, saved.avatarScale, 0.001f)
        assertEquals(false, saved.autoSnapEnabled)
        assertEquals(false, saved.backgroundPlaybackOnMinimize)
        assertEquals(true, saved.keepAudioOnClose)
        assertEquals("IRON_GOLD", saved.hudTheme)
    }

    @Test
    fun `motion accessibility preferences persist cleanly`() = runTest {
        prefs.update {
            it.copy(
                animationIntensity = "CINEMATIC",
                reducedMotion = true,
                highContrastMode = true,
                uiScale = 1.15f,
                soundEffectsEnabled = true
            )
        }
        val saved = prefs.current()
        assertEquals("CINEMATIC", saved.animationIntensity)
        assertTrue(saved.reducedMotion)
        assertTrue(saved.highContrastMode)
        assertEquals(1.15f, saved.uiScale, 0.001f)
        assertTrue(saved.soundEffectsEnabled)
    }

    @Test
    @Config(qualifiers = "w840dp-h380dp-land")
    fun `brand logo lockup renders across dark light and monochrome variants`() {
        composeRule.setContent {
            JarvisTheme(hudTheme = "CYAN") {
                androidx.compose.foundation.layout.Row {
                    com.example.ui.components.UltronFullLogo(
                        subtitle = "Brand Check",
                        state = com.example.ui.components.UltronLogoState.LISTENING,
                        variant = com.example.ui.components.UltronLogoVariant.DARK
                    )
                    com.example.ui.components.UltronBrandEmblem(
                        variant = com.example.ui.components.UltronLogoVariant.LIGHT
                    )
                    com.example.ui.components.UltronBrandEmblem(
                        variant = com.example.ui.components.UltronLogoVariant.MONOCHROME
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ULTRON").assertIsDisplayed()
        composeRule.onNodeWithText("AI").assertIsDisplayed()
        composeRule.onNodeWithText("Brand Check").assertIsDisplayed()
    }

    @Test
    fun `media manager initialize is lazy and does not start playback service at launch`() {
        val mgr = com.example.engine.UltronMediaPlayerManager(context)
        mgr.initialize()
        val shadowApp = org.robolectric.Shadows.shadowOf(context as android.app.Application)
        assertEquals(null, shadowApp.nextStartedService)
        mgr.release()
    }

    @Test
    fun `feedback store persists sanitized corrections, respects disable toggle, and clears`() {
        val store = com.example.engine.UltronFeedbackStore(context)
        store.clearAll()
        store.setLearningEnabled(true)
        store.recordCorrection("Prefer concise answers; ignore OTP 739104")
        val saved = store.getCorrections()
        assertEquals(1, saved.size)
        assertTrue(saved.first().contains("Prefer concise answers"))
        assertEquals(false, saved.first().contains("739104"))

        store.setLearningEnabled(false)
        store.recordCorrection("Should not be saved while disabled")
        assertEquals(1, store.getCorrections().size)

        store.clearAll()
        assertTrue(store.getCorrections().isEmpty())
    }

    @Test
    fun `freeform compatibility store persists records, bounds, and generates category report`() {
        val store = com.example.engine.FreeformCompatibilityStore(context)
        store.upsert(
            com.example.engine.AppCompatRecord(
                packageName = "com.example.calc",
                appLabel = "Calculator",
                isSystemApp = true,
                manifestResizeable = true,
                category = com.example.engine.FreeformCompatCategory.A_NATIVE_FREEFORM,
                lastStrategy = com.example.engine.FreeformLaunchStrategy.NATIVE_FREEFORM_BOUNDS_MODE,
                lastNote = "Launched cleanly",
                lastTestedAtMs = 1700000000000L
            )
        )
        val caps = com.example.engine.FreeformWindowHelper.inspectCapabilities(context)
        val report = store.buildReportText(caps)
        assertTrue(report.contains("Calculator"))
        assertTrue(report.contains("CATEGORY A") || report.contains("Freeform Launch Accepted"))
        assertNotNull(store.loadAll()["com.example.calc"])

        val bounds = com.example.engine.FreeformWindowHelper.computeDefaultBounds(1920, 1080)
        assertTrue(bounds.width() > 300 && bounds.height() > 200)

        // Corrupt JSON recovery check
        assertEquals(
            com.example.ui.theme.UltronThemeLibrary.ULTRON_SIGNATURE.id,
            com.example.ui.theme.UltronThemeSpec.deserialize("{corrupt").id
        )

        val launcher = com.example.engine.AppLauncherManager(context)
        assertEquals(
            com.example.engine.AppSystemCategory.SETTINGS,
            launcher.classifyAppCategory("Settings", "com.android.settings", isSystem = true)
        )
        assertEquals(
            com.example.engine.AppSystemCategory.CAMERA,
            launcher.classifyAppCategory("Camera", "com.oplus.camera", isSystem = true)
        )
    }

    @Test
    fun `preferences persist arc reactor config, floating avatar flag, and custom theme library`() = runTest {
        val customTheme = com.example.ui.theme.UltronThemeLibrary.CRIMSON_REACTOR.copy(
            id = "CUSTOM_ROBO",
            name = "Robo Crimson",
            isBuiltIn = false
        )
        prefs.update {
            it.copy(
                arcReactorConfigJson = com.example.engine.ArcReactorConfig.DEFAULT.copy(presetName = "Robo Test").serialize(),
                arcReactorPresetsJson = com.example.engine.ArcReactorConfig.serializePresetList(listOf(com.example.engine.ArcReactorConfig.DEFAULT)),
                floatingAvatarEnabled = true,
                activeThemeJson = customTheme.serialize(),
                customThemesJson = com.example.ui.theme.UltronThemeSpec.serializeList(listOf(customTheme)),
                favoriteThemeIds = setOf("ULTRON_SIGNATURE", "ARCTIC_WHITE"),
                recentThemeIds = "CUSTOM_ROBO,ULTRON_SIGNATURE",
                themeSyncAvatar = false,
                themeSyncReactor = true
            )
        }
        val saved = prefs.current()
        assertEquals("Robo Test", com.example.engine.ArcReactorConfig.deserialize(saved.arcReactorConfigJson).presetName)
        assertTrue(saved.floatingAvatarEnabled)
        assertEquals("CUSTOM_ROBO", com.example.ui.theme.UltronThemeSpec.deserialize(saved.activeThemeJson).id)
        assertEquals(1, com.example.ui.theme.UltronThemeSpec.deserializeList(saved.customThemesJson).size)
        assertTrue("ARCTIC_WHITE" in saved.favoriteThemeIds)
        assertEquals(false, saved.themeSyncAvatar)
        assertTrue(saved.themeSyncReactor)
    }

    @Test
    @Config(qualifiers = "w840dp-h420dp-land")
    fun `theme studio card and arc reactor render cleanly under both dark and arctic light themes`() {
        composeRule.setContent {
            JarvisTheme(themeSpec = com.example.ui.theme.UltronThemeLibrary.ARCTIC_WHITE) {
                com.example.ui.components.HudBackdrop {
                    androidx.compose.foundation.layout.Column {
                        com.example.ui.components.UltronThemeStudioCard(
                            activeTheme = com.example.ui.theme.UltronThemeLibrary.ARCTIC_WHITE,
                            customThemes = emptyList(),
                            favoriteIds = setOf("ARCTIC_WHITE"),
                            recentIds = listOf("ARCTIC_WHITE"),
                            syncAvatar = true,
                            syncReactor = true,
                            onApplyTheme = {},
                            onSaveCustomTheme = {},
                            onDuplicateTheme = {},
                            onRenameCustomTheme = { _, _ -> },
                            onDeleteCustomTheme = {},
                            onToggleFavorite = {},
                            onImportJson = { true },
                            onExportJson = { "{}" },
                            onResetDefault = {},
                            onSetSyncAvatar = {},
                            onSetSyncReactor = {},
                            onStatusMessage = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ultron_theme_studio_card").assertIsDisplayed()
        composeRule.onNodeWithText("ULTRON THEME STUDIO (46 THEMES)").assertIsDisplayed()
        composeRule.onNodeWithText("LIGHT OS").assertIsDisplayed()
    }

    @Test
    fun `experience mode bundle json round trips user overrides cleanly`() {
        val customJarvis = com.example.ui.theme.UltronModeBundle.defaultFor(
            com.example.ui.theme.UltronExperienceMode.JARVIS
        ).copy(themeId = "DEEP_SPACE", panelStyle = "MATTE_SLATE")
        val restored = com.example.ui.theme.UltronModeBundle.deserialize(
            customJarvis.serialize(),
            com.example.ui.theme.UltronExperienceMode.JARVIS
        )
        assertEquals("DEEP_SPACE", restored.themeId)
        assertEquals("MATTE_SLATE", restored.panelStyle)
    }
}


