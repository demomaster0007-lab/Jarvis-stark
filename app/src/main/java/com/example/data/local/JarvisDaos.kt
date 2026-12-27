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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: MessageEntity): Long

    @Query("DELETE FROM messages WHERE conversationId = :conversationId")
    suspend fun deleteForConversation(conversationId: Long)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    suspend fun getAllSnapshot(): List<MemoryEntity>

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
