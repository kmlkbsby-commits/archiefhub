package com.example.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

fun isContentNew(publishedAt: LocalDateTime): Boolean {
    val now = LocalDateTime.now()
    val hoursBetween = ChronoUnit.HOURS.between(publishedAt, now)
    return hoursBetween in 0..48
}

fun isContentNew(publishedEpochMillis: Long): Boolean {
    val publishedAt = LocalDateTime.ofInstant(
        Instant.ofEpochMilli(publishedEpochMillis),
        ZoneId.systemDefault()
    )
    return isContentNew(publishedAt)
}

/**
 * Deterministic multi-language date formatter (nl, en, de, fr, es) independent of ICU locale quirks.
 */
object LocalizedDateFormatter {
    private val MONTHS_ABBR = mapOf(
        "nl" to arrayOf("Jan", "Feb", "Mrt", "Apr", "Mei", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dec"),
        "en" to arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"),
        "de" to arrayOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"),
        "fr" to arrayOf("Jan", "Fév", "Mar", "Avr", "Mai", "Juin", "Juil", "Août", "Sep", "Oct", "Nov", "Déc"),
        "es" to arrayOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
    )

    private val MONTHS_FULL = mapOf(
        "nl" to arrayOf("januari", "februari", "maart", "april", "mei", "juni", "juli", "augustus", "september", "oktober", "november", "december"),
        "en" to arrayOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"),
        "de" to arrayOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember"),
        "fr" to arrayOf("janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"),
        "es" to arrayOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")
    )

    private val WEEKDAYS_ABBR = mapOf(
        "nl" to arrayOf("MA", "DI", "WO", "DO", "VR", "ZA", "ZO"),
        "en" to arrayOf("MO", "TU", "WE", "TH", "FR", "SA", "SU"),
        "de" to arrayOf("MO", "DI", "MI", "DO", "FR", "SA", "SO"),
        "fr" to arrayOf("LU", "MA", "ME", "JE", "VE", "SA", "DI"),
        "es" to arrayOf("LU", "MA", "MI", "JU", "VI", "SÁ", "DO")
    )

    private fun key(languageCode: String): String {
        val norm = languageCode.lowercase()
        return if (norm in MONTHS_ABBR) norm else "nl"
    }

    fun getMonthAbbr(monthValue: Int, languageCode: String = "nl"): String {
        val arr = MONTHS_ABBR[key(languageCode)] ?: return ""
        return if (monthValue in 1..12) arr[monthValue - 1] else ""
    }

    fun getMonthFullName(monthValue: Int, languageCode: String = "nl"): String {
        val arr = MONTHS_FULL[key(languageCode)] ?: return ""
        return if (monthValue in 1..12) arr[monthValue - 1] else ""
    }

    fun getWeekdayHeaders(languageCode: String = "nl"): List<String> {
        return (WEEKDAYS_ABBR[key(languageCode)] ?: WEEKDAYS_ABBR.getValue("nl")).toList()
    }

    fun getWeekdayAbbr(date: LocalDate, languageCode: String = "nl"): String {
        val arr = WEEKDAYS_ABBR[key(languageCode)] ?: return ""
        val dayIndex = date.dayOfWeek.value - 1
        return if (dayIndex in 0..6) arr[dayIndex] else ""
    }

    fun formatDayMonth(date: LocalDate, languageCode: String = "nl"): String {
        return "${date.dayOfMonth} ${getMonthAbbr(date.monthValue, languageCode)}"
    }

    fun formatFullDate(date: LocalDate, languageCode: String = "nl"): String {
        return "${date.dayOfMonth} ${getMonthFullName(date.monthValue, languageCode)} ${date.year}"
    }

    fun formatYearMonth(yearMonth: YearMonth, languageCode: String = "nl"): String {
        val mName = getMonthFullName(yearMonth.monthValue, languageCode)
            .replaceFirstChar { it.uppercase() }
        return "$mName ${yearMonth.year}"
    }
}

object DutchDateFormatter {
    fun getMonthAbbr(monthValue: Int): String = LocalizedDateFormatter.getMonthAbbr(monthValue, "nl")
    fun getMonthFullName(monthValue: Int): String = LocalizedDateFormatter.getMonthFullName(monthValue, "nl")
    fun getWeekdayAbbr(date: LocalDate): String = LocalizedDateFormatter.getWeekdayAbbr(date, "nl")
    fun formatDayMonth(date: LocalDate): String = LocalizedDateFormatter.formatDayMonth(date, "nl")
    fun formatFullDate(date: LocalDate): String = LocalizedDateFormatter.formatFullDate(date, "nl")
    fun formatYearMonth(yearMonth: YearMonth): String = LocalizedDateFormatter.formatYearMonth(yearMonth, "nl")
}
