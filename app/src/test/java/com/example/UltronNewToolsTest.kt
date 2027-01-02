package com.example

import com.example.data.local.ExpenseEntity
import com.example.engine.JarvisAiEngine
import com.example.engine.LiveWebIntelligence
import com.example.engine.UltronApiIntegrationHub
import com.example.engine.UltronCalcEngine
import com.example.engine.UltronDocSummaryEngine
import com.example.engine.UltronExpenseEngine
import com.example.engine.WebSearchCardCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Calendar
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronNewToolsTest {

    @Test
    fun `web search parses top 5 DuckDuckGo HTML results and decodes uddg links`() {
        val html = buildString {
            for (i in 1..7) {
                append(
                    """
                    <div class="result">
                      <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com%2Fpage$i&amp;rut=abc">Result &amp; Title $i</a>
                      <a class="result__snippet">Snippet <b>bold</b> for item $i &#39;ok&#39;.</a>
                    </div>
                    """.trimIndent()
                )
            }
        }
        val items = LiveWebIntelligence.parseDuckDuckGoHtml(html, maxResults = 5)
        assertEquals(5, items.size)
        assertEquals("Result & Title 1", items[0].title)
        assertEquals("https://example.com/page1", items[0].url)
        assertEquals("Snippet bold for item 1 'ok'.", items[0].snippet)

        val encoded = WebSearchCardCodec.encode("kotlin", "Summary text", items)
        assertTrue(WebSearchCardCodec.isEncoded(encoded))
        val decoded = WebSearchCardCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals("kotlin", decoded?.query)
        assertEquals("Summary text", decoded?.summary)
        assertEquals(5, decoded?.results?.size)
    }

    @Test
    fun `calc evaluates safe math expressions and dataset stats with chart table`() {
        val math = UltronCalcEngine.evaluate("(12 + 8) * 3 - sqrt(16)").getOrThrow()
        assertEquals("MATH", math.mode)
        assertEquals(56.0, math.numericValue!!, 1e-6)

        val pct = UltronCalcEngine.evaluate("20% of 500").getOrThrow()
        assertEquals("PERCENT", pct.mode)
        assertEquals(100.0, pct.numericValue!!, 1e-6)

        val divZero = UltronCalcEngine.evaluate("10 / 0")
        assertTrue(divZero.isFailure)

        val statsRes = UltronCalcEngine.evaluate("10, 20, 30, 40").getOrThrow()
        assertEquals("STATS", statsRes.mode)
        val stats = statsRes.stats!!
        assertEquals(4, stats.count)
        assertEquals(100.0, stats.sum, 1e-6)
        assertEquals(25.0, stats.mean, 1e-6)
        assertEquals(25.0, stats.median, 1e-6)
        assertEquals(4, stats.tableRows.size)
        assertTrue(statsRes.formatted.contains("Chart Data Table"))
    }

    @Test
    fun `gmail send builds CRLF-safe RFC2822 raw message and includes gmail send scope`() {
        assertTrue(UltronApiIntegrationHub.GOOGLE_DEFAULT_SCOPES.contains("https://www.googleapis.com/auth/gmail.send"))

        val rawB64 = UltronApiIntegrationHub.buildGmailRawMessage(
            to = "alice@example.com",
            subject = "Hello\r\nBcc: evil@example.com",
            body = "Test body line 1\nLine 2"
        )
        val decoded = String(Base64.getUrlDecoder().decode(rawB64), StandardCharsets.UTF_8)
        assertTrue(decoded.startsWith("To: alice@example.com\r\n"))
        assertFalse(decoded.contains("\r\nBcc:"))
        assertTrue(decoded.contains("Test body line 1\r\nLine 2"))

        val badEmail = runCatching {
            UltronApiIntegrationHub.buildGmailRawMessage("not-an-email", "Hi", "Body")
        }
        assertTrue(badEmail.isFailure)
    }

    @Test
    fun `calendar create parses datetime builds event JSON and includes calendar events scope`() {
        assertTrue(UltronApiIntegrationHub.GOOGLE_DEFAULT_SCOPES.contains("https://www.googleapis.com/auth/calendar.events"))

        val startMs = UltronApiIntegrationHub.parseCalendarDateTime("2027-01-05 14:30")
        val cal = Calendar.getInstance().apply { timeInMillis = startMs }
        assertEquals(2027, cal.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, cal.get(Calendar.MONTH))
        assertEquals(5, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(14, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))

        val json = UltronApiIntegrationHub.buildCalendarEventJson(
            title = "Project Review",
            startMillis = startMs,
            durationMinutes = 45,
            timeZoneId = TimeZone.getTimeZone("UTC").id
        )
        assertEquals("Project Review", json.getString("summary"))
        assertTrue(json.getJSONObject("start").getString("dateTime").isNotBlank())
        assertTrue(json.getJSONObject("end").getString("dateTime").isNotBlank())
    }

    @Test
    fun `drive upload includes drive file scope and resolves MIME types`() {
        assertTrue(UltronApiIntegrationHub.GOOGLE_DEFAULT_SCOPES.contains("https://www.googleapis.com/auth/drive.file"))
        assertEquals("application/pdf", UltronApiIntegrationHub.resolveMimeType("report.pdf"))
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            UltronApiIntegrationHub.resolveMimeType("notes.docx")
        )
        assertEquals("video/mp4", UltronApiIntegrationHub.resolveMimeType("clip.mp4"))
    }

    @Test
    fun `expense add and report compute monthly totals and category breakdowns`() {
        val parsed = UltronExpenseEngine.parseExpensePayload("250.50::food::Lunch with team").getOrThrow()
        assertEquals(250.5, parsed.amount, 1e-6)
        assertEquals("Food", parsed.category)
        assertEquals("Lunch with team", parsed.note)
        assertTrue(UltronExpenseEngine.parseExpensePayload("-10::food::bad").isFailure)

        val month = UltronExpenseEngine.resolveMonthKey("2027-01")
        assertEquals("2027-01", month)
        val entries = listOf(
            ExpenseEntity(id = 1, amount = 300.0, category = "Food", note = "Dinner", monthKey = "2027-01"),
            ExpenseEntity(id = 2, amount = 200.0, category = "Travel", note = "Cab", monthKey = "2027-01"),
            ExpenseEntity(id = 3, amount = 500.0, category = "Food", note = "Groceries", monthKey = "2027-01"),
            ExpenseEntity(id = 4, amount = 999.0, category = "Other", note = "Prev month", monthKey = "2026-12")
        )
        val report = UltronExpenseEngine.buildMonthlyReport("2027-01", entries)
        assertEquals(1000.0, report.total, 1e-6)
        assertTrue(report.dailyAverage > 0.0)
        assertEquals(3, report.entryCount)
        assertEquals("Food", report.byCategory[0].category)
        assertEquals(800.0, report.byCategory[0].total, 1e-6)
        assertEquals(80.0, report.byCategory[0].percent, 1e-6)
        assertTrue(report.formatted.contains("Total: 1000"))
        assertTrue(report.formatted.contains("Daily avg:"))
    }

    @Test
    fun `doc summary extracts DOCX XML and PDF text and builds 5 line summary`() {
        // Minimal valid in-memory DOCX
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("word/document.xml"))
            val xml = """
                <w:document><w:body>
                <w:p><w:r><w:t>ULTRON launches autonomous workflows safely.</w:t></w:r></w:p>
                <w:p><w:r><w:t>Revenue grew steadily across Q4 metrics.</w:t></w:r></w:p>
                </w:body></w:document>
            """.trimIndent()
            zos.write(xml.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()
        }
        val docxText = UltronDocSummaryEngine.extractTextFromDocxBytes(baos.toByteArray())
        assertTrue(docxText.contains("ULTRON launches autonomous workflows safely."))
        assertTrue(docxText.contains("Revenue grew steadily across Q4 metrics."))

        // Minimal uncompressed PDF operator stream
        val pdfBytes = """
            %PDF-1.4
            1 0 obj << /Length 60 >> stream
            BT (Quarterly report shows strong growth in Android adoption.) Tj ET
            endstream endobj
        """.trimIndent().toByteArray(StandardCharsets.ISO_8859_1)
        val pdfText = UltronDocSummaryEngine.extractTextFromPdfBytes(pdfBytes)
        assertTrue(pdfText.contains("Quarterly report shows strong growth"))

        val longText = (1..7).joinToString(" ") {
            "Sentence number $it explains important project milestone and android delivery details."
        }
        val summary = UltronDocSummaryEngine.buildLocalFiveLineSummary("plan.pdf", longText)
        assertEquals(5, summary.summaryLines.size)
        assertTrue(summary.mainPoints.isNotEmpty())
        assertTrue(summary.formatted.contains("5-Line Summary:"))
    }

    @Test
    fun `action extractor recognizes all new tool tags`() {
        val raw = """
            Sure, running all tools.
            [[ACTION:WEB_SEARCH|android 15 features]]
            [[ACTION:CALC_RUN|10, 20, 30]]
            [[ACTION:GMAIL_SEND|bob@example.com::Hi::Hello Bob]]
            [[ACTION:CALENDAR_CREATE|Standup::2027-01-02 10:00::30]]
            [[ACTION:DRIVE_UPLOAD|report.pdf]]
            [[ACTION:EXPENSE_ADD|150::Food::Tea]]
            [[ACTION:EXPENSE_REPORT|2027-01]]
            [[ACTION:WHATSAPP_SEND|mom::Reached home]]
            [[ACTION:DOC_SUMMARY|report.pdf]]
        """.trimIndent()
        val actions = JarvisAiEngine.extractActions(raw).map { it.type }
        assertEquals(
            listOf(
                "WEB_SEARCH",
                "CALC_RUN",
                "GMAIL_SEND",
                "CALENDAR_CREATE",
                "DRIVE_UPLOAD",
                "EXPENSE_ADD",
                "EXPENSE_REPORT",
                "WHATSAPP_SEND",
                "DOC_SUMMARY"
            ),
            actions
        )
    }
}
