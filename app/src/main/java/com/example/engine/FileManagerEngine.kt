package com.example.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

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
    val sha256: String = "",
    val isDirectory: Boolean = false,
    val parentId: String = ""
) {
    val category: String
        get() = when {
            isDirectory || mimeType == DocumentsContract.Document.MIME_TYPE_DIR -> "FOLDER"
            mimeType == "application/zip" || name.endsWith(".zip", true) -> "ZIP"
            mimeType.startsWith("image/") || name.endsWith(".png", true) || name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) || name.endsWith(".webp", true) -> "IMAGE"
            mimeType == "application/pdf" || name.endsWith(".pdf", true) -> "PDF"
            mimeType.startsWith("video/") || name.endsWith(".mp4", true) || name.endsWith(".mkv", true) -> "VIDEO"
            mimeType.startsWith("audio/") || name.endsWith(".mp3", true) || name.endsWith(".wav", true) || name.endsWith(".m4a", true) -> "AUDIO"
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

data class SafRootEntry(
    val uriString: String,
    val label: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class StorageVolumeInfo(
    val label: String,
    val isRemovable: Boolean,
    val isPrimary: Boolean,
    val state: String,
    val availableBytes: Long,
    val totalBytes: Long
)

class FileManagerEngine(private val context: Context) {

    val vaultDir: File by lazy {
        File(context.filesDir, "ultron_vault").apply { mkdirs() }
    }

    fun listVaultFiles(): List<ManagedFileItem> {
        val files = vaultDir.listFiles()?.filter { it.isFile } ?: return emptyList()
        return files.map { f -> fileToManagedItem(f, isDir = false) }
    }

    /** Full Explorer directory listing inside ULTRON Vault (folders + files). */
    fun listVaultDirectory(dir: File = vaultDir): List<ManagedFileItem> {
        val target = resolveSafeVaultChild(dir)
        val entries = target.listFiles() ?: return emptyList()
        return entries.map { f -> fileToManagedItem(f, isDir = f.isDirectory) }
            .sortedWith(compareByDescending<ManagedFileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    private fun fileToManagedItem(f: File, isDir: Boolean): ManagedFileItem = ManagedFileItem(
        id = if (isDir) "vault_dir:${f.absolutePath}" else "vault:${f.name}",
        name = f.name,
        mimeType = if (isDir) DocumentsContract.Document.MIME_TYPE_DIR else guessMimeType(f.name),
        sizeBytes = if (isDir) (f.listFiles()?.size?.toLong() ?: 0L) else f.length(),
        lastModified = f.lastModified(),
        uriString = Uri.fromFile(f).toString(),
        isInVault = true,
        isDirectory = isDir,
        parentId = f.parentFile?.absolutePath.orEmpty()
    )

    private fun resolveSafeVaultChild(candidate: File): File {
        val rootCanonical = vaultDir.canonicalFile
        val targetCanonical = candidate.canonicalFile
        return if (targetCanonical.path.startsWith(rootCanonical.path) && targetCanonical.exists() && targetCanonical.isDirectory) {
            targetCanonical
        } else {
            rootCanonical
        }
    }

    suspend fun importUriToVault(sourceUri: Uri, targetDir: File = vaultDir): Result<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val destFolder = resolveSafeVaultChild(targetDir)
            val rawName = resolveDisplayName(sourceUri).ifBlank { "imported_${System.currentTimeMillis()}" }
            val safeName = sanitizeFilename(rawName)
            var dest = File(destFolder, safeName)
            if (dest.exists()) {
                val base = dest.nameWithoutExtension
                val ext = dest.extension
                val suffix = System.currentTimeMillis() % 10000
                dest = File(destFolder, if (ext.isNotBlank()) "${base}_$suffix.$ext" else "${base}_$suffix")
            }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Unable to read selected file.")
            fileToManagedItem(dest, isDir = false)
        }
    }

    suspend fun listSafTreeFiles(treeUri: Uri): List<ManagedFileItem> =
        listSafDirectory(treeUri, parentDocId = null, includeDirectories = false)

    suspend fun listSafDirectory(
        treeUri: Uri,
        parentDocId: String? = null,
        includeDirectories: Boolean = true
    ): List<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val docId = parentDocId?.takeIf { it.isNotBlank() } ?: DocumentsContract.getTreeDocumentId(treeUri)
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
                while (cursor.moveToNext() && out.size < 350) {
                    val cId = cursor.getString(idIdx) ?: continue
                    val mime = cursor.getString(mimeIdx) ?: "application/octet-stream"
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    if (isDir && !includeDirectories) continue
                    val name = cursor.getString(nameIdx) ?: cId
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cId)
                    out.add(
                        ManagedFileItem(
                            id = "saf:$cId",
                            name = name,
                            mimeType = mime,
                            sizeBytes = if (sizeIdx >= 0 && !isDir) cursor.getLong(sizeIdx) else 0L,
                            lastModified = if (modIdx >= 0) cursor.getLong(modIdx) else 0L,
                            uriString = docUri.toString(),
                            isInVault = false,
                            isDirectory = isDir,
                            parentId = docId
                        )
                    )
                }
            }
            out.sortedWith(compareByDescending<ManagedFileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
        }.getOrDefault(emptyList())
    }

    fun createVaultFolder(name: String, parentDir: File = vaultDir): Result<ManagedFileItem> = runCatching {
        val clean = sanitizeFilename(name)
        require(clean.isNotBlank()) { "Folder name cannot be empty." }
        val parent = resolveSafeVaultChild(parentDir)
        val folder = File(parent, clean)
        require(!folder.exists()) { "Folder '$clean' already exists." }
        check(folder.mkdirs()) { "Failed to create folder '$clean'." }
        fileToManagedItem(folder, isDir = true)
    }

    suspend fun createSafFolder(treeUri: Uri, parentDocId: String?, name: String): Result<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = sanitizeFilename(name)
            require(clean.isNotBlank()) { "Folder name cannot be empty." }
            val docId = parentDocId?.takeIf { it.isNotBlank() } ?: DocumentsContract.getTreeDocumentId(treeUri)
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                clean
            ) ?: error("Folder creation denied by Android storage provider.")
            val newDocId = DocumentsContract.getDocumentId(createdUri)
            ManagedFileItem(
                id = "saf:$newDocId",
                name = clean,
                mimeType = DocumentsContract.Document.MIME_TYPE_DIR,
                sizeBytes = 0L,
                lastModified = System.currentTimeMillis(),
                uriString = createdUri.toString(),
                isInVault = false,
                isDirectory = true,
                parentId = docId
            )
        }
    }

    fun renameVaultFile(item: ManagedFileItem, newName: String): Result<ManagedFileItem> = renameManagedFile(item, newName)

    fun renameManagedFile(item: ManagedFileItem, newName: String): Result<ManagedFileItem> = runCatching {
        val rawClean = sanitizeFilename(newName)
        require(rawClean.isNotBlank()) { "Filename cannot be empty." }
        val originalExt = if (item.isDirectory) "" else item.name.substringAfterLast('.', "")
        val clean = if (originalExt.isNotBlank() && !rawClean.contains('.')) {
            "$rawClean.$originalExt"
        } else rawClean

        if (item.isInVault) {
            val src = File(Uri.parse(item.uriString).path ?: error("Invalid Vault path"))
            val parent = src.parentFile ?: vaultDir
            val dst = File(parent, clean)
            require(!dst.exists()) { "A file or folder named '$clean' already exists." }
            check(src.renameTo(dst)) { "Vault rename failed." }
            fileToManagedItem(dst, isDir = dst.isDirectory)
        } else {
            val srcUri = Uri.parse(item.uriString)
            val renamedUri = DocumentsContract.renameDocument(context.contentResolver, srcUri, clean)
                ?: error("SAF provider refused rename for '${item.name}'.")
            item.copy(
                id = "saf:${renamedUri.lastPathSegment ?: clean}",
                name = clean,
                mimeType = if (item.isDirectory) DocumentsContract.Document.MIME_TYPE_DIR else guessMimeType(clean),
                uriString = renamedUri.toString(),
                lastModified = System.currentTimeMillis()
            )
        }
    }

    suspend fun moveManagedFileToVault(item: ManagedFileItem, targetDir: File = vaultDir): Result<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            if (item.isInVault && !item.isDirectory) {
                val src = File(Uri.parse(item.uriString).path ?: error("Invalid source path"))
                val dstDir = resolveSafeVaultChild(targetDir)
                val dst = File(dstDir, src.name)
                if (src.canonicalPath == dst.canonicalPath) return@runCatching item
                src.copyTo(dst, overwrite = true)
                check(src.delete()) { "Copied to ${dst.name}, but original could not be deleted." }
                return@runCatching fileToManagedItem(dst, isDir = false)
            }
            val imported = importUriToVault(Uri.parse(item.uriString), targetDir).getOrThrow()
            val deletedSource = deleteFile(item)
            check(deletedSource) { "Copied to Vault as ${imported.name}, but source file could not be removed." }
            imported
        }
    }

    suspend fun copyItemToDestination(
        item: ManagedFileItem,
        destVaultDir: File? = null,
        destSafTreeUri: Uri? = null,
        destSafParentDocId: String? = null
    ): Result<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            require(!item.isDirectory) { "Directory copy is supported via ZIP archive or file batch selection." }
            val srcUri = Uri.parse(item.uriString)
            if (destSafTreeUri != null) {
                val parentDoc = destSafParentDocId?.takeIf { it.isNotBlank() }
                    ?: DocumentsContract.getTreeDocumentId(destSafTreeUri)
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(destSafTreeUri, parentDoc)
                val createdUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentUri,
                    item.mimeType.ifBlank { guessMimeType(item.name) },
                    item.name
                ) ?: error("Destination SAF folder rejected file creation.")
                openStreamForItem(srcUri, item.isInVault)?.use { input ->
                    context.contentResolver.openOutputStream(createdUri)?.use { output ->
                        input.copyTo(output)
                    } ?: error("Unable to open destination output stream.")
                } ?: error("Unable to open source file stream.")
                val newDocId = DocumentsContract.getDocumentId(createdUri)
                ManagedFileItem(
                    id = "saf:$newDocId",
                    name = item.name,
                    mimeType = item.mimeType,
                    sizeBytes = item.sizeBytes,
                    lastModified = System.currentTimeMillis(),
                    uriString = createdUri.toString(),
                    isInVault = false,
                    parentId = parentDoc
                )
            } else {
                val dir = resolveSafeVaultChild(destVaultDir ?: vaultDir)
                var dst = File(dir, sanitizeFilename(item.name))
                if (dst.exists()) {
                    val base = dst.nameWithoutExtension
                    val ext = dst.extension
                    val suffix = System.currentTimeMillis() % 10000
                    dst = File(dir, if (ext.isNotBlank()) "${base}_copy_$suffix.$ext" else "${base}_copy_$suffix")
                }
                openStreamForItem(srcUri, item.isInVault)?.use { input ->
                    dst.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Cannot read source file.")
                fileToManagedItem(dst, isDir = false)
            }
        }
    }

    suspend fun moveItemToDestination(
        item: ManagedFileItem,
        destVaultDir: File? = null,
        destSafTreeUri: Uri? = null,
        destSafParentDocId: String? = null
    ): Result<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val copied = copyItemToDestination(item, destVaultDir, destSafTreeUri, destSafParentDocId).getOrThrow()
            check(deleteFile(item)) { "Copied to destination, but could not remove source '${item.name}'." }
            copied
        }
    }

    fun duplicateVaultFile(item: ManagedFileItem, copyName: String): Result<ManagedFileItem> = runCatching {
        val srcUri = Uri.parse(item.uriString)
        val clean = sanitizeFilename(copyName.ifBlank { "copy_${item.name}" })
        val parent = if (item.isInVault) {
            File(srcUri.path ?: vaultDir.path).parentFile?.let(::resolveSafeVaultChild) ?: vaultDir
        } else vaultDir
        val dst = File(parent, clean)
        openStreamForItem(srcUri, item.isInVault)?.use { input ->
            dst.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Cannot read source file.")
        fileToManagedItem(dst, isDir = false)
    }

    fun deleteFile(item: ManagedFileItem): Boolean {
        return runCatching {
            val uri = Uri.parse(item.uriString)
            if (item.isInVault) {
                val f = File(uri.path ?: return false)
                if (f.isDirectory) f.deleteRecursively() else f.delete()
            } else {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }.getOrDefault(false)
    }

    suspend fun createZipArchive(
        items: List<ManagedFileItem>,
        archiveName: String,
        targetDir: File = vaultDir
    ): Result<ManagedFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            require(items.isNotEmpty()) { "Select at least one file or folder to compress." }
            val cleanBase = sanitizeFilename(archiveName.ifBlank { "ultron_archive_${System.currentTimeMillis() % 10000}" })
            val finalName = if (cleanBase.endsWith(".zip", true)) cleanBase else "$cleanBase.zip"
            val destFolder = resolveSafeVaultChild(targetDir)
            val zipFile = File(destFolder, finalName)
            ZipOutputStream(BufferedOutputStream(zipFile.outputStream())).use { zos ->
                items.forEach { item ->
                    if (item.isInVault && item.isDirectory) {
                        val dir = File(Uri.parse(item.uriString).path ?: return@forEach)
                        if (dir.exists()) addVaultFolderToZip(dir, dir.name, zos)
                    } else if (!item.isDirectory) {
                        val uri = Uri.parse(item.uriString)
                        openStreamForItem(uri, item.isInVault)?.use { input ->
                            zos.putNextEntry(ZipEntry(item.name))
                            input.copyTo(zos)
                            zos.closeEntry()
                        }
                    }
                }
            }
            fileToManagedItem(zipFile, isDir = false)
        }
    }

    private fun addVaultFolderToZip(folder: File, relativePath: String, zos: ZipOutputStream) {
        val children = folder.listFiles() ?: return
        if (children.isEmpty()) {
            zos.putNextEntry(ZipEntry("$relativePath/"))
            zos.closeEntry()
            return
        }
        children.forEach { child ->
            val entryPath = "$relativePath/${child.name}"
            if (child.isDirectory) {
                addVaultFolderToZip(child, entryPath, zos)
            } else {
                zos.putNextEntry(ZipEntry(entryPath))
                BufferedInputStream(child.inputStream()).use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    suspend fun extractZipArchive(
        zipItem: ManagedFileItem,
        destFolderName: String = "",
        parentDir: File = vaultDir
    ): Result<List<ManagedFileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeFolder = sanitizeFilename(
                destFolderName.ifBlank { zipItem.name.substringBeforeLast('.') }
            ).ifBlank { "extracted_${System.currentTimeMillis() % 10000}" }
            val destRoot = File(resolveSafeVaultChild(parentDir), safeFolder).apply { mkdirs() }
            val canonicalRoot = destRoot.canonicalPath + File.separator
            val extracted = mutableListOf<ManagedFileItem>()
            val uri = Uri.parse(zipItem.uriString)
            val stream = openStreamForItem(uri, zipItem.isInVault) ?: error("Unable to open ZIP archive.")
            ZipInputStream(BufferedInputStream(stream)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val outFile = File(destRoot, entry.name)
                    if (!outFile.canonicalPath.startsWith(canonicalRoot) && outFile.canonicalPath != destRoot.canonicalPath) {
                        error("Blocked unsafe ZIP path: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { out -> zis.copyTo(out) }
                        extracted.add(fileToManagedItem(outFile, isDir = false))
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            extracted
        }
    }

    suspend fun inspectProperties(item: ManagedFileItem): Map<String, String> = withContext(Dispatchers.IO) {
        val stamp = if (item.lastModified > 0L) {
            SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date(item.lastModified))
        } else "Unknown"
        val hash = if (!item.isDirectory && item.sizeBytes <= 32_000_000L) computeSha256(item) else ""
        linkedMapOf(
            "Name" to item.name,
            "Type" to if (item.isDirectory) "Directory / Folder" else item.mimeType,
            "Category" to item.category,
            "Size" to if (item.isDirectory) "${item.sizeBytes} item(s)" else formatBytes(item.sizeBytes),
            "Modified" to stamp,
            "Location" to if (item.isInVault) "ULTRON Vault (Internal)" else "Android SAF Document",
            "URI / Path" to item.uriString,
            "SHA-256" to hash.ifBlank { "N/A" }
        )
    }

    fun inspectStorageVolumes(): List<StorageVolumeInfo> {
        val volumes = mutableListOf<StorageVolumeInfo>()
        runCatching {
            val sm = context.getSystemService(StorageManager::class.java)
            if (sm != null) {
                sm.storageVolumes.forEach { vol ->
                    val label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        vol.getDescription(context)
                    } else {
                        @Suppress("DEPRECATION")
                        vol.getDescription(context)
                    }.ifBlank { if (vol.isPrimary) "Internal Storage" else "External Volume" }
                    val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) vol.directory else null
                    val stat = runCatching { StatFs((dir ?: context.filesDir).absolutePath) }.getOrNull()
                    volumes.add(
                        StorageVolumeInfo(
                            label = label,
                            isRemovable = vol.isRemovable,
                            isPrimary = vol.isPrimary,
                            state = vol.state,
                            availableBytes = stat?.availableBytes ?: 0L,
                            totalBytes = stat?.totalBytes ?: 0L
                        )
                    )
                }
            }
        }
        if (volumes.isEmpty()) {
            val stat = runCatching { StatFs(context.filesDir.absolutePath) }.getOrNull()
            volumes.add(
                StorageVolumeInfo(
                    label = "Internal Device Storage",
                    isRemovable = false,
                    isPrimary = true,
                    state = "mounted",
                    availableBytes = stat?.availableBytes ?: 0L,
                    totalBytes = stat?.totalBytes ?: 0L
                )
            )
        }
        return volumes
    }

    fun shareFile(item: ManagedFileItem): Boolean {
        if (item.isDirectory) return false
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
        val candidates = items.filter { !it.isDirectory && it.sizeBytes > 0L }.groupBy { it.sizeBytes }.filter { it.value.size > 1 }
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
        if (item.isDirectory) return "Folder: ${item.name}"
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
        if (item.isDirectory) return null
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
            File(uri.path ?: return null).takeIf { it.exists() && it.isFile }?.inputStream()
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
        fun serializeSafRoots(roots: List<SafRootEntry>): String {
            val arr = JSONArray()
            roots.forEach { r ->
                arr.put(JSONObject().apply {
                    put("uri", r.uriString)
                    put("label", r.label)
                    put("addedAt", r.addedAt)
                })
            }
            return arr.toString()
        }

        fun deserializeSafRoots(raw: String): List<SafRootEntry> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val uri = o.optString("uri")
                        if (uri.isNotBlank()) {
                            add(
                                SafRootEntry(
                                    uriString = uri,
                                    label = o.optString("label", "Folder"),
                                    addedAt = o.optLong("addedAt", 0L)
                                )
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun sanitizeFilename(name: String): String {
            return name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        }

        fun guessMimeType(fileName: String): String {
            val lower = fileName.lowercase()
            return when {
                lower.endsWith(".zip") -> "application/zip"
                lower.endsWith(".pdf") -> "application/pdf"
                lower.endsWith(".png") -> "image/png"
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
                lower.endsWith(".webp") -> "image/webp"
                lower.endsWith(".mp4") || lower.endsWith(".mkv") -> "video/mp4"
                lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".m4a") -> "audio/mpeg"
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

            val comparator = when (sortMode) {
                FileSortMode.DATE_DESC -> compareByDescending<ManagedFileItem> { it.isDirectory }.thenByDescending { it.lastModified }
                FileSortMode.NAME_ASC -> compareByDescending<ManagedFileItem> { it.isDirectory }.thenBy { it.name.lowercase() }
                FileSortMode.SIZE_DESC -> compareByDescending<ManagedFileItem> { it.isDirectory }.thenByDescending { it.sizeBytes }
                FileSortMode.TYPE_ASC -> compareByDescending<ManagedFileItem> { it.isDirectory }.thenBy { it.category + it.name.lowercase() }
            }
            return filtered.sortedWith(comparator)
        }

        fun computeCategoryStats(items: List<ManagedFileItem>): List<StorageCategoryStat> {
            return items.filter { !it.isDirectory }.groupBy { it.category }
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

            val filesOnly = items.filter { !it.isDirectory }
            val pool = if (wantCat != null) {
                filesOnly.filter { it.category == wantCat }.ifEmpty { filesOnly }
            } else filesOnly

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
