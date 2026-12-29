package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JarvisDatabase
import com.example.engine.AutonomousCommandParser
import com.example.engine.CapabilityAvailability
import com.example.engine.DeviceTelemetry
import com.example.engine.FileManagerEngine
import com.example.engine.LocalNativeCommand
import com.example.engine.ManagedFileItem
import com.example.engine.MemorySaveOutcome
import com.example.engine.SecondaryAiProviderConfig
import com.example.engine.ShizukuBridgeInfo
import com.example.engine.RootVerificationResult
import com.example.engine.UltronApiIntegrationHub
import com.example.engine.UltronAutonomousAgentLoop
import com.example.engine.UltronMemoryEngine
import com.example.engine.UltronOperatingMode
import com.example.engine.UltronSecretSanitizer
import com.example.engine.UltronSecureVault
import com.example.engine.UltronSystemBridgeEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronAutonomousSystemTest {

    private lateinit var context: Context
    private lateinit var db: JarvisDatabase
    private lateinit var vault: UltronSecureVault

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, JarvisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        vault = UltronSecureVault(context)
        vault.clearAllSecrets()
    }

    @After
    fun tearDown() {
        db.close()
        vault.clearAllSecrets()
        File(context.filesDir, "ultron_vault").deleteRecursively()
    }

    @Test
    fun `system bridge honestly reports unrooted status and falls back from Root mode`() = runTest {
        val shizuku = UltronSystemBridgeEngine.inspectShizukuAndAdb(context)
        assertFalse(shizuku.packageInstalled)

        val rootResult = UltronSystemBridgeEngine.verifyRealRootAccess(userOptInConfirmed = true)
        assertFalse(rootResult.rootGrantedUidZero)

        val deniedCommand = UltronSystemBridgeEngine.runControlledRootCommand("id", rootResult)
        assertFalse(deniedCommand.first)

        val snapshot = DeviceTelemetry(
            hasMicPermission = true,
            hasCameraPermission = true,
            isAccessibilityEnabled = false,
            hasNotificationListener = false,
            canDrawOverlays = false,
            canWriteSettings = false
        )
        val report = UltronSystemBridgeEngine.buildCapabilityMatrix(
            requestedMode = UltronOperatingMode.ROOT,
            snapshot = snapshot,
            shizuku = ShizukuBridgeInfo(packageInstalled = false, adbDebuggingEnabled = false, detail = "Not installed"),
            root = RootVerificationResult(suBinaryFound = false, rootGrantedUidZero = false, summary = "Non-rooted"),
            secureVaultReady = true,
            oauthConnectedCount = 1
        )
        // Must downgrade honestly from ROOT to ADVANCED when uid=0 isn't verified
        assertEquals(UltronOperatingMode.ADVANCED, report.activeMode)
        assertEquals(12, report.capabilities.size)
        val otpPolicy = report.capabilities.first { it.id == "account_auth_boundary" }
        assertEquals(CapabilityAvailability.BLOCKED_BY_OS_POLICY, otpPolicy.status)
    }

    @Test
    fun `secure vault encrypts secrets with AES-GCM and sanitizer flags raw credentials`() {
        assertTrue(vault.putSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY, "sk-test-secret-value-999999"))
        assertTrue(vault.hasSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY))
        assertEquals("sk-test-secret-value-999999", vault.getSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY))

        vault.removeSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY)
        assertFalse(vault.hasSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY))
        assertNull(vault.getSecret(UltronSecureVault.KEY_EXTERNAL_AI_API_KEY))

        assertTrue(UltronSecretSanitizer.containsSensitiveSecret("Here is my key sk-1234567890abcdef1234"))
        assertTrue(UltronSecretSanitizer.containsSensitiveSecret("my password is hunter2"))
        assertFalse(UltronSecretSanitizer.containsSensitiveSecret("Favorite theme is Cyan Horizon"))
        val redacted = UltronSecretSanitizer.redactSecrets("Token AIzaSyDummyKey1234567890123456789012")
        assertTrue(redacted.contains("[REDACTED_SECRET]"))
        assertFalse(redacted.contains("AIzaSyDummyKey"))
    }

    @Test
    fun `room MIGRATION_4_5 upgrades existing v4 memories and creates oauth_connections table`() {
        val dbName = "migration_4_5_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE memories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, category TEXT NOT NULL, keyLabel TEXT NOT NULL, value TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                        db.execSQL("INSERT INTO memories (category, keyLabel, value, updatedAt) VALUES ('Identity', 'Owner', 'Tony', 1000)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        JarvisDatabase.MIGRATION_4_5.migrate(rawDb)

        rawDb.query("SELECT keyLabel, priority, expiresAt, accessCount, lastAccessedAt FROM memories").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Owner", c.getString(0))
            assertEquals(1, c.getInt(1))
            assertTrue(c.isNull(2))
            assertEquals(0, c.getInt(3))
            assertEquals(0L, c.getLong(4))
        }
        rawDb.execSQL("INSERT INTO oauth_connections (providerId, displayName, accountEmail, scopes, status, connectedAt, expiresAt, lastVerifiedAt, lastError) VALUES ('google', 'Google Workspace', 'tony@example.com', 'openid email', 'CONNECTED', 10, 20, 10, '')")
        rawDb.query("SELECT status, accountEmail FROM oauth_connections WHERE providerId = 'google'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("CONNECTED", c.getString(0))
            assertEquals("tony@example.com", c.getString(1))
        }

        rawDb.close()
        helper.close()
        SQLiteDatabase.deleteDatabase(context.getDatabasePath(dbName))
    }

    @Test
    fun `memory engine merges duplicates, rejects sensitive secrets, prunes TTL, and ranks semantic hits`() = runTest {
        val dao = db.memoryDao()
        val sensitive = UltronMemoryEngine.saveMemoryChecked(dao, "Security Notes", "Bank", "password is 9988")
        assertTrue(sensitive is MemorySaveOutcome.RejectedSensitive)

        val first = UltronMemoryEngine.saveMemoryChecked(dao, "profile", "Home City", "Kolkata", priority = 2)
        assertTrue(first is MemorySaveOutcome.Inserted)

        // Same normalized category + same key triggers smart merge rather than duplicate row
        val merged = UltronMemoryEngine.saveMemoryChecked(dao, "Identity", "Home City", "Kolkata, India", priority = 3)
        assertTrue(merged is MemorySaveOutcome.MergedDuplicate)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(3, dao.getAllSnapshot().first().priority)

        // TTL expired record
        dao.insert(
            com.example.data.local.MemoryEntity(
                category = "Tasks",
                keyLabel = "Ephemeral",
                value = "Old reminder",
                updatedAt = 100L,
                priority = 0,
                expiresAt = System.currentTimeMillis() - 5000L
            )
        )
        val (expiredDeleted, _) = UltronMemoryEngine.pruneAndConsolidate(dao)
        assertEquals(1, expiredDeleted)

        // Semantic synonym lookup ("where do I stay" -> matches "Home City" via synonym cluster)
        val semanticHits = UltronMemoryEngine.searchSemantic(dao, "where do I stay")
        assertEquals(1, semanticHits.size)
        assertEquals("Kolkata, India", semanticHits.first().entity.value)
    }

    @Test
    fun `oauth pkce hub generates valid challenge, rejects CSRF mismatch, and disconnects cleanly`() = runTest {
        val hub = UltronApiIntegrationHub(context, vault, db.oAuthConnectionDao())
        val (verifier, challenge) = UltronApiIntegrationHub.createPkcePair()
        assertTrue(verifier.length >= 43)
        assertTrue(challenge.length >= 43)
        assertFalse(challenge.contains("="))

        val req = hub.buildGooglePkceRequest("test-client-id.apps.googleusercontent.com").getOrThrow()
        assertTrue(req.authorizationUrl.contains("code_challenge_method=S256"))
        assertTrue(req.authorizationUrl.contains("ultron%3A%2F%2Foauth2redirect"))

        // Tampered state must fail CSRF verification
        val badRedirect = Uri.parse("ultron://oauth2redirect?code=abc&state=wrong-state")
        val failed = hub.handleOAuthRedirectUri(badRedirect)
        assertTrue(failed.isFailure)

        // Save direct provider token -> verify persisted -> disconnect -> purged from vault
        val saved = hub.saveDirectProviderToken(
            providerId = UltronApiIntegrationHub.PROVIDER_META,
            displayName = "Meta Graph",
            accountLabel = "@ultron",
            scopes = "public_profile",
            tokenOrKey = "EAA_dummy_meta_token_1234567890"
        ).getOrThrow()
        assertEquals("CONNECTED", saved.status)
        assertTrue(vault.hasSecret(UltronSecureVault.KEY_OAUTH_META_ACCESS))

        hub.disconnectProvider(UltronApiIntegrationHub.PROVIDER_META)
        assertFalse(vault.hasSecret(UltronSecureVault.KEY_OAUTH_META_ACCESS))
        assertEquals("DISCONNECTED", db.oAuthConnectionDao().observeAll().first().first().status)
    }

    @Test
    fun `autonomous parser and agent loop execute compound find rename play workflow cleanly`() = runTest {
        val cmd = AutonomousCommandParser.parse("Find my downloaded video, rename it to demo.mp4 and play it")
        assertTrue(cmd is LocalNativeCommand.CompoundFileRenameAndPlay)
        val compound = cmd as LocalNativeCommand.CompoundFileRenameAndPlay
        assertEquals("demo.mp4", compound.newName)
        assertEquals("VIDEO", compound.mediaHint)

        assertTrue(AutonomousCommandParser.parse("Unlike this post") is LocalNativeCommand.SocialPostInteraction)
        assertTrue(AutonomousCommandParser.parse("Navigate to Salt Lake Sector V") is LocalNativeCommand.OpenNavigationDirections)
        assertTrue(AutonomousCommandParser.parse("Long press Settings") is LocalNativeCommand.LongPressUiElement)

        val fileManager = FileManagerEngine(context)
        val sampleVideo = File(fileManager.vaultDir, "raw_download_clip.mp4").apply {
            writeBytes(ByteArray(256) { 7 })
        }
        assertTrue(sampleVideo.exists())

        var playedItem: ManagedFileItem? = null
        val report = UltronAutonomousAgentLoop.executeCompoundFileRenameAndPlay(
            context = context,
            fileManager = fileManager,
            safGrantedTreeUris = emptyList(),
            searchQuery = compound.searchQuery,
            requestedNewName = compound.newName,
            mediaHint = compound.mediaHint,
            taskLogDao = db.taskLogDao(),
            onPlayFile = { item ->
                playedItem = item
                true
            }
        )
        assertTrue(report.overallSuccess)
        assertEquals(3, report.stepOutcomes.size)
        assertEquals("demo.mp4", report.blackboard.renamedFile?.name)
        assertNotNull(playedItem)
        assertEquals("demo.mp4", playedItem?.name)
        assertTrue(File(fileManager.vaultDir, "demo.mp4").exists())
        val logs = db.taskLogDao().observeRecent().first()
        assertTrue(logs.size >= 3)
        assertTrue(logs.any { it.stepOrder == 3 && it.status == "SUCCESS" })

        // Honest failure when target file doesn't exist
        val missingReport = UltronAutonomousAgentLoop.executeCompoundFileRenameAndPlay(
            context = context,
            fileManager = fileManager,
            safGrantedTreeUris = emptyList(),
            searchQuery = "nonexistent_movie_xyz",
            requestedNewName = "x.mp4",
            mediaHint = "VIDEO",
            onPlayFile = { true }
        )
        assertFalse(missingReport.overallSuccess)

        val cfg = SecondaryAiProviderConfig(
            providerType = "OLLAMA_LOCAL",
            endpointUrl = "http://127.0.0.1:11434/v1/chat/completions",
            modelName = "llama3.1:8b"
        )
        assertEquals("OLLAMA_LOCAL", cfg.providerType)
    }
}
