package com.example.engine

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DevFileEntry(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val content: String
)

data class DevSnapshot(
    val snapshotName: String,
    val timestamp: Long
)

data class DevSearchMatch(
    val fileName: String,
    val lineNumber: Int,
    val lineText: String
)

data class ApiProbeResult(
    val statusCode: Int,
    val durationMs: Long,
    val headersSummary: String,
    val body: String
)

enum class SyntaxTokenKind { NORMAL, KEYWORD, STRING, COMMENT, NUMBER }
data class SyntaxToken(val text: String, val kind: SyntaxTokenKind)

class DeveloperWorkspaceEngine(private val context: Context) {

    private val projectsRoot: File by lazy {
        File(context.filesDir, "ultron_projects").apply { mkdirs() }
    }

    private val snapshotsRoot: File by lazy {
        File(context.filesDir, "ultron_project_snapshots").apply { mkdirs() }
    }

    init {
        ensureStarterFiles()
    }

    private fun ensureStarterFiles() {
        val existing = projectsRoot.listFiles()
        if (existing == null || existing.isEmpty()) {
            File(projectsRoot, "UltronSample.kt").writeText(
                """
                package com.example.sample

                // Ask ULTRON Coding Agent to explain, refactor, or generate functions here.
                fun calculateLatencyScore(latencyMs: Long, errors: Int): Int {
                    val base = (100 - (latencyMs / 40)).toInt().coerceIn(0, 100)
                    return (base - errors * 10).coerceAtLeast(0)
                }
                """.trimIndent()
            )
            File(projectsRoot, "build_notes.md").writeText(
                "# ULTRON Developer Workspace\n\n- Local project scratchpad in app-private storage.\n- Supports version snapshots & rollback before AI code edits.\n"
            )
        }
    }

    fun listFiles(): List<DevFileEntry> {
        return projectsRoot.listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.name.lowercase() }
            ?.map { f ->
                DevFileEntry(
                    name = f.name,
                    sizeBytes = f.length(),
                    lastModified = f.lastModified(),
                    content = runCatching { f.readText() }.getOrDefault("")
                )
            } ?: emptyList()
    }

    fun saveFile(name: String, content: String, createSnapshot: Boolean = true): Result<DevFileEntry> = runCatching {
        val clean = FileManagerEngine.sanitizeFilename(name).ifBlank { error("Invalid filename.") }
        val file = File(projectsRoot, clean)
        if (file.exists() && createSnapshot) {
            createSnapshotFor(clean, file.readText())
        }
        file.writeText(content)
        DevFileEntry(clean, file.length(), file.lastModified(), content)
    }

    fun deleteFile(name: String): Boolean {
        val clean = FileManagerEngine.sanitizeFilename(name)
        return File(projectsRoot, clean).delete()
    }

    fun createSnapshotFor(fileName: String, content: String) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val snapFile = File(snapshotsRoot, "${fileName}__${stamp}.bak")
        snapFile.writeText(content)
    }

    fun listSnapshotsFor(fileName: String): List<DevSnapshot> {
        val prefix = "${FileManagerEngine.sanitizeFilename(fileName)}__"
        return snapshotsRoot.listFiles()
            ?.filter { it.isFile && it.name.startsWith(prefix) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { DevSnapshot(it.name, it.lastModified()) }
            ?: emptyList()
    }

    fun restoreSnapshot(fileName: String, snapshotName: String): Result<DevFileEntry> = runCatching {
        val snap = File(snapshotsRoot, snapshotName)
        require(snap.exists()) { "Snapshot not found." }
        val content = snap.readText()
        saveFile(fileName, content, createSnapshot = false).getOrThrow()
    }

    fun analyzeProjectStructure(): String {
        val files = listFiles()
        val totalLines = files.sumOf { it.content.lines().size }
        return buildString {
            appendLine("WORKSPACE: ${projectsRoot.name} (${files.size} files, $totalLines lines)")
            files.forEach { f ->
                appendLine("- ${f.name} (${f.content.lines().size} lines, ${f.sizeBytes} bytes)")
            }
        }
    }

    fun searchAcrossFiles(query: String): List<DevSearchMatch> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val out = mutableListOf<DevSearchMatch>()
        listFiles().forEach { entry ->
            entry.content.lines().forEachIndexed { idx, line ->
                if (line.contains(q, ignoreCase = true)) {
                    out.add(DevSearchMatch(entry.name, idx + 1, line.trim()))
                }
            }
        }
        return out
    }

    suspend fun testHttpEndpoint(
        method: String,
        url: String,
        jsonBody: String = ""
    ): Result<ApiProbeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = url.trim()
            require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) {
                "URL must start with https:// or http://"
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
            val builder = Request.Builder().url(cleanUrl)
            val upperMethod = method.uppercase(Locale.US)
            if (upperMethod == "POST" || upperMethod == "PUT") {
                val media = "application/json; charset=utf-8".toMediaTypeOrNull()
                builder.method(upperMethod, jsonBody.toRequestBody(media))
            } else {
                builder.get()
            }
            val started = System.currentTimeMillis()
            client.newCall(builder.build()).execute().use { res ->
                val dur = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                val body = res.body?.string().orEmpty().take(8000)
                val headersSummary = res.headers.names().take(6).joinToString(" • ") { name ->
                    "$name: ${res.header(name)}"
                }
                ApiProbeResult(
                    statusCode = res.code,
                    durationMs = dur,
                    headersSummary = headersSummary,
                    body = formatJson(body).getOrDefault(body)
                )
            }
        }
    }

    companion object {
        private val KOTLIN_KEYWORDS = setOf(
            "fun", "val", "var", "class", "object", "interface", "data", "sealed",
            "enum", "return", "if", "else", "when", "for", "while", "suspend",
            "package", "import", "private", "public", "override", "true", "false", "null"
        )

        fun formatJson(raw: String): Result<String> = runCatching {
            val t = raw.trim()
            when {
                t.startsWith("{") -> JSONObject(t).toString(2)
                t.startsWith("[") -> JSONArray(t).toString(2)
                else -> error("Input is not a valid JSON object or array.")
            }
        }

        fun tokenizeSyntaxLine(line: String, isJson: Boolean = false): List<SyntaxToken> {
            val trimmed = line.trimStart()
            if (!isJson && (trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("*"))) {
                return listOf(SyntaxToken(line, SyntaxTokenKind.COMMENT))
            }
            val rx = Regex("\"[^\"]*\"|\\b\\d+(?:\\.\\d+)?\\b|\\b[A-Za-z_][A-Za-z0-9_]*\\b|[^A-Za-z0-9_\"\\d]+|.")
            val out = mutableListOf<SyntaxToken>()
            rx.findAll(line).forEach { match ->
                val tok = match.value
                val kind = when {
                    tok.startsWith("\"") -> SyntaxTokenKind.STRING
                    tok.firstOrNull()?.isDigit() == true -> SyntaxTokenKind.NUMBER
                    !isJson && tok in KOTLIN_KEYWORDS -> SyntaxTokenKind.KEYWORD
                    isJson && tok in setOf("true", "false", "null") -> SyntaxTokenKind.KEYWORD
                    else -> SyntaxTokenKind.NORMAL
                }
                out.add(SyntaxToken(tok, kind))
            }
            return out
        }
    }
}
