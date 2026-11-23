package com.example.data.model

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class ContentType {
    NEWS,
    DOSSIER,
    EVENT,
    ARCHIVE_RECORD,
    VACANCY
}

data class Country(
    val code: String,
    val name: String,
    val flag: String,
    val isDefault: Boolean = false
) {
    companion object {
        val ALL = listOf(
            Country("NL", "Nederland", "🇳🇱", isDefault = true),
            Country("INT", "Internationaal", "🌍"),
            Country("FR", "Frankrijk", "🇫🇷"),
            Country("ES", "Spanje", "🇪🇸"),
            Country("DE", "Duitsland", "🇩🇪"),
            Country("UK", "Verenigd Koninkrijk", "🇬🇧")
        )
    }
}

data class AppLanguage(
    val code: String,
    val displayName: String
) {
    companion object {
        val ALL = listOf(
            AppLanguage("nl", "Nederlands"),
            AppLanguage("en", "English"),
            AppLanguage("de", "Deutsch"),
            AppLanguage("fr", "Français"),
            AppLanguage("es", "Español")
        )
    }
}

data class NewsItem(
    val id: String,
    val title: String,
    val summary: String,
    val fullSummary: String,
    val sourceName: String,
    val sourceUrl: String,
    val publishedDate: String,
    val countryCode: String,
    val languageCode: String,
    val category: String,
    val rights: String,
    val verificationDate: String,
    val readTimeMinutes: Int = 3,
    val isDemo: Boolean = false,
    val publishedEpochMillis: Long = System.currentTimeMillis()
)

data class DossierItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val expertReviewer: String,
    val summary: String,
    val keyPoints: List<String>,
    val sources: List<String>,
    val publishedDate: String,
    val rights: String = "Redactionele bewerking / CC BY-SA 4.0",
    val publishedEpochMillis: Long = System.currentTimeMillis()
)

data class EventItem(
    val id: String,
    val title: String,
    val organizer: String,
    val startTimestamp: Long, // millis
    val endTimestamp: Long,   // millis
    val dateDisplay: String,
    val timeDisplay: String,
    val timeZone: String = "Europe/Amsterdam (CET)",
    val locationOrOnline: String,
    val isOnline: Boolean,
    val language: String,
    val price: String,
    val registrationDeadline: String,
    val sourceUrl: String,
    val lastVerifiedDate: String,
    val category: String, // Seminar, Congres, Cursus, Webinar, Bijeenkomst
    val dayNumber: Int = java.time.Instant.ofEpochMilli(startTimestamp).atZone(java.time.ZoneId.systemDefault()).dayOfMonth,
    val monthDisplay: String = com.example.util.DutchDateFormatter.getMonthAbbr(java.time.Instant.ofEpochMilli(startTimestamp).atZone(java.time.ZoneId.systemDefault()).monthValue).uppercase(),
    val weekdayDisplay: String = com.example.util.DutchDateFormatter.getWeekdayAbbr(java.time.Instant.ofEpochMilli(startTimestamp).atZone(java.time.ZoneId.systemDefault()).toLocalDate()),
    val speakers: String = "",
    val programSchedule: List<String> = emptyList(),
    val meetingFormat: String = "Fysiek"
) {
    fun toLocalDate(): LocalDate =
        Instant.ofEpochMilli(startTimestamp).atZone(ZoneId.systemDefault()).toLocalDate()

    fun formatDayMonth(locale: java.util.Locale = java.util.Locale.forLanguageTag("nl")): String {
        return com.example.util.DutchDateFormatter.formatDayMonth(toLocalDate())
    }

    fun formatFullDate(locale: java.util.Locale = java.util.Locale.forLanguageTag("nl")): String {
        return com.example.util.DutchDateFormatter.formatFullDate(toLocalDate())
    }
}

enum class SpecialDayCategory {
    PUBLIC_HOLIDAY,    // Officiële feest- en herdenkingsdag (Koraalrood)
    HERITAGE_DAY,      // Archief- en erfgoed vakdag (Heritage Gold/Amber)
    CURRENT_DAY        // Huidige dag / Vandaag (Smaragdgroen/Teal)
}

data class SpecialCalendarDay(
    val id: String,
    val dayNumber: Int,
    val monthDisplay: String, // e.g. "OKT", "NOV"
    val weekdayDisplay: String,
    val title: String,
    val category: SpecialDayCategory,
    val categoryLabel: String,
    val description: String,
    val officialAuthority: String,
    val sourceUrl: String,
    val yearMonth: YearMonth = YearMonth.now()
) {
    fun toLocalDate(): LocalDate = yearMonth.atDay(dayNumber)
}

data class ArchiveRecord(
    val id: String,
    val title: String,
    val institution: String,
    val persistentUrl: String,
    val datePeriod: String,
    val collectionName: String,
    val description: String,
    val rightsStatement: String,
    val rightsUrl: String,
    val catalogType: String // Nationaal Archief, Europeana, Open Archieven
)

data class ForumTopic(
    val id: String,
    val channelId: String, // nl, int, tech, oais
    val title: String,
    val content: String,
    val authorName: String,
    val authorInstitution: String,
    val timestamp: String,
    val repliesCount: Int = 0,
    val likesCount: Int = 0,
    val isDemo: Boolean = false,
    val isPinned: Boolean = false,
    val authorId: String = "author_1"
)

data class ForumReply(
    val id: String,
    val topicId: String,
    val authorName: String,
    val authorInstitution: String,
    val content: String,
    val timestamp: String,
    val authorId: String = "author_2"
)

data class Citation(
    val title: String,
    val institution: String,
    val date: String,
    val url: String
)

data class AssistantMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val citations: List<Citation> = emptyList(),
    val rating: String = "NONE", // POSITIVE, NEGATIVE, NONE
    val isUncertain: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class UserPreferences(
    val selectedCountryCode: String = "NL",
    val selectedLanguageCode: String = "nl",
    val isDarkMode: Boolean? = null, // null = system
    val quietHoursEnabled: Boolean = true,
    val communityRulesAccepted: Boolean = false,
    val isGoogleSignedIn: Boolean = false,
    val userEmail: String? = null,
    val userName: String? = null,
    val location: String = selectedCountryCode,
    val language: String = selectedLanguageCode
) {
    constructor(location: String, language: String) : this(
        selectedCountryCode = location,
        selectedLanguageCode = language,
        isDarkMode = null,
        quietHoursEnabled = true,
        communityRulesAccepted = false,
        isGoogleSignedIn = false,
        userEmail = null,
        userName = null,
        location = location,
        language = language
    )
}

sealed interface ArchiveUiState {
    object Loading : ArchiveUiState
    data class Success(
        val news: List<NewsItem>,
        val location: String = "nl",
        val language: String = "nl"
    ) : ArchiveUiState
    data class Error(val message: String) : ArchiveUiState
}

data class VacancyItem(
    val id: String,
    val title: String,
    val organization: String,
    val location: String,
    val employmentType: String, // Vast, Tijdelijk, Stage, ZZP / Project
    val hoursPerWeek: String,   // 32-36 uur, 36-40 uur, 24-28 uur, Stage (32 uur)
    val salaryScale: String,    // Schaal 9-11 (CAO Gemeenten / CAO Rijk)
    val deadline: String,       // bijv. "15 nov 2026"
    val summary: String,
    val requirements: List<String>,
    val benefits: List<String>,
    val applyUrl: String,
    val publishedDate: String,
    val isFeatured: Boolean = false,
    val isInternship: Boolean = false
)

data class HeritageOrganization(
    val id: String,
    val name: String,
    val abbreviation: String,
    val province: String,
    val city: String,
    val category: String, // Regionaal Historisch Centrum (RHC), Gemeentearchief, Landelijk Archief, Erfgoedlab / Museum
    val websiteUrl: String,
    val catalogUrl: String,
    val apiPidSupport: String, // OAI-PMH, SPARQL, IIIF, Persistent Identifiers (PID)
    val description: String,
    val visitorAddress: String
)

data class ReportedTopic(
    val topicId: String,
    val topicTitle: String,
    val authorName: String,
    val reportReason: String,
    val reportedTimestamp: String,
    val status: String = "In behandeling" // In behandeling, Goedgekeurd, Verwijderd
)

data class ArchivalUser(
    val id: String,
    val name: String,
    val title: String,
    val institution: String,
    val email: String,
    val role: String,
    val isVerified: Boolean = true,
    val joinedDate: String = "2026",
    val status: String = "Actief"
)


