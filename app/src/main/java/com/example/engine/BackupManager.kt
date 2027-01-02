package com.example.engine

import android.util.Base64
import com.example.data.local.AutomationEntity
import com.example.data.local.CustomCommandEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.MemoryEntity
import com.example.data.local.NoteEntity
import com.example.data.local.TaskLogEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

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
            put("schemaVersion", 3)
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
                put("avatarEyeColor", settings.avatarEyeColor)
                put("avatarScale", settings.avatarScale.toDouble())
                put("hudTheme", settings.hudTheme)
                put("cinematicStartup", settings.cinematicStartup)
                put("proactiveEnabled", settings.proactiveEnabled)
                put("visualEffects", settings.visualEffects)
                put("animationIntensity", settings.animationIntensity)
                put("reducedMotion", settings.reducedMotion)
                put("highContrastMode", settings.highContrastMode)
                put("uiScale", settings.uiScale.toDouble())
                put("autoSnapEnabled", settings.autoSnapEnabled)
                put("backgroundPlaybackOnMinimize", settings.backgroundPlaybackOnMinimize)
                put("keepAudioOnClose", settings.keepAudioOnClose)
                put("soundEffectsEnabled", settings.soundEffectsEnabled)
                put("floatingAvatarEnabled", settings.floatingAvatarEnabled)
                put("arcReactorConfigJson", settings.arcReactorConfigJson)
                put("arcReactorPresetsJson", settings.arcReactorPresetsJson)
                put("activeThemeJson", settings.activeThemeJson)
                put("customThemesJson", settings.customThemesJson)
                put("favoriteThemeIds", JSONArray(settings.favoriteThemeIds.toList()))
                put("recentThemeIds", settings.recentThemeIds)
                put("themeSyncAvatar", settings.themeSyncAvatar)
                put("themeSyncReactor", settings.themeSyncReactor)
                put("activeExperienceMode", settings.activeExperienceMode)
                put("jarvisModeBundleJson", settings.jarvisModeBundleJson)
                put("ultronModeBundleJson", settings.ultronModeBundleJson)
                put("panelStyle", settings.panelStyle)
                put("homeHeroMode", settings.homeHeroMode)
                put("homeBackgroundPreset", settings.homeBackgroundPreset)
                put("homeBackgroundBrightness", settings.homeBackgroundBrightness.toDouble())
                put("soundEffectsVolume", settings.soundEffectsVolume.toDouble())
                put("soundEffectsMuted", settings.soundEffectsMuted)
                put("soundProfile", settings.soundProfile)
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
            val importedFavorites = s.optJSONArray("favoriteThemeIds")?.let { arr ->
                buildSet {
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i).trim()
                        if (id.isNotEmpty()) add(id)
                    }
                }
            }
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
                    avatarEyeColor = s.optString("avatarEyeColor", cur.avatarEyeColor),
                    avatarScale = s.optDouble("avatarScale", cur.avatarScale.toDouble()).toFloat(),
                    hudTheme = s.optString("hudTheme", cur.hudTheme),
                    cinematicStartup = s.optBoolean("cinematicStartup", cur.cinematicStartup),
                    proactiveEnabled = s.optBoolean("proactiveEnabled", cur.proactiveEnabled),
                    visualEffects = s.optString("visualEffects", cur.visualEffects),
                    animationIntensity = s.optString("animationIntensity", cur.animationIntensity),
                    reducedMotion = s.optBoolean("reducedMotion", cur.reducedMotion),
                    highContrastMode = s.optBoolean("highContrastMode", cur.highContrastMode),
                    uiScale = s.optDouble("uiScale", cur.uiScale.toDouble()).toFloat(),
                    autoSnapEnabled = s.optBoolean("autoSnapEnabled", cur.autoSnapEnabled),
                    backgroundPlaybackOnMinimize = s.optBoolean("backgroundPlaybackOnMinimize", cur.backgroundPlaybackOnMinimize),
                    keepAudioOnClose = s.optBoolean("keepAudioOnClose", cur.keepAudioOnClose),
                    soundEffectsEnabled = s.optBoolean("soundEffectsEnabled", cur.soundEffectsEnabled),
                    floatingAvatarEnabled = s.optBoolean("floatingAvatarEnabled", cur.floatingAvatarEnabled),
                    arcReactorConfigJson = if (s.has("arcReactorConfigJson")) s.optString("arcReactorConfigJson", cur.arcReactorConfigJson) else cur.arcReactorConfigJson,
                    arcReactorPresetsJson = if (s.has("arcReactorPresetsJson")) s.optString("arcReactorPresetsJson", cur.arcReactorPresetsJson) else cur.arcReactorPresetsJson,
                    activeThemeJson = if (s.has("activeThemeJson")) s.optString("activeThemeJson", cur.activeThemeJson) else cur.activeThemeJson,
                    customThemesJson = if (s.has("customThemesJson")) s.optString("customThemesJson", cur.customThemesJson) else cur.customThemesJson,
                    favoriteThemeIds = importedFavorites ?: cur.favoriteThemeIds,
                    recentThemeIds = if (s.has("recentThemeIds")) s.optString("recentThemeIds", cur.recentThemeIds) else cur.recentThemeIds,
                    themeSyncAvatar = s.optBoolean("themeSyncAvatar", cur.themeSyncAvatar),
                    themeSyncReactor = s.optBoolean("themeSyncReactor", cur.themeSyncReactor),
                    activeExperienceMode = s.optString("activeExperienceMode", cur.activeExperienceMode),
                    jarvisModeBundleJson = if (s.has("jarvisModeBundleJson")) s.optString("jarvisModeBundleJson", cur.jarvisModeBundleJson) else cur.jarvisModeBundleJson,
                    ultronModeBundleJson = if (s.has("ultronModeBundleJson")) s.optString("ultronModeBundleJson", cur.ultronModeBundleJson) else cur.ultronModeBundleJson,
                    panelStyle = s.optString("panelStyle", cur.panelStyle),
                    homeHeroMode = s.optString("homeHeroMode", cur.homeHeroMode),
                    homeBackgroundPreset = s.optString("homeBackgroundPreset", cur.homeBackgroundPreset),
                    homeBackgroundBrightness = s.optDouble("homeBackgroundBrightness", cur.homeBackgroundBrightness.toDouble()).toFloat(),
                    soundEffectsVolume = s.optDouble("soundEffectsVolume", cur.soundEffectsVolume.toDouble()).toFloat(),
                    soundEffectsMuted = s.optBoolean("soundEffectsMuted", cur.soundEffectsMuted),
                    soundProfile = s.optString("soundProfile", cur.soundProfile)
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

    fun encryptBackupJson(plainJson: String, passphrase: String): String {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters." }
        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, 65_536, 256)
        val secretBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded
        val aesKey = SecretKeySpec(secretBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        return JSONObject().apply {
            put("ultronEncryptedBackup", true)
            put("version", 1)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("ciphertext", Base64.encodeToString(cipherBytes, Base64.NO_WRAP))
        }.toString(2)
    }

    fun isEncryptedBackup(rawPayload: String): Boolean {
        return runCatching { JSONObject(rawPayload).optBoolean("ultronEncryptedBackup", false) }.getOrDefault(false)
    }

    fun decryptBackupJson(encryptedPayload: String, passphrase: String): Result<String> = runCatching {
        require(passphrase.isNotBlank()) { "Passphrase required for encrypted backup." }
        val root = JSONObject(encryptedPayload)
        require(root.optBoolean("ultronEncryptedBackup", false)) { "Not an encrypted ULTRON backup." }
        val salt = Base64.decode(root.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(root.getString("iv"), Base64.NO_WRAP)
        val cipherBytes = Base64.decode(root.getString("ciphertext"), Base64.NO_WRAP)
        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, 65_536, 256)
        val secretBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded
        val aesKey = SecretKeySpec(secretBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    fun exportNotesToCsv(notes: List<NoteEntity>): String {
        val sb = StringBuilder("id,kind,title,details,priority,completed,createdAt\n")
        notes.forEach { n ->
            sb.append(n.id).append(',')
                .append(csvEscape(n.kind)).append(',')
                .append(csvEscape(n.title)).append(',')
                .append(csvEscape(n.details)).append(',')
                .append(n.priority).append(',')
                .append(n.isCompleted).append(',')
                .append(n.createdAt).append('\n')
        }
        return sb.toString()
    }

    fun exportTaskLogsToCsv(logs: List<TaskLogEntity>): String {
        val sb = StringBuilder("id,planId,stepOrder,agentName,title,actionType,status,resultMessage,timestamp\n")
        logs.forEach { t ->
            sb.append(t.id).append(',')
                .append(csvEscape(t.planId)).append(',')
                .append(t.stepOrder).append(',')
                .append(csvEscape(t.agentName)).append(',')
                .append(csvEscape(t.title)).append(',')
                .append(csvEscape(t.actionType)).append(',')
                .append(csvEscape(t.status)).append(',')
                .append(csvEscape(t.resultMessage)).append(',')
                .append(t.timestamp).append('\n')
        }
        return sb.toString()
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
