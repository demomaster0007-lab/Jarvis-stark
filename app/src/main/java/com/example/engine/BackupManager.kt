package com.example.engine

import com.example.data.local.AutomationEntity
import com.example.data.local.CustomCommandEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.MemoryEntity
import com.example.data.local.NoteEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupRestoreSummary(
    val memoriesCount: Int,
    val notesCount: Int,
    val automationsCount: Int,
    val commandsCount: Int
)

object BackupManager {

    suspend fun exportToJson(db: JarvisDatabase, prefs: JarvisPreferences): String {
        val settings = prefs.current()
        val memories = db.memoryDao().getAllSnapshot()
        val notes = db.noteDao().getAllSnapshot()
        val automations = db.automationDao().getAllSnapshot()
        val customCommands = db.customCommandDao().getAllSnapshot()

        return JSONObject().apply {
            put("schemaVersion", 2)
            put("exportedAt", System.currentTimeMillis())
            put("settings", JSONObject().apply {
                put("aiLanguage", settings.aiLanguage)
                put("voiceLanguage", settings.voiceLanguage)
                put("speechSpeed", settings.speechSpeed.toDouble())
                put("speechPitch", settings.speechPitch.toDouble())
                put("autoSpeakReplies", settings.autoSpeakReplies)
                put("continuousListening", settings.continuousListening)
                put("wakeWordPhrase", settings.wakeWordPhrase)
                put("preferredModel", settings.preferredModel)
                put("preferredAddressTitle", settings.preferredAddressTitle)
                put("avatarStyle", settings.avatarStyle)
                put("hudTheme", settings.hudTheme)
                put("cinematicStartup", settings.cinematicStartup)
                put("proactiveEnabled", settings.proactiveEnabled)
            })
            put("memories", JSONArray().apply {
                memories.forEach { m ->
                    put(JSONObject().apply {
                        put("category", m.category)
                        put("keyLabel", m.keyLabel)
                        put("value", m.value)
                    })
                }
            })
            put("notes", JSONArray().apply {
                notes.forEach { n ->
                    put(JSONObject().apply {
                        put("kind", n.kind)
                        put("title", n.title)
                        put("details", n.details)
                        put("priority", n.priority)
                        put("isCompleted", n.isCompleted)
                        if (n.dueAtMillis != null) put("dueAtMillis", n.dueAtMillis)
                    })
                }
            })
            put("automations", JSONArray().apply {
                automations.forEach { a ->
                    put(JSONObject().apply {
                        put("name", a.name)
                        put("triggerType", a.triggerType)
                        put("actionType", a.actionType)
                        put("parameter", a.parameter)
                        put("scheduledTime", a.scheduledTime)
                        put("isEnabled", a.isEnabled)
                    })
                }
            })
            put("customCommands", JSONArray().apply {
                customCommands.forEach { c ->
                    put(JSONObject().apply {
                        put("triggerPhrase", c.triggerPhrase)
                        put("agentRole", c.agentRole)
                        put("actionSteps", c.actionSteps)
                        put("isEnabled", c.isEnabled)
                    })
                }
            })
        }.toString(2)
    }

    suspend fun importFromJson(
        rawJson: String,
        db: JarvisDatabase,
        prefs: JarvisPreferences
    ): Result<BackupRestoreSummary> = runCatching {
        val root = JSONObject(rawJson)

        root.optJSONObject("settings")?.let { s ->
            prefs.update { cur ->
                cur.copy(
                    aiLanguage = s.optString("aiLanguage", cur.aiLanguage),
                    voiceLanguage = s.optString("voiceLanguage", cur.voiceLanguage),
                    speechSpeed = s.optDouble("speechSpeed", cur.speechSpeed.toDouble()).toFloat(),
                    speechPitch = s.optDouble("speechPitch", cur.speechPitch.toDouble()).toFloat(),
                    autoSpeakReplies = s.optBoolean("autoSpeakReplies", cur.autoSpeakReplies),
                    continuousListening = s.optBoolean("continuousListening", cur.continuousListening),
                    wakeWordPhrase = s.optString("wakeWordPhrase", cur.wakeWordPhrase),
                    preferredModel = s.optString("preferredModel", cur.preferredModel),
                    preferredAddressTitle = s.optString("preferredAddressTitle", cur.preferredAddressTitle),
                    avatarStyle = s.optString("avatarStyle", cur.avatarStyle),
                    hudTheme = s.optString("hudTheme", cur.hudTheme),
                    cinematicStartup = s.optBoolean("cinematicStartup", cur.cinematicStartup),
                    proactiveEnabled = s.optBoolean("proactiveEnabled", cur.proactiveEnabled)
                )
            }
        }

        val existingMems = db.memoryDao().getAllSnapshot().map { "${it.category}::${it.keyLabel}::${it.value}" }.toSet()
        var memAdded = 0
        root.optJSONArray("memories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val cat = o.optString("category", "General")
                val k = o.optString("keyLabel")
                val v = o.optString("value")
                if (k.isNotBlank() && v.isNotBlank() && "$cat::$k::$v" !in existingMems) {
                    db.memoryDao().insert(MemoryEntity(category = cat, keyLabel = k, value = v))
                    memAdded++
                }
            }
        }

        val existingNotes = db.noteDao().getAllSnapshot().map { "${it.kind}::${it.title}" }.toSet()
        var notesAdded = 0
        root.optJSONArray("notes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val kind = o.optString("kind", "NOTE")
                val title = o.optString("title")
                if (title.isNotBlank() && "$kind::$title" !in existingNotes) {
                    db.noteDao().insert(
                        NoteEntity(
                            kind = kind,
                            title = title,
                            details = o.optString("details", ""),
                            priority = o.optInt("priority", 1),
                            isCompleted = o.optBoolean("isCompleted", false),
                            dueAtMillis = if (o.has("dueAtMillis")) o.optLong("dueAtMillis") else null
                        )
                    )
                    notesAdded++
                }
            }
        }

        val existingAutos = db.automationDao().getAllSnapshot().map { it.name }.toSet()
        var autoAdded = 0
        root.optJSONArray("automations")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val name = o.optString("name")
                if (name.isNotBlank() && name !in existingAutos) {
                    db.automationDao().insert(
                        AutomationEntity(
                            name = name,
                            triggerType = o.optString("triggerType", "DAILY_BRIEFING"),
                            actionType = o.optString("actionType", "ANNOUNCE"),
                            parameter = o.optString("parameter", ""),
                            scheduledTime = o.optString("scheduledTime", "08:00"),
                            isEnabled = o.optBoolean("isEnabled", true)
                        )
                    )
                    autoAdded++
                }
            }
        }

        val existingCmds = db.customCommandDao().getAllSnapshot().map { it.triggerPhrase.lowercase() }.toSet()
        var cmdAdded = 0
        root.optJSONArray("customCommands")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val phrase = o.optString("triggerPhrase")
                val steps = o.optString("actionSteps")
                if (phrase.isNotBlank() && phrase.lowercase() !in existingCmds) {
                    db.customCommandDao().insert(
                        CustomCommandEntity(
                            triggerPhrase = phrase,
                            agentRole = o.optString("agentRole", "MAIN"),
                            actionSteps = steps,
                            isEnabled = o.optBoolean("isEnabled", true)
                        )
                    )
                    cmdAdded++
                }
            }
        }

        BackupRestoreSummary(
            memoriesCount = memAdded,
            notesCount = notesAdded,
            automationsCount = autoAdded,
            commandsCount = cmdAdded
        )
    }
}
