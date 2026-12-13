package com.example.domain.rag

data class RagSection(
    val heading: String,
    val body: String
)

data class RagSourceDocument(
    val documentId: String,
    val documentTitle: String,
    val institution: String,
    val sourceUrl: String,
    val languageCode: String,
    val sections: List<RagSection>
)

data class TextChunk(
    val chunkId: String,
    val documentId: String,
    val documentTitle: String,
    val sectionHeading: String,
    val institution: String,
    val sourceUrl: String,
    val languageCode: String,
    val content: String
)

/**
 * Deterministic sentence-aware overlapping text chunker for archival standards and harvested records.
 */
object ArchivalTextChunker {

    fun chunkDocument(
        doc: RagSourceDocument,
        maxChunkChars: Int = 440,
        overlapChars: Int = 80
    ): List<TextChunk> {
        val safeMax = maxChunkChars.coerceAtLeast(120)
        val safeOverlap = overlapChars.coerceIn(0, safeMax / 2)
        val chunks = mutableListOf<TextChunk>()
        var globalIdx = 0

        for (section in doc.sections) {
            val cleanHeading = section.heading.trim()
            val cleanBody = section.body.replace(Regex("\\s+"), " ").trim()
            if (cleanBody.isBlank()) continue

            val segments = splitIntoParagraphWindows(cleanBody, safeMax, safeOverlap)
            for (seg in segments) {
                val decoratedContent = if (cleanHeading.isNotBlank()) {
                    "$cleanHeading: $seg"
                } else {
                    seg
                }
                chunks.add(
                    TextChunk(
                        chunkId = "${doc.documentId}_c${globalIdx++}",
                        documentId = doc.documentId,
                        documentTitle = doc.documentTitle,
                        sectionHeading = cleanHeading.ifBlank { doc.documentTitle },
                        institution = doc.institution,
                        sourceUrl = doc.sourceUrl,
                        languageCode = doc.languageCode,
                        content = decoratedContent
                    )
                )
            }
        }
        return chunks
    }

    internal fun splitIntoParagraphWindows(
        text: String,
        maxChunkChars: Int,
        overlapChars: Int
    ): List<String> {
        if (text.length <= maxChunkChars) return listOf(text)

        val sentences = text.split(Regex("(?<=[.!?;:])\\s+")).filter { it.isNotBlank() }
        if (sentences.size <= 1) {
            return sliceByWordBoundary(text, maxChunkChars, overlapChars)
        }

        val windows = mutableListOf<String>()
        val current = StringBuilder()

        for (sentence in sentences) {
            if (sentence.length > maxChunkChars) {
                if (current.isNotEmpty()) {
                    windows.add(current.toString().trim())
                    current.clear()
                }
                windows.addAll(sliceByWordBoundary(sentence, maxChunkChars, overlapChars))
                continue
            }

            if (current.isNotEmpty() && current.length + 1 + sentence.length > maxChunkChars) {
                val flushed = current.toString().trim()
                windows.add(flushed)
                val overlapSeed = flushed.takeLast(overlapChars)
                    .substringAfter(' ', missingDelimiterValue = "")
                    .trim()
                current.clear()
                if (overlapSeed.isNotBlank() && overlapSeed.length + 1 + sentence.length <= maxChunkChars) {
                    current.append(overlapSeed).append(' ')
                }
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
        }

        if (current.isNotEmpty()) {
            windows.add(current.toString().trim())
        }
        return windows.distinct()
    }

    private fun sliceByWordBoundary(
        text: String,
        maxChunkChars: Int,
        overlapChars: Int
    ): List<String> {
        val result = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = (start + maxChunkChars).coerceAtMost(text.length)
            if (end < text.length) {
                val lastSpace = text.lastIndexOf(' ', end)
                if (lastSpace > start + (maxChunkChars / 2)) {
                    end = lastSpace
                }
            }
            val slice = text.substring(start, end).trim()
            if (slice.isNotBlank()) result.add(slice)
            if (end >= text.length) break
            val nextStart = (end - overlapChars).coerceAtLeast(start + 1)
            start = nextStart
        }
        return result
    }
}
