package com.example.data.model

enum class ContentType {
    NEWS,
    DOSSIER,
    EVENT,
    ARCHIVE_RECORD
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
            Country("BE", "België (Vlaanderen)", "🇧🇪"),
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
            AppLanguage("de", "Deutsch (binnenkort)"),
            AppLanguage("fr", "Français (binnenkort)")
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
    val isDemo: Boolean = true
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
    val rights: String = "Redactionele bewerking / CC BY-SA 4.0"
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
    val dayNumber: Int = 26,
    val monthDisplay: String = "OKT",
    val weekdayDisplay: String = "MA",
    val speakers: String = "",
    val programSchedule: List<String> = emptyList(),
    val meetingFormat: String = "Fysiek"
)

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
    val likesCount: Int = 4,
    val isDemo: Boolean = true,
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
    val userName: String? = null
)
