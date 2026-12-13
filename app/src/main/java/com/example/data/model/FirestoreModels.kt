package com.example.data.model

import androidx.annotation.Keep
import com.example.data.local.SavedItemEntity
import com.example.domain.community.ForumFaqFormatter
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FIRESTORE_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ROOT).withZone(ZoneId.systemDefault())
private val FIRESTORE_TIMESTAMP_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd-MM HH:mm", Locale.ROOT).withZone(ZoneId.systemDefault())

@Keep
@IgnoreExtraProperties
data class FirestoreUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val institution: String = "",
    val role: String = "MEMBER",
    val photoUrl: String? = null,
    val rulesAccepted: Boolean = false,
    val acceptedTermsVersion: String? = null,
    val acceptedTermsAtEpochMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toArchivalUser(): ArchivalUser {
        val joined = createdAt?.toDate()?.toInstant()?.let { FIRESTORE_DATE_FORMATTER.format(it) } ?: "2026"
        return ArchivalUser(
            id = userId.ifBlank { id },
            name = displayName.ifBlank { email.substringBefore("@").ifBlank { "Member" } },
            title = if (role == "ADMIN") "Platform Moderator" else "Archivist / Member",
            institution = institution.ifBlank { "ArchiefHub Community" },
            email = email,
            role = role,
            isVerified = true,
            joinedDate = joined,
            status = "ACTIVE"
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreSavedItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemType: String = "NEWS",
    val title: String = "",
    val summary: String = "",
    val content: String = "",
    val sourceName: String = "",
    val sourceUrl: String = "",
    val dateDisplay: String = "",
    val category: String = "",
    val country: String = "NL",
    val rights: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toSavedItemEntity(): SavedItemEntity {
        return SavedItemEntity(
            id = id,
            itemType = normalizeLocalItemType(itemType),
            title = title,
            summary = summary,
            content = content,
            sourceName = sourceName,
            sourceUrl = sourceUrl,
            dateDisplay = dateDisplay,
            category = category,
            country = country,
            rights = rights,
            savedTimestamp = updatedAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreTopic(
    @DocumentId val id: String = "",
    val channelId: String = "nl",
    val title: String = "",
    val content: String = "",
    val authorName: String = "",
    val authorInstitution: String = "",
    val authorId: String = "",
    val repliesCount: Long = 0L,
    val likesCount: Long = 0L,
    val pinned: Boolean = false,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toForumTopic(): ForumTopic {
        val ts = formatFirestoreTimestamp(createdAt)
        val parsed = ForumFaqFormatter.parseContentAndRefs(content)
        return ForumTopic(
            id = id,
            channelId = channelId,
            title = title,
            content = parsed.cleanContent,
            authorName = authorName,
            authorInstitution = authorInstitution,
            timestamp = ts,
            repliesCount = repliesCount.coerceAtLeast(0L).toInt(),
            likesCount = likesCount.coerceAtLeast(0L).toInt(),
            isPinned = pinned,
            authorId = authorId,
            linkedFaqRefs = parsed.refs
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreReply(
    @DocumentId val id: String = "",
    val topicId: String = "",
    val content: String = "",
    val authorName: String = "",
    val authorInstitution: String = "",
    val authorId: String = "",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toForumReply(): ForumReply {
        return ForumReply(
            id = id,
            topicId = topicId,
            authorName = authorName,
            authorInstitution = authorInstitution,
            content = content,
            timestamp = formatFirestoreTimestamp(createdAt),
            authorId = authorId
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreReport(
    @DocumentId val id: String = "",
    val targetId: String = "",
    val contentType: String = "FORUM_TOPIC",
    val reason: String = "",
    val details: String = "",
    val topicTitle: String = "",
    val authorName: String = "",
    val reporterId: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toReportedTopic(): ReportedTopic {
        val formatted = createdAt?.toDate()?.toInstant()?.let {
            FIRESTORE_TIMESTAMP_FORMATTER.format(it)
        } ?: ""
        return ReportedTopic(
            topicId = id.ifBlank { targetId },
            topicTitle = topicTitle.ifBlank { "${contentType}: $targetId" },
            authorName = authorName.ifBlank { details.ifBlank { reporterId } },
            reportReason = reason,
            reportedTimestamp = formatted,
            status = status,
            documentId = id,
            targetId = targetId,
            contentType = contentType
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreEventLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventId: String = "",
    val eventTitle: String = "",
    val organizer: String = "",
    val eventDateEpochMillis: Long = 0L,
    val notes: String = "",
    val keyTakeaways: String = "",
    val actionItems: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEventLogEntity(): com.example.data.local.EventLogEntity {
        return com.example.data.local.EventLogEntity(
            eventId = eventId.ifBlank { id },
            eventTitle = eventTitle,
            organizer = organizer,
            eventDateEpochMillis = eventDateEpochMillis.coerceAtLeast(0L),
            notes = notes,
            keyTakeaways = keyTakeaways,
            actionItems = actionItems,
            updatedAtEpochMillis = updatedAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

fun normalizeFirestoreSavedItemType(rawType: String): String {
    return when (rawType.trim().uppercase(Locale.ROOT)) {
        "ARCHIVE_RECORD", "RECORD" -> "RECORD"
        "NEWS" -> "NEWS"
        "DOSSIER" -> "DOSSIER"
        "EVENT" -> "EVENT"
        "VACANCY" -> "VACANCY"
        else -> "NEWS"
    }
}

fun normalizeLocalItemType(rawType: String): String {
    return when (rawType.trim().uppercase(Locale.ROOT)) {
        "RECORD", "ARCHIVE_RECORD" -> ContentType.ARCHIVE_RECORD.name
        "DOSSIER" -> ContentType.DOSSIER.name
        "EVENT" -> ContentType.EVENT.name
        "VACANCY" -> ContentType.VACANCY.name
        else -> ContentType.NEWS.name
    }
}

private fun formatFirestoreTimestamp(timestamp: Timestamp?): String {
    val instant = timestamp?.toDate()?.toInstant() ?: Instant.now()
    return FIRESTORE_TIMESTAMP_FORMATTER.format(instant)
}
