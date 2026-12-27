package com.example.engine

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
}
