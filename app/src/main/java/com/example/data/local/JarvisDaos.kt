package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(conversation: ConversationEntity): Long

    @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateTitleAndTime(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE conversations SET updatedAt = :updatedAt WHERE id = :id")
    suspend fun touch(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM conversations")
    suspend fun deleteAll()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun observeForConversation(conversationId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    suspend fun getForConversation(conversationId: Long): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY timestamp DESC LIMIT 120")
    suspend fun getRecentSnapshot(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity): Long

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteForConversation(conversationId: Long)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY priority DESC, updatedAt DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY priority DESC, updatedAt DESC")
    suspend fun getAllSnapshot(): List<MemoryEntity>

    @Query("UPDATE memories SET accessCount = accessCount + 1, lastAccessedAt = :accessedAt WHERE id = :id")
    suspend fun recordAccess(id: Long, accessedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM memories WHERE expiresAt IS NOT NULL AND expiresAt < :nowMillis")
    suspend fun deleteExpired(nowMillis: Long = System.currentTimeMillis()): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: MemoryEntity): Long

    @Update
    suspend fun update(memory: MemoryEntity)

    @Delete
    suspend fun delete(memory: MemoryEntity)

    @Query("DELETE FROM memories")
    suspend fun deleteAll()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isCompleted ASC, priority DESC, createdAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE kind = 'REMINDER' AND isCompleted = 0 ORDER BY dueAtMillis ASC")
    suspend fun getPendingReminders(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface AutomationDao {
    @Query("SELECT * FROM automations ORDER BY id ASC")
    fun observeAll(): Flow<List<AutomationEntity>>

    @Query("SELECT * FROM automations ORDER BY id ASC")
    suspend fun getAllSnapshot(): List<AutomationEntity>

    @Query("SELECT * FROM automations WHERE isEnabled = 1 AND triggerType = :triggerType")
    suspend fun getEnabledByTrigger(triggerType: String): List<AutomationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(automation: AutomationEntity): Long

    @Update
    suspend fun update(automation: AutomationEntity)

    @Delete
    suspend fun delete(automation: AutomationEntity)

    @Query("SELECT COUNT(*) FROM automations")
    suspend fun count(): Int
}

@Dao
interface NotificationLogDao {
    @Query("SELECT * FROM notifications_log ORDER BY receivedAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<NotificationLogEntity>>

    @Query("SELECT * FROM notifications_log ORDER BY receivedAt DESC LIMIT 100")
    suspend fun getRecentSnapshot(): List<NotificationLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: NotificationLogEntity): Long

    @Query("UPDATE notifications_log SET summary = :summary WHERE id = :id")
    suspend fun updateSummary(id: Long, summary: String)

    @Query("DELETE FROM notifications_log")
    suspend fun clearAll()
}

@Dao
interface SmartHomeDao {
    @Query("SELECT * FROM smart_home_devices ORDER BY room ASC, name ASC")
    fun observeAll(): Flow<List<SmartHomeDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(device: SmartHomeDeviceEntity): Long

    @Update
    suspend fun update(device: SmartHomeDeviceEntity)

    @Delete
    suspend fun delete(device: SmartHomeDeviceEntity)
}

@Dao
interface AppUsageDao {
    @Query("SELECT * FROM app_usage ORDER BY launchCount DESC, lastLaunchedAt DESC LIMIT 12")
    fun observeFrequent(): Flow<List<AppUsageEntity>>

    @Query("SELECT * FROM app_usage WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackage(pkg: String): AppUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: AppUsageEntity)
}

@Dao
interface TaskLogDao {
    @Query("SELECT * FROM task_logs ORDER BY timestamp DESC, stepOrder ASC LIMIT 120")
    fun observeRecent(): Flow<List<TaskLogEntity>>

    @Query("SELECT * FROM task_logs WHERE planId = :planId ORDER BY stepOrder ASC")
    suspend fun getByPlanId(planId: String): List<TaskLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskLogEntity): Long

    @Update
    suspend fun update(task: TaskLogEntity)

    @Query("DELETE FROM task_logs")
    suspend fun clearAll()
}

@Dao
interface FileHistoryDao {
    @Query("SELECT * FROM file_history ORDER BY timestamp DESC LIMIT 80")
    fun observeRecent(): Flow<List<FileHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FileHistoryEntity): Long

    @Query("DELETE FROM file_history")
    suspend fun clearAll()
}

@Dao
interface DiagnosticEventDao {
    @Query("SELECT * FROM diagnostic_events ORDER BY timestamp DESC LIMIT 120")
    fun observeRecent(): Flow<List<DiagnosticEventEntity>>

    @Query("SELECT * FROM diagnostic_events ORDER BY timestamp DESC LIMIT 120")
    suspend fun getRecentSnapshot(): List<DiagnosticEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: DiagnosticEventEntity): Long

    @Query("DELETE FROM diagnostic_events")
    suspend fun clearAll()
}

@Dao
interface CustomCommandDao {
    @Query("SELECT * FROM custom_commands ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomCommandEntity>>

    @Query("SELECT * FROM custom_commands WHERE isEnabled = 1")
    suspend fun getEnabledSnapshot(): List<CustomCommandEntity>

    @Query("SELECT * FROM custom_commands ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<CustomCommandEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(cmd: CustomCommandEntity): Long

    @Update
    suspend fun update(cmd: CustomCommandEntity)

    @Delete
    suspend fun delete(cmd: CustomCommandEntity)
}

@Dao
interface MediaTrackDao {
    @Query("SELECT * FROM media_tracks ORDER BY lastPlayedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<MediaTrackEntity>>

    @Query("SELECT * FROM media_tracks WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 30")
    fun observeRecentlyPlayed(): Flow<List<MediaTrackEntity>>

    @Query("SELECT * FROM media_tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaTrackEntity?

    @Query("SELECT * FROM media_tracks ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<MediaTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(track: MediaTrackEntity)

    @Query("UPDATE media_tracks SET lastPositionMs = :positionMs, lastPlayedAt = :playedAt, playCount = playCount + 1 WHERE id = :id")
    suspend fun updatePlaybackProgress(id: String, positionMs: Long, playedAt: Long = System.currentTimeMillis())

    @Query("UPDATE media_tracks SET isSaved = :saved WHERE id = :id")
    suspend fun updateSaved(id: String, saved: Boolean)

    @Delete
    suspend fun delete(track: MediaTrackEntity)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY sortOrder ASC, addedAt ASC")
    fun observeItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items ORDER BY sortOrder ASC")
    fun observeAllItems(): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: PlaylistItemEntity): Long

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Delete
    suspend fun deletePlaylist(playlist: PlaylistEntity)
}

@Dao
interface BrowserDao {
    @Query("SELECT * FROM browser_bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BrowserBookmarkEntity>>

    @Query("SELECT * FROM browser_history ORDER BY visitedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<BrowserHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BrowserBookmarkEntity): Long

    @Delete
    suspend fun deleteBookmark(bookmark: BrowserBookmarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: BrowserHistoryEntity): Long

    @Query("DELETE FROM browser_history")
    suspend fun clearHistory()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 60")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 30")
    suspend fun getRecentSnapshot(): List<SearchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SearchHistoryEntity): Long

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface KnowledgeItemDao {
    @Query("SELECT * FROM knowledge_items ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<KnowledgeItemEntity>>

    @Query("SELECT * FROM knowledge_items ORDER BY updatedAt DESC")
    suspend fun getAllSnapshot(): List<KnowledgeItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: KnowledgeItemEntity): Long

    @Update
    suspend fun update(item: KnowledgeItemEntity)

    @Delete
    suspend fun delete(item: KnowledgeItemEntity)

    @Query("DELETE FROM knowledge_items")
    suspend fun deleteAll()
}

@Dao
interface ClipboardSnippetDao {
    @Query("SELECT * FROM clipboard_snippets ORDER BY isPinned DESC, isFavorite DESC, createdAt DESC LIMIT 80")
    fun observeAll(): Flow<List<ClipboardSnippetEntity>>

    @Query("SELECT * FROM clipboard_snippets ORDER BY isPinned DESC, createdAt DESC LIMIT 80")
    suspend fun getAllSnapshot(): List<ClipboardSnippetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snippet: ClipboardSnippetEntity): Long

    @Update
    suspend fun update(snippet: ClipboardSnippetEntity)

    @Delete
    suspend fun delete(snippet: ClipboardSnippetEntity)

    @Query("DELETE FROM clipboard_snippets")
    suspend fun clearAll()
}

@Dao
interface AutomationLogDao {
    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeRecent(): Flow<List<AutomationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AutomationLogEntity): Long

    @Query("DELETE FROM automation_logs")
    suspend fun clearAll()
}

@Dao
interface ResearchEntryDao {
    @Query("SELECT * FROM research_entries ORDER BY createdAt DESC LIMIT 60")
    fun observeAll(): Flow<List<ResearchEntryEntity>>

    @Query("SELECT * FROM research_entries ORDER BY createdAt DESC LIMIT 60")
    suspend fun getAllSnapshot(): List<ResearchEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ResearchEntryEntity): Long

    @Delete
    suspend fun delete(entry: ResearchEntryEntity)

    @Query("DELETE FROM research_entries")
    suspend fun clearAll()
}

@Dao
interface OAuthConnectionDao {
    @Query("SELECT * FROM oauth_connections ORDER BY providerId ASC")
    fun observeAll(): Flow<List<OAuthConnectionEntity>>

    @Query("SELECT * FROM oauth_connections ORDER BY providerId ASC")
    suspend fun getAllSnapshot(): List<OAuthConnectionEntity>

    @Query("SELECT * FROM oauth_connections WHERE providerId = :providerId LIMIT 1")
    suspend fun getByProvider(providerId: String): OAuthConnectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(connection: OAuthConnectionEntity)

    @Query("DELETE FROM oauth_connections WHERE providerId = :providerId")
    suspend fun deleteByProvider(providerId: String)
}

@Dao
interface VirtualDesktopDao {
    @Query("SELECT * FROM virtual_desktops ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<VirtualDesktopEntity>>

    @Query("SELECT * FROM virtual_desktops ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllSnapshot(): List<VirtualDesktopEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(desktop: VirtualDesktopEntity): Long

    @Update
    suspend fun update(desktop: VirtualDesktopEntity)

    @Delete
    suspend fun delete(desktop: VirtualDesktopEntity)

    @Query("SELECT COUNT(*) FROM virtual_desktops")
    suspend fun count(): Int
}

@Dao
interface DesktopItemDao {
    @Query("SELECT * FROM desktop_items ORDER BY gridRow ASC, gridCol ASC, id ASC")
    fun observeAll(): Flow<List<DesktopItemEntity>>

    @Query("SELECT * FROM desktop_items WHERE desktopId = :desktopId ORDER BY gridRow ASC, gridCol ASC, id ASC")
    suspend fun getForDesktop(desktopId: Long): List<DesktopItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DesktopItemEntity): Long

    @Update
    suspend fun update(item: DesktopItemEntity)

    @Delete
    suspend fun delete(item: DesktopItemEntity)

    @Query("DELETE FROM desktop_items WHERE desktopId = :desktopId")
    suspend fun deleteForDesktop(desktopId: Long)

    @Query("DELETE FROM desktop_items WHERE folderId = :folderId")
    suspend fun deleteChildrenOfFolder(folderId: Long)
}

@Dao
interface DesktopWidgetDao {
    @Query("SELECT * FROM desktop_widgets ORDER BY gridRow ASC, gridCol ASC, id ASC")
    fun observeAll(): Flow<List<DesktopWidgetEntity>>

    @Query("SELECT * FROM desktop_widgets WHERE desktopId = :desktopId ORDER BY gridRow ASC, gridCol ASC, id ASC")
    suspend fun getForDesktop(desktopId: Long): List<DesktopWidgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(widget: DesktopWidgetEntity): Long

    @Update
    suspend fun update(widget: DesktopWidgetEntity)

    @Delete
    suspend fun delete(widget: DesktopWidgetEntity)

    @Query("DELETE FROM desktop_widgets WHERE desktopId = :desktopId")
    suspend fun deleteForDesktop(desktopId: Long)
}

@Dao
interface ExpenseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Query("SELECT * FROM expenses WHERE monthKey = :monthKey ORDER BY createdAt DESC, id DESC")
    suspend fun getByMonth(monthKey: String): List<ExpenseEntity>

    @Query("SELECT * FROM expenses ORDER BY createdAt DESC, id DESC")
    suspend fun getAllSnapshot(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Delete
    suspend fun delete(expense: ExpenseEntity)
}

@Dao
interface UsageEventDao {
    @Insert
    suspend fun insert(event: UsageEventEntity): Long

    @Query("SELECT * FROM usage_events ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentSnapshot(limit: Int = 500): List<UsageEventEntity>

    @Query("DELETE FROM usage_events WHERE timestamp < :olderThanMillis")
    suspend fun pruneOlderThan(olderThanMillis: Long)
}

@Dao
interface SocialPostDao {
    @Query("SELECT * FROM social_posts ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<SocialPostEntity>>

    @Query("SELECT * FROM social_posts ORDER BY createdAt DESC, id DESC")
    suspend fun getAllSnapshot(): List<SocialPostEntity>

    @Query("SELECT * FROM social_posts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SocialPostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(post: SocialPostEntity): Long

    @Update
    suspend fun update(post: SocialPostEntity)

    @Delete
    suspend fun delete(post: SocialPostEntity)
}

@Dao
interface GroceryItemDao {
    @Query("SELECT * FROM grocery_items ORDER BY isChecked ASC, createdAt DESC")
    fun observeAll(): Flow<List<GroceryItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: GroceryItemEntity): Long

    @Update
    suspend fun update(item: GroceryItemEntity)

    @Delete
    suspend fun delete(item: GroceryItemEntity)

    @Query("DELETE FROM grocery_items WHERE isChecked = 1")
    suspend fun clearChecked()
}
