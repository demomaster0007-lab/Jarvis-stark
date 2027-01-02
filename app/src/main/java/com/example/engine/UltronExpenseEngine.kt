package com.example.engine

import com.example.data.local.ExpenseEntity
import java.util.Calendar
import java.util.Locale

data class ParsedExpenseInput(
    val amount: Double,
    val category: String,
    val note: String
)

data class CategoryExpenseTotal(
    val category: String,
    val total: Double,
    val percent: Double,
    val count: Int
)

data class ExpenseMonthlyReport(
    val monthKey: String,
    val total: Double,
    val dailyAverage: Double,
    val entryCount: Int,
    val byCategory: List<CategoryExpenseTotal>,
    val formatted: String
)

/**
 * Pure Kotlin helper for parsing EXPENSE_ADD / EXPENSE_REPORT payloads and
 * computing monthly totals and category-wise breakdowns.
 */
object UltronExpenseEngine {

    private val MONTH_NAMES = mapOf(
        "jan" to 1, "january" to 1,
        "feb" to 2, "february" to 2,
        "mar" to 3, "march" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5,
        "jun" to 6, "june" to 6,
        "jul" to 7, "july" to 7,
        "aug" to 8, "august" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12
    )

    fun parseExpensePayload(payload: String): Result<ParsedExpenseInput> = runCatching {
        val parts = payload.split("::", limit = 3)
        val rawAmount = parts.getOrNull(0).orEmpty()
            .replace(Regex("[^0-9.-]"), "")
            .trim()
        val amount = rawAmount.toDoubleOrNull()
            ?: error("Invalid expense amount: '${parts.getOrNull(0).orEmpty()}'.")
        require(amount.isFinite() && amount > 0.0) { "Expense amount must be greater than 0." }
        val category = parts.getOrNull(1).orEmpty().trim()
            .ifBlank { "General" }
            .replaceFirstChar { it.uppercase() }
        val note = parts.getOrNull(2).orEmpty().trim()
        ParsedExpenseInput(amount = amount, category = category, note = note)
    }

    fun currentMonthKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun resolveMonthKey(rawMonth: String, nowMillis: Long = System.currentTimeMillis()): String {
        val clean = rawMonth.trim().lowercase(Locale.US)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        if (clean.isBlank() || clean in setOf("this month", "current", "now", "ei mash", "current month")) {
            return currentMonthKey(nowMillis)
        }
        if (clean in setOf("last month", "previous month", "prev", "gotomash", "pichla mahina")) {
            cal.add(Calendar.MONTH, -1)
            return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }
        Regex("^(\\d{4})-(\\d{1,2})$").matchEntire(clean)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt().coerceIn(1, 12)
            return String.format(Locale.US, "%04d-%02d", y, mo)
        }
        // e.g. "january 2027" or "jan"
        val yearMatch = Regex("(\\d{4})").find(clean)?.groupValues?.get(1)?.toIntOrNull()
        val year = yearMatch ?: cal.get(Calendar.YEAR)
        val matchedMonth = MONTH_NAMES.entries.firstOrNull { (k, _) ->
            clean == k || clean.startsWith("$k ") || clean.endsWith(" $k")
        }?.value
        if (matchedMonth != null) {
            return String.format(Locale.US, "%04d-%02d", year, matchedMonth)
        }
        return currentMonthKey(nowMillis)
    }

    fun buildMonthlyReport(
        monthKey: String,
        expenses: List<ExpenseEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): ExpenseMonthlyReport {
        val filtered = expenses.filter { it.monthKey == monthKey }
        val total = filtered.sumOf { it.amount }
        val daysInPeriod = computeDaysForMonth(monthKey, nowMillis).coerceAtLeast(1)
        val dailyAvg = total / daysInPeriod.toDouble()
        val grouped = filtered
            .groupBy { it.category.trim().ifBlank { "General" } }
            .map { (cat, list) ->
                val catSum = list.sumOf { it.amount }
                val pct = if (total > 0.0) (catSum / total) * 100.0 else 0.0
                CategoryExpenseTotal(
                    category = cat,
                    total = catSum,
                    percent = pct,
                    count = list.size
                )
            }
            .sortedByDescending { it.total }

        val sb = StringBuilder()
        sb.append("Expense Report ($monthKey)\n")
        if (filtered.isEmpty()) {
            sb.append("No expenses recorded for $monthKey.")
        } else {
            sb.append("Total: ${UltronCalcEngine.formatNumber(total)} (${filtered.size} entries)\n")
            sb.append("Daily avg: ${UltronCalcEngine.formatNumber(dailyAvg)} / day ($daysInPeriod days)\n")
            sb.append("Category Breakdown:\n")
            grouped.forEach { row ->
                sb.append("- ${row.category}: ${UltronCalcEngine.formatNumber(row.total)} (${UltronCalcEngine.formatNumber(row.percent)}%, ${row.count}x)\n")
            }
        }

        return ExpenseMonthlyReport(
            monthKey = monthKey,
            total = total,
            dailyAverage = dailyAvg,
            entryCount = filtered.size,
            byCategory = grouped,
            formatted = sb.toString().trim()
        )
    }

    private fun computeDaysForMonth(monthKey: String, nowMillis: Long): Int {
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val curKey = currentMonthKey(nowMillis)
        if (monthKey == curKey) {
            return nowCal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        }
        val m = Regex("^(\\d{4})-(\\d{2})$").matchEntire(monthKey) ?: return 30
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, m.groupValues[1].toInt())
            set(Calendar.MONTH, (m.groupValues[2].toInt() - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    }
}
