package com.example.engine

import com.example.data.local.MemoryDao
import com.example.data.local.MemoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

sealed class MemorySaveOutcome {
    data class Inserted(val entity: MemoryEntity) : MemorySaveOutcome()
    data class MergedDuplicate(val entity: MemoryEntity) : MemorySaveOutcome()
    data class RejectedSensitive(val reason: String) : MemorySaveOutcome()
}

data class RankedMemoryResult(
    val entity: MemoryEntity,
    val score: Double,
    val matchReason: String
)

/**
 * Advanced Long-Term Memory Engine:
 * - 10 structured memory categories
 * - Duplicate detection & smart merging (Jaccard + normalized key match)
 * - Semantic synonym + priority + recency + access frequency ranking
 * - TTL expiration pruning
 * - Secret-leak prevention (rejects passwords, OTPs, bearer tokens, private keys)
 */
object UltronMemoryEngine {

    val CATEGORIES = listOf(
        "Identity",
        "Preferences",
        "Relationships",
        "Schedule",
        "Tasks",
        "Projects",
        "Health & Habits",
        "Devices & Apps",
        "Knowledge",
        "Security Notes"
    )

    private val categoryAliases = mapOf(
        "profile" to "Identity",
        "identity" to "Identity",
        "preference" to "Preferences",
        "preferences" to "Preferences",
        "contact" to "Relationships",
        "relationship" to "Relationships",
        "relationships" to "Relationships",
        "schedule" to "Schedule",
        "calendar" to "Schedule",
        "task" to "Tasks",
        "tasks" to "Tasks",
        "project" to "Projects",
        "projects" to "Projects",
        "health" to "Health & Habits",
        "habits" to "Health & Habits",
        "health & habits" to "Health & Habits",
        "device" to "Devices & Apps",
        "devices" to "Devices & Apps",
        "apps" to "Devices & Apps",
        "devices & apps" to "Devices & Apps",
        "knowledge" to "Knowledge",
        "security" to "Security Notes",
        "security notes" to "Security Notes"
    )

    private val synonymClusters = listOf(
        setOf("video", "movie", "clip", "film", "mp4", "mkv", "media", "watch"),
        setOf("music", "song", "audio", "track", "mp3", "playlist", "listen"),
        setOf("work", "job", "office", "career", "project", "code", "coding", "app"),
        setOf("home", "house", "address", "city", "location", "live", "stay"),
        setOf("family", "mom", "mother", "dad", "father", "brother", "sister", "friend", "contact"),
        setOf("like", "love", "prefer", "favorite", "favourite", "enjoy", "theme", "color"),
        setOf("health", "gym", "workout", "sleep", "medicine", "doctor", "water", "diet"),
        setOf("phone", "device", "realme", "android", "laptop", "watch", "earbuds", "bluetooth"),
        setOf("meeting", "schedule", "appointment", "alarm", "morning", "evening", "routine")
    )

    fun normalizeCategory(raw: String): String {
        val key = raw.trim().lowercase()
        return categoryAliases[key]
            ?: CATEGORIES.firstOrNull { it.equals(raw.trim(), ignoreCase = true) }
            ?: "Knowledge"
    }

    fun tokenize(text: String): Set<String> =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }
            .toSet()

    fun expandWithSynonyms(tokens: Set<String>): Set<String> {
        if (tokens.isEmpty()) return emptySet()
        val expanded = tokens.toMutableSet()
        synonymClusters.forEach { cluster ->
            if (tokens.any { it in cluster }) {
                expanded.addAll(cluster)
            }
        }
        return expanded
    }

    fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.intersect(b).size.toDouble()
        val union = a.union(b).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }

    suspend fun saveMemoryChecked(
        memoryDao: MemoryDao,
        category: String,
        keyLabel: String,
        value: String,
        priority: Int = 1,
        ttlMillis: Long? = null
    ): MemorySaveOutcome = withContext(Dispatchers.IO) {
        val cleanKey = keyLabel.trim()
        val cleanVal = value.trim()
        if (cleanKey.isEmpty() || cleanVal.isEmpty()) {
            return@withContext MemorySaveOutcome.RejectedSensitive("Memory key and value cannot be empty.")
        }
        if (UltronSecretSanitizer.containsSensitiveSecret("$cleanKey $cleanVal")) {
            return@withContext MemorySaveOutcome.RejectedSensitive(
                "Blocked saving potential password, OTP, private key, or raw API token in memory. Store credentials in the KeyStore Vault instead."
            )
        }

        val now = System.currentTimeMillis()
        memoryDao.deleteExpired(now)
        val normalizedCat = normalizeCategory(category)
        val clampedPriority = priority.coerceIn(0, 3)
        val expiresAt = ttlMillis?.takeIf { it > 0L }?.let { now + it }

        val existing = memoryDao.getAllSnapshot()
        val candidateTokens = tokenize("$cleanKey $cleanVal")

        val duplicate = existing.firstOrNull { item ->
            val sameKey = item.keyLabel.trim().equals(cleanKey, ignoreCase = true) &&
                normalizeCategory(item.category) == normalizedCat
            if (sameKey) {
                true
            } else {
                val itemTokens = tokenize("${item.keyLabel} ${item.value}")
                jaccardSimilarity(candidateTokens, itemTokens) >= 0.72
            }
        }

        if (duplicate != null) {
            val mergedValue = if (duplicate.value.equals(cleanVal, ignoreCase = true) ||
                duplicate.value.contains(cleanVal, ignoreCase = true)
            ) {
                duplicate.value
            } else if (cleanVal.contains(duplicate.value, ignoreCase = true)) {
                cleanVal
            } else {
                cleanVal
            }
            val updated = duplicate.copy(
                category = normalizedCat,
                keyLabel = if (cleanKey.length >= duplicate.keyLabel.length) cleanKey else duplicate.keyLabel,
                value = mergedValue,
                priority = max(duplicate.priority, clampedPriority),
                expiresAt = expiresAt ?: duplicate.expiresAt,
                updatedAt = now,
                lastAccessedAt = now
            )
            memoryDao.update(updated)
            MemorySaveOutcome.MergedDuplicate(updated)
        } else {
            val entity = MemoryEntity(
                category = normalizedCat,
                keyLabel = cleanKey,
                value = cleanVal,
                updatedAt = now,
                priority = clampedPriority,
                expiresAt = expiresAt,
                accessCount = 0,
                lastAccessedAt = now
            )
            val newId = memoryDao.insert(entity)
            MemorySaveOutcome.Inserted(entity.copy(id = newId))
        }
    }

    suspend fun searchSemantic(
        memoryDao: MemoryDao,
        query: String,
        limit: Int = 8,
        touchHits: Boolean = true
    ): List<RankedMemoryResult> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        memoryDao.deleteExpired(now)
        val all = memoryDao.getAllSnapshot().filter { it.expiresAt == null || it.expiresAt > now }
        if (all.isEmpty()) return@withContext emptyList()

        val rawTokens = tokenize(query)
        val expandedTokens = expandWithSynonyms(rawTokens)
        val lowerQuery = query.trim().lowercase()

        val scored = all.mapNotNull { mem ->
            val memText = "${mem.category} ${mem.keyLabel} ${mem.value}".lowercase()
            val memTokens = tokenize(memText)
            val memExpanded = expandWithSynonyms(memTokens)

            val directHits = rawTokens.count { it in memTokens }
            val semanticHits = expandedTokens.count { it in memExpanded }
            val phraseHit = if (lowerQuery.length >= 3 && memText.contains(lowerQuery)) 1 else 0

            if (rawTokens.isNotEmpty() && directHits == 0 && semanticHits == 0 && phraseHit == 0) {
                return@mapNotNull null
            }

            val tokenScore = if (rawTokens.isEmpty()) 0.5
            else (directHits * 2.4 + semanticHits * 0.85 + phraseHit * 3.0) / max(1, rawTokens.size)

            val priorityBoost = mem.priority * 0.45
            val ageDays = ((now - mem.updatedAt).coerceAtLeast(0L) / 86_400_000.0)
            val recencyBoost = 0.6 / (1.0 + ageDays / 14.0)
            val frequencyBoost = min(0.8, ln(1.0 + mem.accessCount) * 0.25)

            val total = tokenScore + priorityBoost + recencyBoost + frequencyBoost
            val reason = buildString {
                if (phraseHit > 0) append("exact phrase")
                else if (directHits > 0) append("$directHits keyword match")
                else append("semantic concept match")
                if (mem.priority >= 2) append(" · high priority")
            }
            RankedMemoryResult(mem, total, reason)
        }.sortedByDescending { it.score }.take(limit)

        if (touchHits) {
            scored.forEach { hit ->
                runCatching { memoryDao.recordAccess(hit.entity.id, now) }
            }
        }
        scored
    }

    suspend fun pruneAndConsolidate(memoryDao: MemoryDao): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val expiredDeleted = memoryDao.deleteExpired(now)
        val snapshot = memoryDao.getAllSnapshot()
        var mergedCount = 0
        val kept = mutableListOf<MemoryEntity>()

        for (item in snapshot) {
            val itemTokens = tokenize("${item.keyLabel} ${item.value}")
            val match = kept.firstOrNull { prev ->
                (prev.keyLabel.equals(item.keyLabel, ignoreCase = true) &&
                    normalizeCategory(prev.category) == normalizeCategory(item.category)) ||
                    jaccardSimilarity(itemTokens, tokenize("${prev.keyLabel} ${prev.value}")) >= 0.80
            }
            if (match != null) {
                val merged = match.copy(
                    priority = max(match.priority, item.priority),
                    accessCount = match.accessCount + item.accessCount,
                    updatedAt = max(match.updatedAt, item.updatedAt)
                )
                memoryDao.update(merged)
                memoryDao.delete(item)
                mergedCount++
            } else {
                kept += item
            }
        }
        expiredDeleted to mergedCount
    }

    fun exportToJson(memories: List<MemoryEntity>): String {
        val arr = JSONArray()
        memories.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("category", m.category)
                    put("keyLabel", m.keyLabel)
                    put("value", m.value)
                    put("priority", m.priority)
                    put("expiresAt", m.expiresAt ?: JSONObject.NULL)
                    put("updatedAt", m.updatedAt)
                }
            )
        }
        return JSONObject().apply {
            put("schema", "ultron_memory_v5")
            put("exportedAt", System.currentTimeMillis())
            put("count", memories.size)
            put("memories", arr)
        }.toString(2)
    }
}
