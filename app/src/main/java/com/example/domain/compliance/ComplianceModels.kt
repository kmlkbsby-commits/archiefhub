package com.example.domain.compliance

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object TermsOfServicePolicy {
    const val CURRENT_VERSION = "2026.1"
    const val EFFECTIVE_DATE_ISO = "2026-04-01"
    const val MODERATION_SLA_HOURS = 24
}

data class TermsAcceptanceRecord(
    val accepted: Boolean,
    val acceptedVersion: String? = null,
    val acceptedAtEpochMillis: Long? = null
) {
    val isCurrentVersionAccepted: Boolean
        get() = accepted &&
            acceptedVersion == TermsOfServicePolicy.CURRENT_VERSION &&
            (acceptedAtEpochMillis ?: 0L) > 0L

    fun formattedIsoTimestamp(): String? {
        val millis = acceptedAtEpochMillis ?: return null
        if (millis <= 0L) return null
        return DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(millis))
    }
}

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val label: String
) {
    JSON("json", "application/json", "JSON"),
    CSV("csv", "text/csv", "CSV")
}

data class ExportProfileMetadata(
    val uid: String?,
    val displayName: String?,
    val email: String?,
    val institution: String?,
    val role: String?,
    val isSignedIn: Boolean,
    val selectedCountryCode: String,
    val selectedLanguageCode: String,
    val themeMode: String,
    val quietHoursEnabled: Boolean,
    val termsAccepted: Boolean,
    val acceptedTermsVersion: String?,
    val acceptedTermsAtIso: String?
)

data class ExportSavedItem(
    val id: String,
    val itemType: String,
    val title: String,
    val summary: String,
    val sourceName: String,
    val sourceUrl: String,
    val dateDisplay: String,
    val category: String,
    val country: String,
    val rights: String,
    val savedAtIso: String
)

data class ExportEventLog(
    val eventId: String,
    val eventTitle: String,
    val organizer: String,
    val eventDateIso: String,
    val notes: String,
    val keyTakeaways: String,
    val actionItems: String,
    val updatedAtIso: String
)

data class ExportForumTopic(
    val id: String,
    val channelId: String,
    val title: String,
    val content: String,
    val status: String,
    val repliesCount: Int,
    val likesCount: Int,
    val createdAtIso: String
)

data class ExportForumReply(
    val id: String,
    val topicId: String,
    val content: String,
    val status: String,
    val createdAtIso: String
)

data class ExportRecentlyViewedItem(
    val id: String,
    val itemType: String,
    val title: String,
    val sourceName: String,
    val viewedAtIso: String
)

data class ExportAssistantInteraction(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val rating: String,
    val createdAtIso: String
)

data class ExportBlockedUser(
    val userId: String,
    val userName: String,
    val blockedAtIso: String
)

data class ExportSubmittedReport(
    val id: String,
    val targetId: String,
    val contentType: String,
    val reason: String,
    val status: String,
    val createdAtIso: String
)

data class UserDataExportBundle(
    val schemaVersion: String = "1.0",
    val legalBasis: String = "GDPR / AVG Art. 20 Data Portability",
    val exportedAtEpochMillis: Long = System.currentTimeMillis(),
    val profile: ExportProfileMetadata,
    val savedItems: List<ExportSavedItem> = emptyList(),
    val eventLogs: List<ExportEventLog> = emptyList(),
    val forumTopics: List<ExportForumTopic> = emptyList(),
    val forumReplies: List<ExportForumReply> = emptyList(),
    val recentlyViewed: List<ExportRecentlyViewedItem> = emptyList(),
    val assistantHistory: List<ExportAssistantInteraction> = emptyList(),
    val blockedUsers: List<ExportBlockedUser> = emptyList(),
    val submittedReports: List<ExportSubmittedReport> = emptyList()
) {
    val exportedAtIso: String
        get() = DateTimeFormatter.ISO_INSTANT
            .withZone(ZoneOffset.UTC)
            .format(Instant.ofEpochMilli(exportedAtEpochMillis))

    val totalRecordCount: Int
        get() = savedItems.size +
            eventLogs.size +
            forumTopics.size +
            forumReplies.size +
            recentlyViewed.size +
            assistantHistory.size +
            blockedUsers.size +
            submittedReports.size

    fun hasExportablePersonalData(): Boolean {
        return profile.isSignedIn ||
            profile.termsAccepted ||
            totalRecordCount > 0
    }
}

sealed interface GdprExportUiState {
    data object Idle : GdprExportUiState
    data class Loading(val format: ExportFormat) : GdprExportUiState
    data class Empty(val format: ExportFormat, val message: String) : GdprExportUiState
    data class Success(
        val format: ExportFormat,
        val fileName: String,
        val serializedContent: String,
        val bundle: UserDataExportBundle
    ) : GdprExportUiState
    data class Error(val format: ExportFormat, val message: String) : GdprExportUiState
}

sealed interface AccountDeletionUiState {
    data object Idle : AccountDeletionUiState
    data object Loading : AccountDeletionUiState
    data object Success : AccountDeletionUiState
    data class RequiresReauth(val message: String) : AccountDeletionUiState
    data class Error(val message: String) : AccountDeletionUiState
}
