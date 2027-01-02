package com.example.engine

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Inflater
import java.util.zip.ZipInputStream

data class DocumentSummaryResult(
    val fileName: String,
    val extractedCharCount: Int,
    val summaryLines: List<String>,
    val mainPoints: List<String>,
    val formatted: String
)

/**
 * Dependency-free PDF / DOCX / TXT text extractor and extractive 5-line summarizer.
 * Works on both Android and JVM unit tests.
 */
object UltronDocSummaryEngine {

    private val STREAM_REGEX = Regex("stream\\r?\\n([\\s\\S]*?)\\r?\\nendstream")
    private val PDF_TEXT_PAREN_REGEX = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj")
    private val PDF_TEXT_ARRAY_REGEX = Regex("\\[([\\s\\S]*?)]\\s*TJ")
    private val PDF_INNER_STR_REGEX = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")
    private val XML_TAG_REGEX = Regex("<[^>]+>")
    private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.!?।\\n])\\s+")

    fun extractTextFromFile(file: File): Result<String> = runCatching {
        require(file.exists() && file.isFile) { "File not found: ${file.name}" }
        val ext = file.extension.lowercase()
        val raw = when (ext) {
            "docx" -> extractTextFromDocxBytes(file.readBytes())
            "pdf" -> extractTextFromPdfBytes(file.readBytes())
            "txt", "md", "csv", "log", "json", "xml", "html" -> file.readText(Charsets.UTF_8)
            "doc" -> extractPrintableStrings(file.readBytes())
            else -> error("Unsupported document type '.$ext'. Supported: PDF, DOCX, TXT, MD, CSV.")
        }
        val cleaned = raw.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()
        require(cleaned.isNotBlank()) { "Could not extract readable text from '${file.name}' (it may be scanned/image-only)." }
        cleaned
    }

    /**
     * Reads Word (.docx) OOXML paragraphs from word/document.xml using standard ZipInputStream.
     */
    fun extractTextFromDocxBytes(bytes: ByteArray): String {
        val sb = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.equals("word/document.xml", ignoreCase = true)) {
                    val xml = zis.readBytes().toString(Charsets.UTF_8)
                    val withBreaks = xml
                        .replace(Regex("</w:p>", RegexOption.IGNORE_CASE), "\n")
                        .replace(Regex("<w:tab/>", RegexOption.IGNORE_CASE), "\t")
                        .replace(Regex("<w:br[^>]*/?>", RegexOption.IGNORE_CASE), "\n")
                    val text = withBreaks.replace(XML_TAG_REGEX, "")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .replace("&apos;", "'")
                    sb.append(text)
                    break
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString().trim()
    }

    /**
     * Extracts text runs from uncompressed or FlateDecode-compressed PDF content streams.
     */
    fun extractTextFromPdfBytes(bytes: ByteArray): String {
        val latin = String(bytes, Charsets.ISO_8859_1)
        val out = StringBuilder()
        STREAM_REGEX.findAll(latin).forEach { match ->
            val rawStreamBytes = match.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val decodedText = tryInflate(rawStreamBytes) ?: match.groupValues[1]
            extractPdfOperators(decodedText, out)
        }
        // Fallback for simple uncompressed inline PDF operators
        if (out.isBlank()) {
            extractPdfOperators(latin, out)
        }
        return out.toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun tryInflate(data: ByteArray): String? = runCatching {
        val inflater = Inflater()
        inflater.setInput(data)
        val buffer = ByteArray(4096)
        val baos = ByteArrayOutputStream()
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    baos.write(buffer, 0, count)
                }
            }
        } finally {
            inflater.end()
        }
        if (baos.size() > 0) baos.toString(Charsets.ISO_8859_1.name()) else null
    }.getOrNull()

    private fun extractPdfOperators(content: String, out: StringBuilder) {
        PDF_TEXT_PAREN_REGEX.findAll(content).forEach { m ->
            out.append(unescapePdfString(m.groupValues[1])).append(' ')
        }
        PDF_TEXT_ARRAY_REGEX.findAll(content).forEach { m ->
            val arrBody = m.groupValues[1]
            PDF_INNER_STR_REGEX.findAll(arrBody).forEach { inner ->
                out.append(unescapePdfString(inner.groupValues[1]))
            }
            out.append(' ')
        }
    }

    private fun unescapePdfString(s: String): String = s
        .replace("\\n", "\n")
        .replace("\\r", " ")
        .replace("\\t", " ")
        .replace("\\(", "(")
        .replace("\\)", ")")
        .replace("\\\\", "\\")

    private fun extractPrintableStrings(bytes: ByteArray): String {
        val text = String(bytes, Charsets.ISO_8859_1)
        return Regex("[A-Za-z0-9][A-Za-z0-9 ,.;:!?()'\"/\\-]{12,}")
            .findAll(text)
            .map { it.value.trim() }
            .joinToString("\n")
    }

    /**
     * Offline extractive summarizer returning up to 5 summary lines and key main points.
     */
    fun buildLocalFiveLineSummary(fileName: String, text: String): DocumentSummaryResult {
        val sentences = text
            .split(SENTENCE_SPLIT_REGEX)
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.length >= 12 }
            .distinct()

        val summaryLines = if (sentences.size >= 5) {
            // Take representative spread across beginning/middle/end, capped at 5 lines
            val indices = linkedSetOf(
                0,
                1,
                sentences.size / 2,
                (sentences.size * 3) / 4,
                sentences.lastIndex
            )
            indices.take(5).map { sentences[it].take(160) }
        } else if (sentences.isNotEmpty()) {
            sentences.take(5).map { it.take(160) }
        } else {
            text.lines().map { it.trim() }.filter { it.isNotBlank() }.take(5).map { it.take(160) }
        }

        // Score sentences by keyword frequency for main points
        val stopWords = setOf(
            "the", "and", "for", "that", "with", "this", "from", "are", "was", "were",
            "have", "has", "had", "not", "but", "you", "your", "our", "their", "will",
            "into", "about", "after", "before", "over", "under", "been", "they", "them"
        )
        val wordFreq = mutableMapOf<String, Int>()
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 4 && it !in stopWords }
            .forEach { w -> wordFreq[w] = (wordFreq[w] ?: 0) + 1 }

        val mainPoints = sentences
            .sortedByDescending { s ->
                s.lowercase()
                    .split(Regex("[^a-z0-9]+"))
                    .filter { it.length >= 4 && it !in stopWords }
                    .sumOf { wordFreq[it] ?: 0 }
            }
            .take(5)
            .map { it.take(140) }

        val formatted = formatSummary(fileName, summaryLines, mainPoints)
        return DocumentSummaryResult(
            fileName = fileName,
            extractedCharCount = text.length,
            summaryLines = summaryLines,
            mainPoints = mainPoints,
            formatted = formatted
        )
    }

    fun formatSummary(fileName: String, summaryLines: List<String>, mainPoints: List<String>): String {
        val sb = StringBuilder()
        sb.append("Document Summary: $fileName\n\n")
        sb.append("5-Line Summary:\n")
        summaryLines.take(5).forEachIndexed { idx, line ->
            sb.append("${idx + 1}. $line\n")
        }
        if (mainPoints.isNotEmpty()) {
            sb.append("\nMain Points:\n")
            mainPoints.take(5).forEach { pt ->
                sb.append("- $pt\n")
            }
        }
        return sb.toString().trim()
    }
}
