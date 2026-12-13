package com.example.domain.compliance

import com.example.data.local.PreferencesManager
import com.example.data.model.UserPreferences
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.ArchiefRepository
import com.example.data.repository.FirestoreRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportUserDataUseCase @Inject constructor(
    private val repository: ArchiefRepository,
    private val assistantRepository: AiAssistantRepository,
    private val firestoreRepository: FirestoreRepository,
    private val preferencesManager: PreferencesManager
) {
    suspend fun execute(
        format: ExportFormat,
        emptyDataMessage: String,
        fallbackErrorMessage: String = "Export failed"
    ): GdprExportUiState = withContext(Dispatchers.IO) {
        try {
            val nowMs = System.currentTimeMillis()
            val prefs: UserPreferences = preferencesManager.userPreferencesFlow.first()
            val currentUser = firestoreRepository.currentUser()
            val uid = currentUser?.uid
            val local = repository.getLocalExportSnapshot(uid)
            val assistantMsgs = assistantRepository.getMessagesOnce()

            val cloudData = if (currentUser != null) {
                firestoreRepository.fetchUserOwnDataForExport().getOrNull()
            } else {
                null
            }

            val cloudProfile = cloudData?.userProfile
            val termsAccepted = (cloudProfile?.rulesAccepted == true) || prefs.communityRulesAccepted
            val termsVersion = cloudProfile?.acceptedTermsVersion ?: prefs.acceptedTermsVersion
            val termsEpoch = cloudProfile?.acceptedTermsAtEpochMillis ?: prefs.acceptedTermsAtEpochMillis

            val themeMode = when (prefs.isDarkMode) {
                true -> "DARK"
                false -> "LIGHT"
                null -> "SYSTEM"
            }

            val profile = ExportProfileMetadata(
                uid = uid,
                displayName = cloudProfile?.displayName?.takeIf { it.isNotBlank() }
                    ?: currentUser?.displayName
                    ?: prefs.userName,
                email = cloudProfile?.email?.takeIf { it.isNotBlank() }
                    ?: currentUser?.email
                    ?: prefs.userEmail,
                institution = cloudProfile?.institution?.takeIf { it.isNotBlank() },
                role = cloudProfile?.role,
                isSignedIn = currentUser != null || prefs.isGoogleSignedIn,
                selectedCountryCode = prefs.selectedCountryCode,
                selectedLanguageCode = prefs.selectedLanguageCode,
                themeMode = themeMode,
                quietHoursEnabled = prefs.quietHoursEnabled,
                termsAccepted = termsAccepted,
                acceptedTermsVersion = termsVersion,
                acceptedTermsAtIso = termsEpoch?.takeIf { it > 0L }?.let(::formatIso)
            )

            val savedById = linkedMapOf<String, ExportSavedItem>()
            local.savedItems.forEach { entity ->
                savedById[entity.id] = ExportSavedItem(
                    id = entity.id,
                    itemType = entity.itemType,
                    title = entity.title,
                    summary = entity.summary,
                    sourceName = entity.sourceName,
                    sourceUrl = entity.sourceUrl,
                    dateDisplay = entity.dateDisplay,
                    category = entity.category,
                    country = entity.country,
                    rights = entity.rights,
                    savedAtIso = formatIso(entity.savedTimestamp)
                )
            }
            cloudData?.savedItems?.forEach { item ->
                val entity = item.toSavedItemEntity()
                savedById[entity.id] = ExportSavedItem(
                    id = entity.id,
                    itemType = entity.itemType,
                    title = entity.title,
                    summary = entity.summary,
                    sourceName = entity.sourceName,
                    sourceUrl = entity.sourceUrl,
                    dateDisplay = entity.dateDisplay,
                    category = entity.category,
                    country = entity.country,
                    rights = entity.rights,
                    savedAtIso = formatIso(entity.savedTimestamp)
                )
            }

            val logsById = linkedMapOf<String, ExportEventLog>()
            local.eventLogs.forEach { entity ->
                logsById[entity.eventId] = ExportEventLog(
                    eventId = entity.eventId,
                    eventTitle = entity.eventTitle,
                    organizer = entity.organizer,
                    eventDateIso = if (entity.eventDateEpochMillis > 0L) formatIso(entity.eventDateEpochMillis) else "",
                    notes = entity.notes,
                    keyTakeaways = entity.keyTakeaways,
                    actionItems = entity.actionItems,
                    updatedAtIso = formatIso(entity.updatedAtEpochMillis)
                )
            }
            cloudData?.eventLogs?.forEach { cloudLog ->
                val entity = cloudLog.toEventLogEntity()
                logsById[entity.eventId] = ExportEventLog(
                    eventId = entity.eventId,
                    eventTitle = entity.eventTitle,
                    organizer = entity.organizer,
                    eventDateIso = if (entity.eventDateEpochMillis > 0L) formatIso(entity.eventDateEpochMillis) else "",
                    notes = entity.notes,
                    keyTakeaways = entity.keyTakeaways,
                    actionItems = entity.actionItems,
                    updatedAtIso = formatIso(entity.updatedAtEpochMillis)
                )
            }

            val topicsById = linkedMapOf<String, ExportForumTopic>()
            local.localTopics.forEach { t ->
                topicsById[t.id] = ExportForumTopic(
                    id = t.id,
                    channelId = t.channelId,
                    title = t.title,
                    content = t.content,
                    status = "LOCAL",
                    repliesCount = t.repliesCount,
                    likesCount = t.likesCount,
                    createdAtIso = formatIso(t.createdAtEpoch)
                )
            }
            cloudData?.topics?.forEach { t ->
                topicsById[t.id] = ExportForumTopic(
                    id = t.id,
                    channelId = t.channelId,
                    title = t.title,
                    content = t.content,
                    status = t.status,
                    repliesCount = t.repliesCount.toInt(),
                    likesCount = t.likesCount.toInt(),
                    createdAtIso = formatIso(t.createdAt?.toDate()?.time ?: nowMs)
                )
            }

            val repliesById = linkedMapOf<String, ExportForumReply>()
            local.localReplies.forEach { r ->
                repliesById[r.id] = ExportForumReply(
                    id = r.id,
                    topicId = r.topicId,
                    content = r.content,
                    status = "LOCAL",
                    createdAtIso = formatIso(r.createdAtEpoch)
                )
            }
            cloudData?.replies?.forEach { r ->
                repliesById[r.id] = ExportForumReply(
                    id = r.id,
                    topicId = r.topicId,
                    content = r.content,
                    status = r.status,
                    createdAtIso = formatIso(r.createdAt?.toDate()?.time ?: nowMs)
                )
            }

            val recentlyViewed = local.recentlyViewed.map { item ->
                ExportRecentlyViewedItem(
                    id = item.id,
                    itemType = item.itemType,
                    title = item.title,
                    sourceName = item.sourceName,
                    viewedAtIso = formatIso(item.viewedTimestamp)
                )
            }

            val assistantHistory = assistantMsgs.map { msg ->
                ExportAssistantInteraction(
                    id = msg.id,
                    isUser = msg.isUser,
                    text = msg.text,
                    rating = msg.rating,
                    createdAtIso = formatIso(msg.timestamp)
                )
            }

            val blockedUsers = local.blockedUsers.map { blocked ->
                ExportBlockedUser(
                    userId = blocked.userId,
                    userName = blocked.userName,
                    blockedAtIso = formatIso(blocked.blockedTimestamp)
                )
            }

            val reportsById = linkedMapOf<String, ExportSubmittedReport>()
            local.reports.forEach { rep ->
                reportsById[rep.id] = ExportSubmittedReport(
                    id = rep.id,
                    targetId = rep.targetContentId,
                    contentType = rep.targetContentType,
                    reason = rep.reason,
                    status = rep.status,
                    createdAtIso = formatIso(rep.reportedTimestamp)
                )
            }
            cloudData?.reports?.forEach { rep ->
                reportsById[rep.id] = ExportSubmittedReport(
                    id = rep.id,
                    targetId = rep.targetId,
                    contentType = rep.contentType,
                    reason = rep.reason,
                    status = rep.status,
                    createdAtIso = formatIso(rep.createdAt?.toDate()?.time ?: nowMs)
                )
            }

            val bundle = UserDataExportBundle(
                exportedAtEpochMillis = nowMs,
                profile = profile,
                savedItems = savedById.values.toList(),
                eventLogs = logsById.values.toList(),
                forumTopics = topicsById.values.toList(),
                forumReplies = repliesById.values.toList(),
                recentlyViewed = recentlyViewed,
                assistantHistory = assistantHistory,
                blockedUsers = blockedUsers,
                submittedReports = reportsById.values.toList()
            )

            if (!bundle.hasExportablePersonalData()) {
                return@withContext GdprExportUiState.Empty(
                    format = format,
                    message = emptyDataMessage
                )
            }

            val serialized = UserDataExportSerializer.serialize(bundle, format)
            val stamp = FILE_STAMP_FORMATTER.format(Instant.ofEpochMilli(nowMs))
            val fileName = "archiefhub_gdpr_export_$stamp.${format.extension}"

            GdprExportUiState.Success(
                format = format,
                fileName = fileName,
                serializedContent = serialized,
                bundle = bundle
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GdprExportUiState.Error(
                format = format,
                message = e.localizedMessage ?: fallbackErrorMessage
            )
        }
    }

    private fun formatIso(epochMillis: Long): String {
        val safeMillis = epochMillis.coerceAtLeast(0L)
        return DateTimeFormatter.ISO_INSTANT
            .withZone(ZoneOffset.UTC)
            .format(Instant.ofEpochMilli(safeMillis))
    }

    companion object {
        private val FILE_STAMP_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").withZone(ZoneOffset.UTC)
    }
}
