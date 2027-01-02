package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class DocExportSpec(
    val format: String, // "PDF" | "WORD"
    val title: String
)

data class DocExportResult(
    val fileName: String,
    val format: String,
    val savedLocation: String,
    val byteSize: Long,
    val verifiedExists: Boolean,
    val shareUri: Uri?
)

object UltronDocExportEngine {

    fun parsePayload(raw: String): Result<DocExportSpec> = runCatching {
        val parts = raw.split("::", limit = 2)
        val rawFormat = parts[0].trim().uppercase(Locale.US)
        val format = when (rawFormat) {
            "PDF" -> "PDF"
            "WORD", "DOC", "DOCX" -> "WORD"
            else -> throw IllegalArgumentException("Format must be PDF or WORD (got '$rawFormat')")
        }
        val title = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "ULTRON_Export" }
        DocExportSpec(format = format, title = title)
    }

    fun sanitizeFileName(title: String, format: String): String {
        val base = title.trim()
            .replace(Regex("[^a-zA-Z0-9._\\- ]+"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('_', '.')
            .take(48)
            .ifBlank { "ULTRON_Export" }
        val ext = if (format.equals("WORD", ignoreCase = true)) "docx" else "pdf"
        return if (base.lowercase(Locale.US).endsWith(".$ext")) base else "$base.$ext"
    }

    fun mimeTypeForFormat(format: String): String {
        return if (format.equals("WORD", ignoreCase = true)) {
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        } else {
            "application/pdf"
        }
    }

    fun buildDocxBytes(title: String, bodyText: String): ByteArray {
        val escapedTitle = escapeXml(title)
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val lines = bodyText.replace("\r\n", "\n").split("\n")

        val bodyXml = buildString {
            append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"32\"/></w:rPr><w:t xml:space=\"preserve\">")
            append(escapedTitle)
            append("</w:t></w:r></w:p>")
            append("<w:p><w:r><w:rPr><w:sz w:val=\"18\"/></w:rPr><w:t xml:space=\"preserve\">")
            append(escapeXml("Exported by ULTRON • $timestamp"))
            append("</w:t></w:r></w:p>")
            append("<w:p><w:r><w:t xml:space=\"preserve\"></w:t></w:r></w:p>")
            for (line in lines) {
                append("<w:p><w:r><w:t xml:space=\"preserve\">")
                append(escapeXml(line))
                append("</w:t></w:r></w:p>")
            }
        }

        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
            </Types>
        """.trimIndent()

        val rels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
            </Relationships>
        """.trimIndent()

        val documentXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                $bodyXml
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("[Content_Types].xml"))
            zos.write(contentTypes.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("_rels/.rels"))
            zos.write(rels.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("word/document.xml"))
            zos.write(documentXml.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    fun buildPdfBytes(title: String, bodyText: String): ByteArray {
        val wrappedLines = wrapText(bodyText.replace("\r\n", "\n"), maxCharsPerLine = 82)
        val nativeAttempt = runCatching { renderWithAndroidPdfDocument(title, wrappedLines) }
        return nativeAttempt.getOrElse { buildMinimalPdfBytes(title, wrappedLines) }
    }

    private fun renderWithAndroidPdfDocument(title: String, wrappedLines: List<String>): ByteArray {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 42f
        val maxTextWidth = pageWidth - margin * 2f

        val doc = PdfDocument()
        try {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 16f
                isFakeBoldText = true
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 9.5f
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 10.5f
            }

            val lineHeight = 15f
            var lineIndex = 0
            var pageNum = 1

            while (pageNum == 1 || lineIndex < wrappedLines.size) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                var y = margin + 12f

                if (pageNum == 1) {
                    canvas.drawText(title.take(64), margin, y, titlePaint)
                    y += 18f
                    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                    canvas.drawText("Exported by ULTRON • $stamp", margin, y, metaPaint)
                    y += 18f
                    canvas.drawLine(margin, y - 6f, pageWidth - margin, y - 6f, metaPaint)
                    y += 8f
                }

                while (lineIndex < wrappedLines.size && y <= pageHeight - margin - 20f) {
                    val line = wrappedLines[lineIndex++]
                    if (line.isNotEmpty()) {
                        val safeLine = fitToWidth(line, bodyPaint, maxTextWidth)
                        canvas.drawText(safeLine, margin, y, bodyPaint)
                    }
                    y += lineHeight
                }

                canvas.drawText("Page $pageNum", pageWidth - margin - 40f, pageHeight - 20f, metaPaint)
                doc.finishPage(page)
                pageNum++
                if (pageNum > 50) break
            }

            val baos = ByteArrayOutputStream()
            doc.writeTo(baos)
            return baos.toByteArray()
        } finally {
            runCatching { doc.close() }
        }
    }

    internal fun buildMinimalPdfBytes(title: String, wrappedLines: List<String>): ByteArray {
        fun esc(s: String): String = s
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .replace(Regex("[^\\x20-\\x7E]"), " ")

        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val contentLines = buildList {
            add("BT")
            add("/F1 14 Tf")
            add("42 790 Td")
            add("(${esc(title.take(64))}) Tj")
            add("/F1 9 Tf")
            add("0 -18 Td")
            add("(Exported by ULTRON - $stamp) Tj")
            add("/F1 10 Tf")
            add("0 -22 Td")
            for (line in wrappedLines.take(48)) {
                if (line.isNotEmpty()) add("(${esc(line)}) Tj")
                add("0 -14 Td")
            }
            add("ET")
        }.joinToString("\n")

        val streamBytes = contentLines.toByteArray(StandardCharsets.ISO_8859_1)
        val out = ByteArrayOutputStream()
        val offsets = mutableListOf(0)

        fun writeStr(s: String) {
            out.write(s.toByteArray(StandardCharsets.ISO_8859_1))
        }

        writeStr("%PDF-1.4\n")
        offsets.add(out.size())
        writeStr("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
        offsets.add(out.size())
        writeStr("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n")
        offsets.add(out.size())
        writeStr("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >> endobj\n")
        offsets.add(out.size())
        writeStr("4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n")
        offsets.add(out.size())
        writeStr("5 0 obj << /Length ${streamBytes.size} >> stream\n")
        out.write(streamBytes)
        writeStr("\nendstream endobj\n")

        val xrefOffset = out.size()
        writeStr("xref\n0 ${offsets.size}\n")
        writeStr("0000000000 65535 f \n")
        for (i in 1 until offsets.size) {
            writeStr(String.format(Locale.US, "%010d 00000 n \n", offsets[i]))
        }
        writeStr("trailer << /Size ${offsets.size} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF")
        return out.toByteArray()
    }

    fun exportAndShare(
        context: Context,
        spec: DocExportSpec,
        bodyText: String,
        openShareSheet: Boolean = true
    ): Result<DocExportResult> = runCatching {
        val fileName = sanitizeFileName(spec.title, spec.format)
        val mimeType = mimeTypeForFormat(spec.format)
        val bytes = if (spec.format == "WORD") {
            buildDocxBytes(spec.title, bodyText)
        } else {
            buildPdfBytes(spec.title, bodyText)
        }
        require(bytes.isNotEmpty()) { "Generated document is empty" }

        // 1. Always write app-private export copy so FileProvider share URI is guaranteed valid.
        val privateDir = File(context.filesDir, "ultron_exports").apply { mkdirs() }
        val privateFile = File(privateDir, fileName)
        privateFile.writeBytes(bytes)
        val privateExists = privateFile.exists() && privateFile.length() > 0L

        // 2. Write to Downloads/ULTRON via MediaStore (API 29+) or direct File (API <= 28).
        var savedLocation = privateFile.absolutePath
        var verifiedExists = privateExists
        var savedSize = privateFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mediaUri = runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ULTRON")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val inserted = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("MediaStore insert returned null")
                resolver.openOutputStream(inserted)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: error("Could not open MediaStore output stream")
                val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(inserted, doneValues, null, null)
                val readLen = resolver.openInputStream(inserted)?.use { it.readBytes().size.toLong() } ?: 0L
                require(readLen > 0L) { "Exported MediaStore file is empty" }
                savedLocation = "Downloads/ULTRON/$fileName"
                verifiedExists = true
                savedSize = readLen
                inserted
            }.getOrNull()

            if (mediaUri == null) {
                // Fallback direct write if Downloads dir happens to be writable
                val direct = tryWriteDirectDownloads(fileName, bytes)
                if (direct != null) {
                    savedLocation = "Downloads/ULTRON/$fileName"
                    verifiedExists = direct.exists() && direct.length() > 0L
                    savedSize = direct.length()
                }
            }
        } else {
            val direct = tryWriteDirectDownloads(fileName, bytes)
            if (direct != null) {
                savedLocation = direct.absolutePath
                verifiedExists = direct.exists() && direct.length() > 0L
                savedSize = direct.length()
            }
        }

        val shareUri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", privateFile)
        }.getOrNull()

        if (openShareSheet && shareUri != null) {
            runCatching {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, spec.title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share ${spec.title}").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }

        DocExportResult(
            fileName = fileName,
            format = spec.format,
            savedLocation = savedLocation,
            byteSize = savedSize,
            verifiedExists = verifiedExists,
            shareUri = shareUri
        )
    }

    private fun tryWriteDirectDownloads(fileName: String, bytes: ByteArray): File? {
        return runCatching {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ULTRON")
            dir.mkdirs()
            val target = File(dir, fileName)
            target.writeBytes(bytes)
            target.takeIf { it.exists() && it.length() > 0L }
        }.getOrNull()
    }

    internal fun wrapText(text: String, maxCharsPerLine: Int): List<String> {
        val out = mutableListOf<String>()
        for (rawLine in text.split("\n")) {
            if (rawLine.isBlank()) {
                out.add("")
                continue
            }
            var remaining = rawLine.trim()
            while (remaining.length > maxCharsPerLine) {
                val breakIdx = remaining.lastIndexOf(' ', maxCharsPerLine).takeIf { it > 0 } ?: maxCharsPerLine
                out.add(remaining.substring(0, breakIdx).trim())
                remaining = remaining.substring(breakIdx).trim()
            }
            if (remaining.isNotEmpty()) out.add(remaining)
        }
        return out
    }

    private fun fitToWidth(text: String, paint: Paint, maxWidth: Float): String {
        val count = paint.breakText(text, true, maxWidth, null)
        return if (count > 0 && count < text.length) text.substring(0, count) else text
    }

    internal fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
