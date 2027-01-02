package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String, // "user" | "model" | "system"
    val content: String,
    val actionBadge: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // 10 categories + legacy aliases
    val keyLabel: String,
    val value: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val priority: Int = 1, // 0=Low, 1=Normal, 2=High, 3=Pinned
    val expiresAt: Long? = null, // null = permanent; epoch millis = TTL expiration
    val accessCount: Int = 0,
    val lastAccessedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "oauth_connections")
data class OAuthConnectionEntity(
    @PrimaryKey val providerId: String, // "google" | "meta" | "openai_compatible" | "home_assistant"
    val displayName: String,
    val accountEmail: String = "",
    val scopes: String = "",
    val status: String = "DISCONNECTED", // "CONNECTED" | "EXPIRED" | "ERROR" | "DISCONNECTED"
    val connectedAt: Long = 0L,
    val expiresAt: Long = 0L,
    val lastVerifiedAt: Long = 0L,
    val lastError: String = ""
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // "NOTE" | "TODO" | "REMINDER" | "VOICE_NOTE"
    val title: String,
    val details: String = "",
    val dueAtMillis: Long? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val priority: Int = 1 // 0=Low, 1=Normal, 2=High
)

@Entity(tableName = "automations")
data class AutomationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val triggerType: String, // "BLUETOOTH_CONNECT" | "CHARGING_START" | "DAILY_BRIEFING" | "NOTIFICATION" | "APP_OPEN"
    val actionType: String,  // "ANNOUNCE" | "BRIEFING" | "OPEN_APP" | "FLASHLIGHT" | "REMINDER"
    val parameter: String = "",
    val scheduledTime: String = "08:00",
    val isEnabled: Boolean = true,
    val lastRunAt: Long? = null,
    val conditionType: String = "ANY", // "ANY" | "CHARGING" | "BATTERY_ABOVE_30" | "BATTERY_LOW" | "WIFI_CONNECTED"
    val delaySeconds: Int = 0
)

@Entity(tableName = "notifications_log")
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val message: String,
    val isSensitiveOtp: Boolean = false,
    val summary: String? = null,
    val receivedAt: Long = System.currentTimeMillis(),
    val category: String = "GENERAL", // "MESSAGE" | "OTP_FINANCE" | "PROMO_SPAM" | "CALL_ALERT" | "GENERAL"
    val priorityScore: Int = 1 // 1=Normal, 2=Important, 3=Urgent
)

@Entity(tableName = "smart_home_devices")
data class SmartHomeDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val room: String,
    val category: String, // "Light" | "Plug" | "Fan" | "TV" | "Camera" | "Appliance"
    val entityId: String = "", // Home Assistant entity_id, e.g. light.desk_lamp
    val isOn: Boolean = false,
    val brightness: Int = 80,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_usage")
data class AppUsageEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val launchCount: Int = 1,
    val lastLaunchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_logs")
data class TaskLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: String,
    val stepOrder: Int,
    val agentName: String,
    val title: String,
    val actionType: String,
    val status: String, // "PENDING" | "RUNNING" | "SUCCESS" | "FAILED" | "RETRYING"
    val resultMessage: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "file_history")
data class FileHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriOrPath: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val action: String, // "OPENED" | "ANALYZED" | "COPIED" | "RENAMED" | "IMPORTED"
    val summary: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "diagnostic_events")
data class DiagnosticEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "CRASH" | "AI_LATENCY" | "NETWORK" | "PERMISSION" | "SYSTEM"
    val severity: String, // "INFO" | "WARN" | "ERROR"
    val title: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_commands")
data class CustomCommandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggerPhrase: String,
    val agentRole: String,
    val actionSteps: String,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "media_tracks")
data class MediaTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String = "ULTRON Audio",
    val album: String = "",
    val sourceType: String, // "GENERATED" | "LOCAL" | "VAULT" | "SAF" | "ONLINE"
    val mediaKind: String, // "AUDIO" | "VIDEO"
    val uriString: String,
    val artworkUrl: String = "",
    val lyrics: String = "",
    val genre: String = "",
    val mood: String = "",
    val bpm: Int = 100,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val isSaved: Boolean = true,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_items")
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val trackId: String,
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_bookmarks")
data class BrowserBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_history")
data class BrowserHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val intentKind: String, // "WEB" | "VIDEO" | "MUSIC" | "IMAGE" | "FILE" | "APP"
    val summary: String = "",
    val topResultUrl: String = "",
    val searchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "knowledge_items")
data class KnowledgeItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val folder: String = "Personal", // "Work" | "Study" | "Personal" | "Code" | "Research"
    val tags: String = "",
    val title: String,
    val content: String,
    val summary: String = "",
    val sourceRef: String = "",
    val linkedIds: String = "", // comma-separated KnowledgeItem IDs
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "clipboard_snippets")
data class ClipboardSnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isSensitive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_logs")
data class AutomationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long = 0,
    val ruleName: String,
    val status: String, // "EXECUTED" | "SKIPPED_CONDITION" | "FAILED"
    val details: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "research_entries")
data class ResearchEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val topic: String,
    val summary: String,
    val verifiedFacts: String = "",
    val inferences: String = "",
    val citations: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "virtual_desktops")
data class VirtualDesktopEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val wallpaperPreset: String = "CYBER_GRID",
    val customWallpaperUri: String = "",
    val gridCols: Int = 6,
    val gridRows: Int = 4,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "desktop_items")
data class DesktopItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val desktopId: Long,
    val kind: String, // "APP" | "FOLDER" | "FILE_SHORTCUT" | "WINDOW_SHORTCUT" | "WEB_SHORTCUT" | "SYSTEM"
    val title: String,
    val targetRef: String = "", // packageName, fileUri, UltronFloatingWindowType.name, or URL
    val folderId: Long? = null, // null = top-level desktop icon; non-null = inside folder item id
    val gridCol: Int = 0,
    val gridRow: Int = 0,
    val iconTintHex: Long = 0xFF00E5FFL,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "desktop_widgets")
data class DesktopWidgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val desktopId: Long,
    val widgetType: String, // "CLOCK" | "CALENDAR" | "WEATHER" | "BATTERY" | "STORAGE" | "TELEMETRY" | "QUICK_AI" | "ARC_REACTOR"
    val title: String,
    val gridCol: Int = 0,
    val gridRow: Int = 0,
    val colSpan: Int = 2,
    val rowSpan: Int = 1,
    val opacity: Float = 0.92f,
    val isVisible: Boolean = true
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val category: String,
    val note: String = "",
    val monthKey: String, // "YYYY-MM"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "usage_events")
data class UsageEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // "APP_OPEN" | "COMMAND"
    val packageName: String = "",
    val appLabel: String = "",
    val detail: String = "",
    val hourOfDay: Int = 0,
    val dayOfWeek: Int = 1,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "social_posts")
data class SocialPostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val platform: String = "FACEBOOK", // FACEBOOK | INSTAGRAM | YOUTUBE | X
    val topic: String = "",
    val hook: String = "",
    val caption: String = "",
    val cta: String = "",
    val hashtags: String = "", // comma or space separated
    val imageIdea: String = "",
    val bestTime: String = "",
    val viralScore: Int = 75,
    val viralReason: String = "",
    val postUrl: String = "",
    val reach: Int = 0,
    val likes: Int = 0,
    val comments: Int = 0,
    val shares: Int = 0,
    val status: String = "DRAFT", // DRAFT | POSTED
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "grocery_items")
data class GroceryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val quantity: String = "1",
    val category: String = "General",
    val isChecked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
