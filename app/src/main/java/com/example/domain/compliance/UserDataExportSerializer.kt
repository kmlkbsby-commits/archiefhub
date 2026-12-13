package com.example.domain.compliance

import org.json.JSONArray
import org.json.JSONObject

object UserDataExportSerializer {

    fun serialize(bundle: UserDataExportBundle, format: ExportFormat): String {
        return when (format) {
            ExportFormat.JSON -> serializeToJson(bundle)
            ExportFormat.CSV -> serializeToCsv(bundle)
        }
    }

    fun serializeToJson(bundle: UserDataExportBundle): String {
        val root = JSONObject().apply {
            put("schemaVersion", bundle.schemaVersion)
            put("legalBasis", bundle.legalBasis)
            put("exportedAt", bundle.exportedAtIso)
            put("totalRecords", bundle.totalRecordCount)
            put("profile", JSONObject().apply {
                put("uid", bundle.profile.uid ?: JSONObject.NULL)
                put("displayName", bundle.profile.displayName ?: JSONObject.NULL)
                put("email", bundle.profile.email ?: JSONObject.NULL)
                put("institution", bundle.profile.institution ?: JSONObject.NULL)
                put("role", bundle.profile.role ?: JSONObject.NULL)
                put("isSignedIn", bundle.profile.isSignedIn)
                put("selectedCountryCode", bundle.profile.selectedCountryCode)
                put("selectedLanguageCode", bundle.profile.selectedLanguageCode)
                put("themeMode", bundle.profile.themeMode)
                put("quietHoursEnabled", bundle.profile.quietHoursEnabled)
                put("termsAccepted", bundle.profile.termsAccepted)
                put("acceptedTermsVersion", bundle.profile.acceptedTermsVersion ?: JSONObject.NULL)
                put("acceptedTermsAt", bundle.profile.acceptedTermsAtIso ?: JSONObject.NULL)
            })
            put("savedItems", JSONArray().apply {
                bundle.savedItems.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("itemType", item.itemType)
                        put("title", item.title)
                        put("summary", item.summary)
                        put("sourceName", item.sourceName)
                        put("sourceUrl", item.sourceUrl)
                        put("dateDisplay", item.dateDisplay)
                        put("category", item.category)
                        put("country", item.country)
                        put("rights", item.rights)
                        put("savedAt", item.savedAtIso)
                    })
                }
            })
            put("professionalEventLogs", JSONArray().apply {
                bundle.eventLogs.forEach { log ->
                    put(JSONObject().apply {
                        put("eventId", log.eventId)
                        put("eventTitle", log.eventTitle)
                        put("organizer", log.organizer)
                        put("eventDate", log.eventDateIso)
                        put("notes", log.notes)
                        put("keyTakeaways", log.keyTakeaways)
                        put("actionItems", log.actionItems)
                        put("updatedAt", log.updatedAtIso)
                    })
                }
            })
            put("forumTopics", JSONArray().apply {
                bundle.forumTopics.forEach { topic ->
                    put(JSONObject().apply {
                        put("id", topic.id)
                        put("channelId", topic.channelId)
                        put("title", topic.title)
                        put("content", topic.content)
                        put("status", topic.status)
                        put("repliesCount", topic.repliesCount)
                        put("likesCount", topic.likesCount)
                        put("createdAt", topic.createdAtIso)
                    })
                }
            })
            put("forumReplies", JSONArray().apply {
                bundle.forumReplies.forEach { reply ->
                    put(JSONObject().apply {
                        put("id", reply.id)
                        put("topicId", reply.topicId)
                        put("content", reply.content)
                        put("status", reply.status)
                        put("createdAt", reply.createdAtIso)
                    })
                }
            })
            put("recentlyViewed", JSONArray().apply {
                bundle.recentlyViewed.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("itemType", item.itemType)
                        put("title", item.title)
                        put("sourceName", item.sourceName)
                        put("viewedAt", item.viewedAtIso)
                    })
                }
            })
            put("assistantHistory", JSONArray().apply {
                bundle.assistantHistory.forEach { msg ->
                    put(JSONObject().apply {
                        put("id", msg.id)
                        put("sender", if (msg.isUser) "USER" else "ASSISTANT")
                        put("text", msg.text)
                        put("rating", msg.rating)
                        put("createdAt", msg.createdAtIso)
                    })
                }
            })
            put("blockedUsers", JSONArray().apply {
                bundle.blockedUsers.forEach { blocked ->
                    put(JSONObject().apply {
                        put("userId", blocked.userId)
                        put("userName", blocked.userName)
                        put("blockedAt", blocked.blockedAtIso)
                    })
                }
            })
            put("submittedReports", JSONArray().apply {
                bundle.submittedReports.forEach { report ->
                    put(JSONObject().apply {
                        put("id", report.id)
                        put("targetId", report.targetId)
                        put("contentType", report.contentType)
                        put("reason", report.reason)
                        put("status", report.status)
                        put("createdAt", report.createdAtIso)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun serializeToCsv(bundle: UserDataExportBundle): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(
            "section,record_id,title_or_key,category_or_channel,content_or_value,source_or_target,status_or_rating,timestamp_iso"
        )

        fun appendRow(
            section: String,
            id: String,
            titleOrKey: String,
            categoryOrChannel: String,
            contentOrValue: String,
            sourceOrTarget: String,
            statusOrRating: String,
            timestampIso: String
        ) {
            sb.append(csvCell(section)).append(',')
                .append(csvCell(id)).append(',')
                .append(csvCell(titleOrKey)).append(',')
                .append(csvCell(categoryOrChannel)).append(',')
                .append(csvCell(contentOrValue)).append(',')
                .append(csvCell(sourceOrTarget)).append(',')
                .append(csvCell(statusOrRating)).append(',')
                .append(csvCell(timestampIso)).append('\n')
        }

        val p = bundle.profile
        appendRow(
            section = "profile",
            id = p.uid ?: "guest",
            titleOrKey = p.displayName.orEmpty(),
            categoryOrChannel = "${p.selectedCountryCode}/${p.selectedLanguageCode}",
            contentOrValue = "email=${p.email.orEmpty()};institution=${p.institution.orEmpty()};theme=${p.themeMode};quietHours=${p.quietHoursEnabled};termsAccepted=${p.termsAccepted};termsVersion=${p.acceptedTermsVersion.orEmpty()}",
            sourceOrTarget = p.role.orEmpty(),
            statusOrRating = if (p.isSignedIn) "SIGNED_IN" else "GUEST",
            timestampIso = p.acceptedTermsAtIso ?: bundle.exportedAtIso
        )

        bundle.savedItems.forEach { item ->
            appendRow(
                section = "saved_item",
                id = item.id,
                titleOrKey = item.title,
                categoryOrChannel = "${item.itemType}:${item.category}",
                contentOrValue = item.summary,
                sourceOrTarget = item.sourceUrl.ifBlank { item.sourceName },
                statusOrRating = item.rights,
                timestampIso = item.savedAtIso
            )
        }

        bundle.eventLogs.forEach { log ->
            val combined = buildString {
                if (log.notes.isNotBlank()) append("Notes: ").append(neutralizeFormulaPrefix(log.notes))
                if (log.keyTakeaways.isNotBlank()) {
                    if (isNotEmpty()) append(" | ")
                    append("Takeaways: ").append(neutralizeFormulaPrefix(log.keyTakeaways))
                }
                if (log.actionItems.isNotBlank()) {
                    if (isNotEmpty()) append(" | ")
                    append("Actions: ").append(neutralizeFormulaPrefix(log.actionItems))
                }
            }
            appendRow(
                section = "event_log",
                id = log.eventId,
                titleOrKey = log.eventTitle,
                categoryOrChannel = "EVENT_LOG",
                contentOrValue = combined,
                sourceOrTarget = log.organizer,
                statusOrRating = log.eventDateIso,
                timestampIso = log.updatedAtIso
            )
        }

        bundle.forumTopics.forEach { topic ->
            appendRow(
                section = "forum_topic",
                id = topic.id,
                titleOrKey = topic.title,
                categoryOrChannel = topic.channelId,
                contentOrValue = topic.content,
                sourceOrTarget = "replies=${topic.repliesCount};likes=${topic.likesCount}",
                statusOrRating = topic.status,
                timestampIso = topic.createdAtIso
            )
        }

        bundle.forumReplies.forEach { reply ->
            appendRow(
                section = "forum_reply",
                id = reply.id,
                titleOrKey = "Reply to ${reply.topicId}",
                categoryOrChannel = reply.topicId,
                contentOrValue = reply.content,
                sourceOrTarget = reply.topicId,
                statusOrRating = reply.status,
                timestampIso = reply.createdAtIso
            )
        }

        bundle.recentlyViewed.forEach { item ->
            appendRow(
                section = "recently_viewed",
                id = item.id,
                titleOrKey = item.title,
                categoryOrChannel = item.itemType,
                contentOrValue = "",
                sourceOrTarget = item.sourceName,
                statusOrRating = "VIEWED",
                timestampIso = item.viewedAtIso
            )
        }

        bundle.assistantHistory.forEach { msg ->
            appendRow(
                section = "assistant_message",
                id = msg.id,
                titleOrKey = if (msg.isUser) "USER_QUERY" else "ASSISTANT_ANSWER",
                categoryOrChannel = "ASSISTANT",
                contentOrValue = msg.text,
                sourceOrTarget = "",
                statusOrRating = msg.rating,
                timestampIso = msg.createdAtIso
            )
        }

        bundle.blockedUsers.forEach { blocked ->
            appendRow(
                section = "blocked_user",
                id = blocked.userId,
                titleOrKey = blocked.userName,
                categoryOrChannel = "MODERATION",
                contentOrValue = "",
                sourceOrTarget = blocked.userId,
                statusOrRating = "BLOCKED",
                timestampIso = blocked.blockedAtIso
            )
        }

        bundle.submittedReports.forEach { report ->
            appendRow(
                section = "submitted_report",
                id = report.id,
                titleOrKey = report.contentType,
                categoryOrChannel = report.contentType,
                contentOrValue = report.reason,
                sourceOrTarget = report.targetId,
                statusOrRating = report.status,
                timestampIso = report.createdAtIso
            )
        }

        return sb.toString()
    }

    private fun neutralizeFormulaPrefix(raw: String): String {
        if (raw.isEmpty()) return raw
        val trimmedStart = raw.trimStart()
        val firstChar = raw[0]
        val firstTrimmed = trimmedStart.firstOrNull()
        return if (firstChar in charArrayOf('=', '+', '-', '@', '\t', '\r') ||
            (firstTrimmed != null && firstTrimmed in charArrayOf('=', '+', '-', '@'))
        ) {
            "'$raw"
        } else {
            raw
        }
    }

    /**
     * RFC-4180 CSV cell escaping + spreadsheet formula-injection neutralization (=, +, -, @, tab, CR).
     */
    internal fun csvCell(raw: String): String {
        val sanitized = neutralizeFormulaPrefix(raw)
        val escaped = sanitized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
