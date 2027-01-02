package com.example.engine

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyJournalSnapshot(
    val dateKey: String,
    val commandsCount: Int,
    val notesCount: Int,
    val remindersCount: Int,
    val calendarSummary: String,
    val rawBullets: String
)

object UltronDailyJournalEngine {

    fun todayKey(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
    }

    fun startOfDayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun buildSnapshot(
        commandsToday: List<String>,
        notesToday: List<String>,
        remindersToday: List<String>,
        calendarSummary: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyJournalSnapshot {
        val dateKey = todayKey(nowMillis)
        val bullets = buildString {
            appendLine("Date: $dateKey")
            appendLine("Commands (${commandsToday.size}): ${commandsToday.take(8).joinToString("; ").ifBlank { "None" }}")
            appendLine("Notes (${notesToday.size}): ${notesToday.take(6).joinToString("; ").ifBlank { "None" }}")
            appendLine("Reminders (${remindersToday.size}): ${remindersToday.take(6).joinToString("; ").ifBlank { "None" }}")
            appendLine("Calendar: ${calendarSummary.ifBlank { "No calendar data" }}")
        }.trim()
        return DailyJournalSnapshot(
            dateKey = dateKey,
            commandsCount = commandsToday.size,
            notesCount = notesToday.size,
            remindersCount = remindersToday.size,
            calendarSummary = calendarSummary,
            rawBullets = bullets
        )
    }

    fun buildFallbackParagraph(snapshot: DailyJournalSnapshot): String {
        val parts = mutableListOf<String>()
        parts += "On ${snapshot.dateKey}, you ran ${snapshot.commandsCount} command(s)"
        if (snapshot.notesCount > 0) parts += "saved ${snapshot.notesCount} note(s)"
        if (snapshot.remindersCount > 0) parts += "tracked ${snapshot.remindersCount} reminder(s)"
        if (snapshot.calendarSummary.isNotBlank()) parts += "calendar: ${snapshot.calendarSummary}"
        return parts.joinToString(", ") + "."
    }
}
