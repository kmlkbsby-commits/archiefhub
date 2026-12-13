package com.example.domain.community

import java.util.Locale

data class LinkedFaqRef(
    val documentId: String,
    val title: String,
    val sourceUrl: String
)

data class KnowledgeBaseSuggestion(
    val documentId: String,
    val title: String,
    val sectionHeading: String,
    val institution: String,
    val snippet: String,
    val sourceUrl: String,
    val score: Double
) {
    fun toLinkedRef(): LinkedFaqRef = LinkedFaqRef(
        documentId = documentId,
        title = title,
        sourceUrl = sourceUrl
    )
}

object ForumFaqFormatter {
    private const val TAG_PREFIX = "[KB_REF|"
    private const val TAG_SUFFIX = "]"
    private const val STORAGE_DELIMITER = "\u001F"
    private const val RECORD_DELIMITER = "\u001E"

    data class ParsedTopicBody(
        val cleanContent: String,
        val refs: List<LinkedFaqRef>
    )

    fun encodeTopicContentWithRefs(rawContent: String, refs: List<LinkedFaqRef>): String {
        val clean = parseContentAndRefs(rawContent).cleanContent.trim()
        if (refs.isEmpty()) return clean
        val distinctRefs = refs.distinctBy { it.documentId }
        val lines = distinctRefs.joinToString("\n") { ref ->
            val safeId = sanitizeField(ref.documentId)
            val safeTitle = sanitizeField(ref.title)
            val safeUrl = sanitizeField(ref.sourceUrl)
            "$TAG_PREFIX$safeId|$safeTitle|$safeUrl$TAG_SUFFIX"
        }
        return if (clean.isBlank()) lines else "$clean\n\n$lines"
    }

    fun parseContentAndRefs(rawContent: String): ParsedTopicBody {
        if (rawContent.isBlank()) return ParsedTopicBody("", emptyList())
        val refs = mutableListOf<LinkedFaqRef>()
        val keptLines = mutableListOf<String>()
        rawContent.lines().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith(TAG_PREFIX) && trimmed.endsWith(TAG_SUFFIX)) {
                val inner = trimmed.removePrefix(TAG_PREFIX).removeSuffix(TAG_SUFFIX)
                val parts = inner.split("|", limit = 3)
                if (parts.size == 3 && parts[0].isNotBlank() && parts[2].isNotBlank()) {
                    refs.add(
                        LinkedFaqRef(
                            documentId = parts[0].trim(),
                            title = parts[1].trim().ifBlank { parts[0].trim() },
                            sourceUrl = parts[2].trim()
                        )
                    )
                }
            } else {
                keptLines.add(line)
            }
        }
        val cleanText = keptLines.joinToString("\n").trim()
        return ParsedTopicBody(cleanText, refs.distinctBy { it.documentId })
    }

    fun serializeRefsForStorage(refs: List<LinkedFaqRef>): String {
        if (refs.isEmpty()) return ""
        return refs.distinctBy { it.documentId }.joinToString(RECORD_DELIMITER) { ref ->
            listOf(
                sanitizeField(ref.documentId),
                sanitizeField(ref.title),
                sanitizeField(ref.sourceUrl)
            ).joinToString(STORAGE_DELIMITER)
        }
    }

    fun deserializeRefsFromStorage(raw: String): List<LinkedFaqRef> {
        if (raw.isBlank()) return emptyList()
        return raw.split(RECORD_DELIMITER)
            .mapNotNull { entry ->
                val parts = entry.split(STORAGE_DELIMITER, limit = 3)
                if (parts.size == 3 && parts[0].isNotBlank() && parts[2].isNotBlank()) {
                    LinkedFaqRef(
                        documentId = parts[0],
                        title = parts[1],
                        sourceUrl = parts[2]
                    )
                } else {
                    null
                }
            }
            .distinctBy { it.documentId }
    }

    private fun sanitizeField(input: String): String {
        return input.replace("|", "-")
            .replace(STORAGE_DELIMITER, " ")
            .replace(RECORD_DELIMITER, " ")
            .replace("\r", " ")
            .replace("\n", " ")
            .trim()
    }

    fun normalizeQueryForMatching(title: String, content: String): String {
        return "$title $content".trim().lowercase(Locale.ROOT)
    }
}
