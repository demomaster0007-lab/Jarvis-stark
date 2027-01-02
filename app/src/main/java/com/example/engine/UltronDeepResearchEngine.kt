package com.example.engine

import org.json.JSONArray
import org.json.JSONObject

data class DeepResearchReport(
    val topic: String,
    val subQuestions: List<String>,
    val summary: String,
    val keyPoints: List<String>,
    val sources: List<WebSearchResultItem>
) {
    fun toPlainText(): String = buildString {
        appendLine("DEEP RESEARCH: $topic")
        appendLine()
        appendLine("Summary:")
        appendLine(summary)
        appendLine()
        appendLine("Key Points:")
        keyPoints.take(5).forEachIndexed { idx, p -> appendLine("${idx + 1}. $p") }
        appendLine()
        if (subQuestions.isNotEmpty()) {
            appendLine("Sub-questions explored:")
            subQuestions.forEachIndexed { idx, q -> appendLine("${idx + 1}. $q") }
            appendLine()
        }
        appendLine("Sources:")
        sources.forEachIndexed { idx, s -> appendLine("${idx + 1}. ${s.title} — ${s.url}") }
    }.trim()
}

object DeepResearchCardCodec {
    private const val PREFIX = "[[DEEP_RESEARCH_CARD]]"

    fun encode(report: DeepResearchReport): String {
        val qArr = JSONArray().apply { report.subQuestions.take(3).forEach { put(it) } }
        val pArr = JSONArray().apply { report.keyPoints.take(5).forEach { put(it) } }
        val sArr = JSONArray().apply {
            report.sources.take(10).forEach { s ->
                put(JSONObject().put("title", s.title).put("url", s.url).put("snippet", s.snippet))
            }
        }
        return PREFIX + JSONObject()
            .put("topic", report.topic)
            .put("subQuestions", qArr)
            .put("summary", report.summary)
            .put("keyPoints", pArr)
            .put("sources", sArr)
            .toString()
    }

    fun isEncoded(content: String): Boolean = content.startsWith(PREFIX)

    fun decode(content: String): DeepResearchReport? {
        if (!content.startsWith(PREFIX)) return null
        return runCatching {
            val obj = JSONObject(content.removePrefix(PREFIX))
            val topic = obj.optString("topic").trim()
            if (topic.isBlank()) return null
            val summary = obj.optString("summary").trim()
            val qArr = obj.optJSONArray("subQuestions") ?: JSONArray()
            val questions = (0 until qArr.length()).mapNotNull { qArr.optString(it).trim().takeIf(String::isNotEmpty) }
            val pArr = obj.optJSONArray("keyPoints") ?: JSONArray()
            val points = (0 until pArr.length()).mapNotNull { pArr.optString(it).trim().takeIf(String::isNotEmpty) }
            val sArr = obj.optJSONArray("sources") ?: JSONArray()
            val sources = buildList {
                for (i in 0 until sArr.length()) {
                    val o = sArr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    val url = o.optString("url").trim()
                    if (title.isNotBlank() && url.isNotBlank()) {
                        add(WebSearchResultItem(title, url, o.optString("snippet").trim()))
                    }
                }
            }
            DeepResearchReport(topic, questions, summary, points, sources)
        }.getOrNull()
    }
}

object UltronDeepResearchEngine {

    fun buildFallbackSubQuestions(topic: String): List<String> {
        val clean = topic.trim()
        return listOf(
            "What is $clean and how does it work?",
            "Latest developments and key facts about $clean",
            "Benefits, risks, and real-world impact of $clean"
        )
    }

    suspend fun runResearch(
        topic: String,
        webIntel: LiveWebIntelligence,
        subQuestionsGenerator: suspend (String) -> List<String>,
        synthesizer: suspend (topic: String, subQuestions: List<String>, evidence: String, sources: List<WebSearchResultItem>) -> DeepResearchReport
    ): Result<DeepResearchReport> = runCatching {
        val cleanTopic = topic.trim()
        require(cleanTopic.isNotBlank()) { "Research topic cannot be empty." }

        val questions = runCatching { subQuestionsGenerator(cleanTopic) }
            .getOrDefault(emptyList())
            .filter { it.isNotBlank() }
            .take(3)
            .ifEmpty { buildFallbackSubQuestions(cleanTopic) }

        val collectedSources = linkedMapOf<String, WebSearchResultItem>()
        val evidenceBuilder = StringBuilder()

        for (q in questions) {
            evidenceBuilder.appendLine("### Question: $q")
            val ddg = webIntel.searchDuckDuckGoHtml(q, maxResults = 3).getOrDefault(emptyList())
            ddg.forEach { item ->
                collectedSources.putIfAbsent(item.url, item)
                evidenceBuilder.appendLine("- [${item.title}] ${item.snippet}")
            }
            val wiki = webIntel.searchWikipedia(cleanTopic).getOrNull()
                ?: webIntel.searchWikipedia(q.take(60)).getOrNull()
            if (wiki != null) {
                val wikiItem = WebSearchResultItem(
                    title = "Wikipedia: ${wiki.title}",
                    url = wiki.url,
                    snippet = wiki.summary.take(360)
                )
                collectedSources.putIfAbsent(wikiItem.url, wikiItem)
                evidenceBuilder.appendLine("- [Wikipedia] ${wiki.summary.take(400)}")
            }
        }

        // Read up to 2 top web pages for richer grounding
        val topPages = collectedSources.values
            .filter { !it.url.contains("wikipedia.org", ignoreCase = true) }
            .take(2)
        for (page in topPages) {
            val text = webIntel.fetchWebsitePlainText(page.url).getOrNull().orEmpty()
            if (text.isNotBlank()) {
                evidenceBuilder.appendLine("Page excerpt (${page.title}): ${text.take(1100)}")
            }
        }

        val sources = collectedSources.values.take(8).toList()
        if (sources.isEmpty()) {
            error("No web or Wikipedia sources found for '$cleanTopic'.")
        }

        synthesizer(cleanTopic, questions, evidenceBuilder.toString().take(9000), sources)
    }

    fun buildOfflineReport(
        topic: String,
        subQuestions: List<String>,
        sources: List<WebSearchResultItem>
    ): DeepResearchReport {
        val summary = sources.take(2).joinToString(" ") {
            it.snippet.ifBlank { it.title }
        }.take(450).ifBlank { "Research gathered ${sources.size} source(s) for $topic." }
        val keyPoints = sources.take(5).map { s ->
            "${s.title}: ${s.snippet.ifBlank { s.url }}".take(160)
        }
        return DeepResearchReport(
            topic = topic,
            subQuestions = subQuestions,
            summary = summary,
            keyPoints = keyPoints,
            sources = sources
        )
    }
}
