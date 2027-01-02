package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MemoryEntity::class,
        NoteEntity::class,
        AutomationEntity::class,
        NotificationLogEntity::class,
        SmartHomeDeviceEntity::class,
        AppUsageEntity::class,
        TaskLogEntity::class,
        FileHistoryEntity::class,
        DiagnosticEventEntity::class,
        CustomCommandEntity::class,
        MediaTrackEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        BrowserBookmarkEntity::class,
        BrowserHistoryEntity::class,
        SearchHistoryEntity::class,
        KnowledgeItemEntity::class,
        ClipboardSnippetEntity::class,
        AutomationLogEntity::class,
        ResearchEntryEntity::class,
        OAuthConnectionEntity::class,
        VirtualDesktopEntity::class,
        DesktopItemEntity::class,
        DesktopWidgetEntity::class,
        ExpenseEntity::class,
        UsageEventEntity::class,
        SocialPostEntity::class,
        GroceryItemEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun memoryDao(): MemoryDao
    abstract fun noteDao(): NoteDao
    abstract fun automationDao(): AutomationDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun smartHomeDao(): SmartHomeDao
    abstract fun appUsageDao(): AppUsageDao
    abstract fun taskLogDao(): TaskLogDao
    abstract fun fileHistoryDao(): FileHistoryDao
    abstract fun diagnosticEventDao(): DiagnosticEventDao
    abstract fun customCommandDao(): CustomCommandDao
    abstract fun mediaTrackDao(): MediaTrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun browserDao(): BrowserDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun knowledgeItemDao(): KnowledgeItemDao
    abstract fun clipboardSnippetDao(): ClipboardSnippetDao
    abstract fun automationLogDao(): AutomationLogDao
    abstract fun researchEntryDao(): ResearchEntryDao
    abstract fun oAuthConnectionDao(): OAuthConnectionDao
    abstract fun virtualDesktopDao(): VirtualDesktopDao
    abstract fun desktopItemDao(): DesktopItemDao
    abstract fun desktopWidgetDao(): DesktopWidgetDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun usageEventDao(): UsageEventDao
    abstract fun socialPostDao(): SocialPostDao
    abstract fun groceryItemDao(): GroceryItemDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN priority INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS task_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        planId TEXT NOT NULL,
                        stepOrder INTEGER NOT NULL,
                        agentName TEXT NOT NULL,
                        title TEXT NOT NULL,
                        actionType TEXT NOT NULL,
                        status TEXT NOT NULL,
                        resultMessage TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS file_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        uriOrPath TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        action TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS diagnostic_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        category TEXT NOT NULL,
                        severity TEXT NOT NULL,
                        title TEXT NOT NULL,
                        details TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_commands (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        triggerPhrase TEXT NOT NULL,
                        agentRole TEXT NOT NULL,
                        actionSteps TEXT NOT NULL,
                        isEnabled INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS media_tracks (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        album TEXT NOT NULL,
                        sourceType TEXT NOT NULL,
                        mediaKind TEXT NOT NULL,
                        uriString TEXT NOT NULL,
                        artworkUrl TEXT NOT NULL,
                        lyrics TEXT NOT NULL,
                        genre TEXT NOT NULL,
                        mood TEXT NOT NULL,
                        bpm INTEGER NOT NULL,
                        durationMs INTEGER NOT NULL,
                        lastPositionMs INTEGER NOT NULL,
                        isSaved INTEGER NOT NULL,
                        playCount INTEGER NOT NULL,
                        lastPlayedAt INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playlists (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playlist_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        playlistId INTEGER NOT NULL,
                        trackId TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        addedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS browser_bookmarks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        url TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS browser_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        url TEXT NOT NULL,
                        visitedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS search_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        query TEXT NOT NULL,
                        intentKind TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        topResultUrl TEXT NOT NULL,
                        searchedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE automations ADD COLUMN conditionType TEXT NOT NULL DEFAULT 'ANY'")
                db.execSQL("ALTER TABLE automations ADD COLUMN delaySeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notifications_log ADD COLUMN category TEXT NOT NULL DEFAULT 'GENERAL'")
                db.execSQL("ALTER TABLE notifications_log ADD COLUMN priorityScore INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS knowledge_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        folder TEXT NOT NULL,
                        tags TEXT NOT NULL,
                        title TEXT NOT NULL,
                        content TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        sourceRef TEXT NOT NULL,
                        linkedIds TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS clipboard_snippets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        content TEXT NOT NULL,
                        isPinned INTEGER NOT NULL,
                        isFavorite INTEGER NOT NULL,
                        isSensitive INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS automation_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ruleId INTEGER NOT NULL,
                        ruleName TEXT NOT NULL,
                        status TEXT NOT NULL,
                        details TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS research_entries (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        topic TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        verifiedFacts TEXT NOT NULL,
                        inferences TEXT NOT NULL,
                        citations TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE memories ADD COLUMN priority INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE memories ADD COLUMN expiresAt INTEGER")
                db.execSQL("ALTER TABLE memories ADD COLUMN accessCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE memories ADD COLUMN lastAccessedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS oauth_connections (
                        providerId TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        accountEmail TEXT NOT NULL,
                        scopes TEXT NOT NULL,
                        status TEXT NOT NULL,
                        connectedAt INTEGER NOT NULL,
                        expiresAt INTEGER NOT NULL,
                        lastVerifiedAt INTEGER NOT NULL,
                        lastError TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS virtual_desktops (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        wallpaperPreset TEXT NOT NULL,
                        customWallpaperUri TEXT NOT NULL,
                        gridCols INTEGER NOT NULL,
                        gridRows INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS desktop_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        desktopId INTEGER NOT NULL,
                        kind TEXT NOT NULL,
                        title TEXT NOT NULL,
                        targetRef TEXT NOT NULL,
                        folderId INTEGER,
                        gridCol INTEGER NOT NULL,
                        gridRow INTEGER NOT NULL,
                        iconTintHex INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS desktop_widgets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        desktopId INTEGER NOT NULL,
                        widgetType TEXT NOT NULL,
                        title TEXT NOT NULL,
                        gridCol INTEGER NOT NULL,
                        gridRow INTEGER NOT NULL,
                        colSpan INTEGER NOT NULL,
                        rowSpan INTEGER NOT NULL,
                        opacity REAL NOT NULL,
                        isVisible INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expenses (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        amount REAL NOT NULL,
                        category TEXT NOT NULL,
                        note TEXT NOT NULL,
                        monthKey TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS usage_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        kind TEXT NOT NULL,
                        packageName TEXT NOT NULL,
                        appLabel TEXT NOT NULL,
                        detail TEXT NOT NULL,
                        hourOfDay INTEGER NOT NULL,
                        dayOfWeek INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS social_posts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        platform TEXT NOT NULL,
                        topic TEXT NOT NULL,
                        hook TEXT NOT NULL,
                        caption TEXT NOT NULL,
                        cta TEXT NOT NULL,
                        hashtags TEXT NOT NULL,
                        imageIdea TEXT NOT NULL,
                        bestTime TEXT NOT NULL,
                        viralScore INTEGER NOT NULL,
                        viralReason TEXT NOT NULL,
                        postUrl TEXT NOT NULL,
                        reach INTEGER NOT NULL,
                        likes INTEGER NOT NULL,
                        comments INTEGER NOT NULL,
                        shares INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS grocery_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        quantity TEXT NOT NULL,
                        category TEXT NOT NULL,
                        isChecked INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: JarvisDatabase? = null

        fun getInstance(context: Context): JarvisDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    "jarvis_core.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9
                    )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
