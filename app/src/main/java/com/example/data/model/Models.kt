package com.example.data.model

import com.example.domain.community.LinkedFaqRef
import com.example.domain.pid.PidVerificationStatus
import com.example.util.LocalizedDateFormatter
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
    fun displayName(languageCode: String): String = localizedName(code, languageCode)

    companion object {
        val ALL = listOf(
            Country("NL", "Nederland", "🇳🇱", isDefault = true),
            Country("INT", "Internationaal", "🌍"),
            Country("FR", "Frankrijk", "🇫🇷"),
            Country("ES", "Spanje", "🇪🇸"),
            Country("DE", "Duitsland", "🇩🇪"),
            Country("UK", "Verenigd Koninkrijk", "🇬🇧")
        )

        fun localizedName(code: String, languageCode: String): String {
            val lang = languageCode.lowercase()
            return when (code.uppercase()) {
                "NL" -> when (lang) {
                    "en" -> "Netherlands"
                    "de" -> "Niederlande"
                    "fr" -> "Pays-Bas"
                    "es" -> "Países Bajos"
                    else -> "Nederland"
                }
                "INT" -> when (lang) {
                    "en" -> "International"
                    "de" -> "International"
                    "fr" -> "International"
                    "es" -> "Internacional"
                    else -> "Internationaal"
                }
                "FR" -> when (lang) {
                    "en" -> "France"
                    "de" -> "Frankreich"
                    "fr" -> "France"
                    "es" -> "Francia"
                    else -> "Frankrijk"
                }
                "ES" -> when (lang) {
                    "en" -> "Spain"
                    "de" -> "Spanien"
                    "fr" -> "Espagne"
                    "es" -> "España"
                    else -> "Spanje"
                }
                "DE" -> when (lang) {
                    "en" -> "Germany"
                    "de" -> "Deutschland"
                    "fr" -> "Allemagne"
                    "es" -> "Alemania"
                    else -> "Duitsland"
                }
                "UK" -> when (lang) {
                    "en" -> "United Kingdom"
                    "de" -> "Vereinigtes Königreich"
                    "fr" -> "Royaume-Uni"
                    "es" -> "Reino Unido"
                    else -> "Verenigd Koninkrijk"
                }
                else -> code
            }
        }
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

private fun safeLocalDateFromEpoch(timestampMillis: Long): LocalDate {
    return try {
        Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    } catch (_: Exception) {
        LocalDate.now()
    }
}

data class EventItem(
    val id: String,
    val title: String,
    val organizer: String,
    val startTimestamp: Long,
    val endTimestamp: Long,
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
    val dayNumber: Int = safeLocalDateFromEpoch(startTimestamp).dayOfMonth,
    val monthDisplay: String = LocalizedDateFormatter.getMonthAbbr(
        safeLocalDateFromEpoch(startTimestamp).monthValue,
        "nl"
    ).uppercase(),
    val weekdayDisplay: String = LocalizedDateFormatter.getWeekdayAbbr(
        safeLocalDateFromEpoch(startTimestamp),
        "nl"
    ),
    val speakers: String = "",
    val programSchedule: List<String> = emptyList(),
    val meetingFormat: String = "Fysiek"
) {
    fun toLocalDate(): LocalDate = safeLocalDateFromEpoch(startTimestamp)

    fun monthAbbr(languageCode: String): String =
        LocalizedDateFormatter.getMonthAbbr(toLocalDate().monthValue, languageCode).uppercase()

    fun weekdayAbbr(languageCode: String): String =
        LocalizedDateFormatter.getWeekdayAbbr(toLocalDate(), languageCode)

    fun formatDayMonth(languageCode: String = "nl"): String =
        LocalizedDateFormatter.formatDayMonth(toLocalDate(), languageCode)

    fun formatFullDate(languageCode: String = "nl"): String =
        LocalizedDateFormatter.formatFullDate(toLocalDate(), languageCode)
}

enum class SpecialDayCategory {
    PUBLIC_HOLIDAY,
    HERITAGE_DAY,
    CURRENT_DAY
}

data class SpecialCalendarDay(
    val id: String,
    val dayNumber: Int,
    val monthDisplay: String,
    val weekdayDisplay: String,
    val title: String,
    val category: SpecialDayCategory,
    val categoryLabel: String,
    val description: String,
    val officialAuthority: String,
    val sourceUrl: String,
    val yearMonth: YearMonth = YearMonth.now()
) {
    fun toLocalDate(): LocalDate =
        yearMonth.atDay(dayNumber.coerceIn(1, yearMonth.lengthOfMonth()))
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
    val catalogType: String,
    val pidIdentifier: String = persistentUrl,
    val oaiIdentifier: String? = null,
    val sourceEndpointName: String? = null,
    val pidStatus: PidVerificationStatus = PidVerificationStatus.UNKNOWN,
    val lastVerifiedEpochMillis: Long? = null
)

data class ForumTopic(
    val id: String,
    val channelId: String,
    val title: String,
    val content: String,
    val authorName: String,
    val authorInstitution: String,
    val timestamp: String,
    val repliesCount: Int = 0,
    val likesCount: Int = 0,
    val isPinned: Boolean = false,
    val authorId: String = "author_1",
    val linkedFaqRefs: List<LinkedFaqRef> = emptyList()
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
    val rating: String = "NONE",
    val isUncertain: Boolean = false,
    val redirectInstitutions: List<Citation> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)

data class EventLogEntry(
    val eventId: String,
    val eventTitle: String,
    val organizer: String = "",
    val eventDateEpochMillis: Long = 0L,
    val notes: String = "",
    val keyTakeaways: String = "",
    val actionItems: String = "",
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)

data class UserPreferences(
    val selectedCountryCode: String = "NL",
    val selectedLanguageCode: String = "nl",
    val isDarkMode: Boolean? = null,
    val quietHoursEnabled: Boolean = true,
    val communityRulesAccepted: Boolean = false,
    val acceptedTermsVersion: String? = null,
    val acceptedTermsAtEpochMillis: Long? = null,
    val isGoogleSignedIn: Boolean = false,
    val userEmail: String? = null,
    val userName: String? = null,
    val location: String = selectedCountryCode,
    val language: String = selectedLanguageCode,
    val hasRequestedLocationPermission: Boolean = false,
    val focusModeEnabled: Boolean = false,
    val focusTopics: Set<String> = emptySet()
) {
    val hasAcceptedCurrentTerms: Boolean
        get() = communityRulesAccepted &&
            acceptedTermsVersion == com.example.domain.compliance.TermsOfServicePolicy.CURRENT_VERSION &&
            (acceptedTermsAtEpochMillis ?: 0L) > 0L

    constructor(location: String, language: String) : this(
        selectedCountryCode = location,
        selectedLanguageCode = language,
        isDarkMode = null,
        quietHoursEnabled = true,
        communityRulesAccepted = false,
        acceptedTermsVersion = null,
        acceptedTermsAtEpochMillis = null,
        isGoogleSignedIn = false,
        userEmail = null,
        userName = null,
        location = location,
        language = language,
        hasRequestedLocationPermission = false,
        focusModeEnabled = false,
        focusTopics = emptySet()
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
    val employmentType: String,
    val hoursPerWeek: String,
    val salaryScale: String,
    val deadline: String,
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
    val category: String,
    val websiteUrl: String,
    val catalogUrl: String,
    val apiPidSupport: String,
    val description: String,
    val visitorAddress: String
)

data class ReportedTopic(
    val topicId: String,
    val topicTitle: String,
    val authorName: String,
    val reportReason: String,
    val reportedTimestamp: String,
    val status: String = "PENDING",
    val documentId: String = topicId,
    val targetId: String = topicId,
    val contentType: String = "FORUM_TOPIC"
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
    val status: String = "ACTIVE"
)
