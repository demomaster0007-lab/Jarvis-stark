package com.example.engine

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class FactCheckResult(
    val claim: String,
    val verdict: String, // "TRUE" | "FALSE" | "UNCLEAR"
    val reason: String,
    val sources: List<WebSearchResultItem>
)

object FactCheckCardCodec {
    private const val PREFIX = "[[FACT_CHECK_CARD]]"

    fun encode(result: FactCheckResult): String {
        val arr = JSONArray().apply {
            result.sources.take(3).forEach { s ->
                put(JSONObject().put("title", s.title).put("url", s.url).put("snippet", s.snippet))
            }
        }
        return PREFIX + JSONObject()
            .put("claim", result.claim)
            .put("verdict", result.verdict)
            .put("reason", result.reason)
            .put("sources", arr)
            .toString()
    }

    fun decode(content: String): FactCheckResult? {
        if (!content.startsWith(PREFIX)) return null
        return runCatching {
            val o = JSONObject(content.removePrefix(PREFIX))
            val arr = o.optJSONArray("sources") ?: JSONArray()
            val sources = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val title = item.optString("title").trim()
                    val url = item.optString("url").trim()
                    if (title.isNotBlank() && url.isNotBlank()) {
                        add(WebSearchResultItem(title, url, item.optString("snippet").trim()))
                    }
                }
            }
            FactCheckResult(
                claim = o.optString("claim"),
                verdict = o.optString("verdict", "UNCLEAR").uppercase(Locale.US),
                reason = o.optString("reason"),
                sources = sources
            )
        }.getOrNull()
    }
}

object UltronFactCheckEngine {

    fun parseVerdictOutput(claim: String, rawAi: String, sources: List<WebSearchResultItem>): FactCheckResult {
        val upper = rawAi.uppercase(Locale.US)
        val verdictLine = rawAi.lines().firstOrNull { it.trim().startsWith("VERDICT:", ignoreCase = true) }.orEmpty()
        val verdict = when {
            "FALSE" in verdictLine.uppercase(Locale.US) -> "FALSE"
            "TRUE" in verdictLine.uppercase(Locale.US) -> "TRUE"
            "UNCLEAR" in verdictLine.uppercase(Locale.US) -> "UNCLEAR"
            Regex("\\bFALSE\\b").containsMatchIn(upper.take(80)) -> "FALSE"
            Regex("\\bTRUE\\b").containsMatchIn(upper.take(80)) -> "TRUE"
            else -> "UNCLEAR"
        }
        val reason = rawAi.lines()
            .firstOrNull { it.trim().startsWith("REASON:", ignoreCase = true) }
            ?.substringAfter(":", "")
            ?.trim()
            .orEmpty()
            .ifBlank { rawAi.trim().take(300) }
        return FactCheckResult(claim = claim, verdict = verdict, reason = reason, sources = sources.take(3))
    }

    suspend fun verifyClaim(
        claim: String,
        webIntel: LiveWebIntelligence,
        judge: suspend (claim: String, sources: List<WebSearchResultItem>) -> FactCheckResult
    ): Result<FactCheckResult> = runCatching {
        val clean = claim.trim()
        require(clean.isNotBlank()) { "Claim cannot be empty." }
        val sources = mutableListOf<WebSearchResultItem>()
        webIntel.searchDuckDuckGoHtml(clean, maxResults = 3).getOrNull()?.let { sources.addAll(it) }
        if (sources.size < 3) {
            webIntel.searchWikipedia(clean.take(60)).getOrNull()?.let { wiki ->
                sources.add(WebSearchResultItem("Wikipedia: ${wiki.title}", wiki.url, wiki.summary.take(280)))
            }
        }
        if (sources.isEmpty()) error("No verification sources found for '$clean'.")
        judge(clean, sources.take(3))
    }
}
