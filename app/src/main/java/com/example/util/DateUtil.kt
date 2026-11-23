package com.example.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Checks whether content (news article, event, or announcement) is considered "NEW".
 * If published within the last 48 hours (2 days), returns true.
 */
fun isContentNew(publishedAt: LocalDateTime): Boolean {
    val now = LocalDateTime.now()
    val hoursBetween = ChronoUnit.HOURS.between(publishedAt, now)
    // Eğer 48 saatten (2 günden) az bir süre geçmişse true döner ve "YENİ" etiketi görünür
    return hoursBetween in 0..48
}

/**
 * Convenience overload for epoch timestamp in milliseconds.
 */
fun isContentNew(publishedEpochMillis: Long): Boolean {
    val publishedAt = LocalDateTime.ofInstant(
        Instant.ofEpochMilli(publishedEpochMillis),
        ZoneId.systemDefault()
    )
    return isContentNew(publishedAt)
}

/**
 * Deterministic and standardized Dutch date formatter.
 * Independent of Android ICU version, Locale quirks, or index boundaries.
 * Correctly handles month transitions, year transitions, and month abbreviations.
 */
object DutchDateFormatter {
    private val MONTH_ABBREVIATIONS = arrayOf(
        "Jan", "Feb", "Mrt", "Apr", "Mei", "Jun",
        "Jul", "Aug", "Sep", "Okt", "Nov", "Dec"
    )

    private val MONTH_FULL_NAMES = arrayOf(
        "januari", "februari", "maart", "april", "mei", "juni",
        "juli", "augustus", "september", "oktober", "november", "december"
    )

    private val WEEKDAY_ABBREVIATIONS = arrayOf(
        "MA", "DI", "WO", "DO", "VR", "ZA", "ZO"
    )

    fun getMonthAbbr(monthValue: Int): String {
        return if (monthValue in 1..12) MONTH_ABBREVIATIONS[monthValue - 1] else ""
    }

    fun getMonthFullName(monthValue: Int): String {
        return if (monthValue in 1..12) MONTH_FULL_NAMES[monthValue - 1] else ""
    }

    fun getWeekdayAbbr(date: java.time.LocalDate): String {
        val dayIndex = date.dayOfWeek.value - 1 // 0 (Mon) to 6 (Sun)
        return if (dayIndex in 0..6) WEEKDAY_ABBREVIATIONS[dayIndex] else ""
    }

    /**
     * Standardized "Day and Month" label (e.g. "12 Nov", "4 Nov", "31 Okt", "1 Dec").
     * Never produces dots, numbers, or index-based formatting anomalies.
     */
    fun formatDayMonth(date: java.time.LocalDate): String {
        return "${date.dayOfMonth} ${getMonthAbbr(date.monthValue)}"
    }

    /**
     * Standardized full Dutch date label (e.g. "12 november 2026").
     */
    fun formatFullDate(date: java.time.LocalDate): String {
        return "${date.dayOfMonth} ${getMonthFullName(date.monthValue)} ${date.year}"
    }

    /**
     * Standardized month and year header (e.g. "November 2026").
     */
    fun formatYearMonth(yearMonth: java.time.YearMonth): String {
        val mName = getMonthFullName(yearMonth.monthValue).replaceFirstChar { it.uppercase() }
        return "$mName ${yearMonth.year}"
    }
}
