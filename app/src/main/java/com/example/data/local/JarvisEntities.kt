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
    val category: String, // "Profile", "Preference", "Project", "Task", "Contact"
    val keyLabel: String,
    val value: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // "NOTE" | "TODO" | "REMINDER"
    val title: String,
    val details: String = "",
    val dueAtMillis: Long? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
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
    val lastRunAt: Long? = null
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
    val receivedAt: Long = System.currentTimeMillis()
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
