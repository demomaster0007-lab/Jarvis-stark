package com.example.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

enum class FileSortMode(val label: String) {
    DATE_DESC("Newest"),
    NAME_ASC("Name"),
    SIZE_DESC("Largest"),
    TYPE_ASC("Type")
}

data class ManagedFileItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val uriString: String,
    val isInVault: Boolean,
    val sha256: String = ""
) {
    val category: String
        get() = when {
            mimeType.startsWith("image/") || name.endsWith(".png", true) || name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) || name.endsWith(".webp", true) -> "IMAGE"
            mimeType == "application/pdf" || name.endsWith(".pdf", true) -> "PDF"
            mimeType.startsWith("video/") || name.endsWith(".mp4", true) || name.endsWith(".mkv", true) -> "VIDEO"
            mimeType.startsWith("audio/") || name.endsWith(".mp3", true) || name.endsWith(".wav", true) -> "AUDIO"
            mimeType.startsWith("text/") || name.endsWith(".kt", true) || name.endsWith(".txt", true) || name.endsWith(".md", true) || name.endsWith(".json", true) || name.endsWith(".xml", true) -> "TEXT"
            else -> "DOCUMENT"
        }
}

data class DuplicateFileGroup(
    val sha256: String,
    val sizeBytes: Long,
    val items: List<ManagedFileItem>
)

data class StorageCategoryStat(
    val category: String,
    val count: Int,
    val totalBytes: Long
)

data class PdfPreviewData(
    val pageCount: Int,
    val currentPageIndex: Int,
    val pageBitmap: Bitmap
)

class FileManagerEngine(private val context: Context) {

    val vaultDir: File by lazy {
        File(context.filesDir, "ultron_vault").apply { mkdirs() }
    }

    fun listVaultFiles(): List<ManagedFileItem> {
        val files = vaultDir.listFiles()?.filter { it.isFile } ?: return emptyList()
        return files.map { f ->
            ManagedFileItem(
                id = "vault:${f.name}",
                name = f.name,
                mimeType = guessMimeType(f.name),
                sizeBytes = f.length(),
                lastModified = f.lastModified(),
                uriString = Uri.fromFile(f).toString(),
                isInVault = true
            )
        }
    }

    suspend fun importUriToVault(sourceUri: Uri): Result<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val rawName = resolveDisplayName(sourceUri).ifBlank { "imported_${System.currentTimeMillis()}" }
            val safeName = sanitizeFilename(rawName)
            var dest = File(vaultDir, safeName)
            if (dest.exists()) {
                val base = dest.nameWithoutExtension
                val ext = dest.extension
                val suffix = System.currentTimeMillis() % 10000
                dest = File(vaultDir, if (ext.isNotBlank()) "${base}_$suffix.$ext" else "${base}_$suffix")
            }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to read selected file.")

            ManagedFileItem(
                id = "vault:${dest.name}",
                name = dest.name,
                mimeType = guessMimeType(dest.name),
                sizeBytes = dest.length(),
                lastModified = dest.lastModified(),
                uriString = Uri.fromFile(dest).toString(),
                isInVault = true
            )
        }
    }

    suspend fun listSafTreeFiles(treeUri: Uri): List<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val out = mutableListOf<ManagedFileItem>()
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (cursor.moveToNext() && out.size < 250) {
                    val cId = cursor.getString(idIdx) ?: continue
                    val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    val name = cursor.getString(nameIdx) ?: cId
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cId)
                    out.add(
                        ManagedFileItem(
                            id = "saf:$cId",
                            name = name,
                            mimeType = mime,
                            sizeBytes = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L,
                            lastModified = if (modIdx >= 0) cursor.getLong(modIdx) else 0L,
                            uriString = docUri.toString(),
                            isInVault = false
                        )
                    )
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    fun renameVaultFile(item: ManagedFileItem, newName: String): Result<ManagedFileItem> = renameManagedFile(item, newName)

    fun renameManagedFile(item: ManagedFileItem, newName: String): Result<ManagedFileItem> = runCatching {
        val rawClean = sanitizeFilename(newName)
        require(rawClean.isNotBlank()) { "Filename cannot be empty." }
        val originalExt = item.name.substringAfterLast('.', "")
        val clean = if (originalExt.isNotBlank() && !rawClean.contains('.')) {
            "$rawClean.$originalExt"
        } else rawClean

        if (item.isInVault) {
            val src = File(Uri.parse(item.uriString).path ?: error("Invalid Vault path"))
            val dst = File(vaultDir, clean)
            require(!dst.exists()) { "A file named '$clean' already exists." }
            check(src.renameTo(dst)) { "Vault rename failed." }
            item.copy(
                id = "vault:${dst.name}",
                name = dst.name,
                mimeType = guessMimeType(dst.name),
                uriString = Uri.fromFile(dst).toString(),
                lastModified = dst.lastModified()
            )
        } else {
            val srcUri = Uri.parse(item.uriString)
            val renamedUri = DocumentsContract.renameDocument(context.contentResolver, srcUri, clean)
                ?: error("SAF provider refused rename for '${item.name}'.")
            item.copy(
                id = "saf:${renamedUri.lastPathSegment ?: clean}",
                name = clean,
                mimeType = guessMimeType(clean),
                uriString = renamedUri.toString(),
                lastModified = System.currentTimeMillis()
            )
        }
    }

    suspend fun moveManagedFileToVault(item: ManagedFileItem): Result<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            if (item.isInVault) return@runCatching item
            val imported = importUriToVault(Uri.parse(item.uriString)).getOrThrow()
            val deletedSource = deleteFile(item)
            check(deletedSource) { "Copied to Vault as ${imported.name}, but source file could not be removed." }
            imported
        }
    }

    fun duplicateVaultFile(item: ManagedFileItem, copyName: String): Result<ManagedFileItem> = runCatching {
        val srcUri = Uri.parse(item.uriString)
        val clean = sanitizeFilename(copyName.ifBlank { "copy_${item.name}" })
        val dst = File(vaultDir, clean)
        openStreamForItem(srcUri, item.isInVault)?.use { input ->
            dst.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Cannot read source file.")
        ManagedFileItem(
            id = "vault:${dst.name}",
            name = dst.name,
            mimeType = guessMimeType(dst.name),
            sizeBytes = dst.length(),
            lastModified = dst.lastModified(),
            uriString = Uri.fromFile(dst).toString(),
            isInVault = true
        )
    }

    fun deleteFile(item: ManagedFileItem): Boolean {
        return runCatching {
            val uri = Uri.parse(item.uriString)
            if (item.isInVault) {
                File(uri.path ?: return false).delete()
            } else {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }.getOrDefault(false)
    }

    fun shareFile(item: ManagedFileItem): Boolean {
        return runCatching {
            val rawUri = Uri.parse(item.uriString)
            val shareUri = if (item.isInVault) {
                val file = File(rawUri.path ?: return false)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } else {
                rawUri
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${item.name}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    suspend fun findDuplicates(items: List<ManagedFileItem>): List<DuplicateFileGroup> = withContext(Dispatchers.IO) {
        val candidates = items.filter { it.sizeBytes > 0L }.groupBy { it.sizeBytes }.filter { it.value.size > 1 }
        val hashed = mutableListOf<ManagedFileItem>()
        candidates.values.flatten().forEach { item ->
            val hash = computeSha256(item)
            if (hash.isNotBlank()) hashed.add(item.copy(sha256 = hash))
        }
        hashed.groupBy { it.sha256 }
            .filter { it.value.size > 1 }
            .map { (hash, group) -> DuplicateFileGroup(hash, group.first().sizeBytes, group) }
    }

    fun readTextPreview(item: ManagedFileItem, maxChars: Int = 12_000): String {
        return runCatching {
            val uri = Uri.parse(item.uriString)
            openStreamForItem(uri, item.isInVault)?.bufferedReader()?.use { reader ->
                val buf = CharArray(maxChars)
                val count = reader.read(buf)
                if (count > 0) String(buf, 0, count) else ""
            }.orEmpty()
        }.getOrDefault("Unable to read text preview.")
    }

    fun decodeImagePreview(item: ManagedFileItem): Bitmap? {
        return runCatching {
            val uri = Uri.parse(item.uriString)
            openStreamForItem(uri, item.isInVault)?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    fun renderPdfPage(item: ManagedFileItem, pageIndex: Int = 0): Result<PdfPreviewData> = runCatching {
        val uri = Uri.parse(item.uriString)
        val pfd: ParcelFileDescriptor = if (item.isInVault) {
            ParcelFileDescriptor.open(File(uri.path ?: error("Invalid file path")), ParcelFileDescriptor.MODE_READ_ONLY)
        } else {
            context.contentResolver.openFileDescriptor(uri, "r") ?: error("Unable to open PDF descriptor.")
        }
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                require(renderer.pageCount > 0) { "PDF has 0 pages." }
                val idx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(idx).use { page ->
                    val width = (page.width * 1.5f).toInt().coerceIn(480, 1200)
                    val height = (page.height * (width.toFloat() / page.width.coerceAtLeast(1))).toInt().coerceIn(480, 1600)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    canvas.drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    PdfPreviewData(
                        pageCount = renderer.pageCount,
                        currentPageIndex = idx,
                        pageBitmap = bmp
                    )
                }
            }
        }
    }

    private fun computeSha256(item: ManagedFileItem): String {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val uri = Uri.parse(item.uriString)
            openStreamForItem(uri, item.isInVault)?.use { input ->
                val buf = ByteArray(8192)
                var read = input.read(buf)
                while (read != -1) {
                    digest.update(buf, 0, read)
                    read = input.read(buf)
                }
            } ?: return ""
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }

    private fun openStreamForItem(uri: Uri, isInVault: Boolean): InputStream? {
        return if (isInVault) {
            File(uri.path ?: return null).takeIf { it.exists() }?.inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) return c.getString(0).orEmpty()
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/').orEmpty()
    }

    companion object {
        fun sanitizeFilename(name: String): String {
            return name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        }

        fun guessMimeType(fileName: String): String {
            val lower = fileName.lowercase()
            return when {
                lower.endsWith(".pdf") -> "application/pdf"
                lower.endsWith(".png") -> "image/png"
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
                lower.endsWith(".webp") -> "image/webp"
                lower.endsWith(".mp4") || lower.endsWith(".mkv") -> "video/mp4"
                lower.endsWith(".mp3") || lower.endsWith(".wav") -> "audio/mpeg"
                lower.endsWith(".json") -> "application/json"
                lower.endsWith(".kt") || lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".xml") -> "text/plain"
                else -> "application/octet-stream"
            }
        }

        fun sortAndFilterFiles(
            items: List<ManagedFileItem>,
            naturalQuery: String,
            sortMode: FileSortMode
        ): List<ManagedFileItem> {
            val filtered = if (naturalQuery.isBlank()) {
                items
            } else {
                val q = naturalQuery.lowercase().trim()
                val wantPdf = "pdf" in q
                val wantImage = "image" in q || "photo" in q || "pic" in q || "screenshot" in q
                val wantVideo = "video" in q || "movie" in q
                val wantText = "text" in q || "code" in q || "note" in q || "doc" in q
                val wantLarge = "large" in q || "big" in q
                val tokens = q.split(Regex("\\s+")).filter {
                    it.length >= 2 && it !in setOf("find", "show", "all", "my", "files", "file", "with", "the", "large", "big", "pdf", "image", "images", "video", "videos")
                }

                items.filter { item ->
                    val typeMatch = when {
                        wantPdf -> item.category == "PDF"
                        wantImage -> item.category == "IMAGE"
                        wantVideo -> item.category == "VIDEO"
                        wantText -> item.category == "TEXT" || item.category == "DOCUMENT"
                        else -> true
                    }
                    val sizeMatch = if (wantLarge) item.sizeBytes >= 512_000L else true
                    val textMatch = if (tokens.isEmpty()) true else tokens.any { tok ->
                        item.name.lowercase().contains(tok) || item.category.lowercase().contains(tok)
                    }
                    typeMatch && sizeMatch && textMatch
                }
            }

            return when (sortMode) {
                FileSortMode.DATE_DESC -> filtered.sortedByDescending { it.lastModified }
                FileSortMode.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
                FileSortMode.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
                FileSortMode.TYPE_ASC -> filtered.sortedBy { it.category + it.name.lowercase() }
            }
        }

        fun computeCategoryStats(items: List<ManagedFileItem>): List<StorageCategoryStat> {
            return items.groupBy { it.category }
                .map { (cat, list) ->
                    StorageCategoryStat(category = cat, count = list.size, totalBytes = list.sumOf { it.sizeBytes })
                }
                .sortedByDescending { it.totalBytes }
        }

        fun findNewestMatchingFile(
            items: List<ManagedFileItem>,
            query: String,
            preferredCategory: String? = null
        ): ManagedFileItem? {
            if (items.isEmpty()) return null
            val stopWords = setOf(
                "find", "my", "the", "latest", "newest", "recent", "downloaded", "download",
                "file", "video", "clip", "movie", "audio", "song", "music", "track", "recording",
                "photo", "image", "pdf", "rename", "it", "and", "play", "open", "to", "as",
                "please", "ultron"
            )
            val tokens = query.lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 2 && it !in stopWords }

            val wantCat = preferredCategory ?: when {
                "video" in query.lowercase() || "clip" in query.lowercase() || "movie" in query.lowercase() -> "VIDEO"
                "audio" in query.lowercase() || "song" in query.lowercase() || "music" in query.lowercase() -> "AUDIO"
                "pdf" in query.lowercase() -> "PDF"
                "image" in query.lowercase() || "photo" in query.lowercase() -> "IMAGE"
                else -> null
            }

            val pool = if (wantCat != null) {
                items.filter { it.category == wantCat }.ifEmpty { items }
            } else items

            val candidatePool = if (tokens.isNotEmpty()) {
                pool.filter { item ->
                    val nameLower = item.name.lowercase()
                    tokens.any { tok -> tok in nameLower }
                }.ifEmpty { return null }
            } else pool

            return candidatePool.sortedWith(
                compareByDescending<ManagedFileItem> { item ->
                    val nameLower = item.name.lowercase()
                    tokens.count { tok -> tok in nameLower } * 10 +
                        (if (wantCat != null && item.category == wantCat) 5 else 0) +
                        (if ("download" in query.lowercase() && !item.isInVault) 2 else 0)
                }.thenByDescending { it.lastModified }
            ).firstOrNull()
        }

        fun formatBytes(bytes: Long): String {
            return when {
                bytes >= 1024L * 1024L * 1024L -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
                bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }
}
