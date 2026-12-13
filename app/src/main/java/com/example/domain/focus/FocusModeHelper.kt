package com.example.domain.focus

import com.example.data.model.DossierItem
import com.example.data.model.NewsItem
import java.time.LocalTime

object FocusModeHelper {
    // Real archival domain categories present across NewsItems & Dossiers (no mock tags)
    val SUPPORTED_TOPICS: List<String> = listOf(
        "Wetgeving & Beleid",
        "AI & OCR/HTR",
        "Digitaal Bewaren",
        "Metadata & Linked Data",
        "Standaarden & Beleid",
        "Digitalisering"
    )

    private val QUIET_START: LocalTime = LocalTime.of(22, 0)
    private val QUIET_END: LocalTime = LocalTime.of(7, 0)

    fun isWithinQuietHours(now: LocalTime = LocalTime.now()): Boolean {
        return !now.isBefore(QUIET_START) || now.isBefore(QUIET_END)
    }

    fun shouldDeferBackgroundSync(
        quietHoursEnabled: Boolean,
        now: LocalTime = LocalTime.now()
    ): Boolean {
        return quietHoursEnabled && isWithinQuietHours(now)
    }

    fun isFocusFilteringActive(focusModeEnabled: Boolean, selectedTopics: Set<String>): Boolean {
        return focusModeEnabled && selectedTopics.isNotEmpty()
    }

    fun filterNewsByFocus(
        items: List<NewsItem>,
        focusModeEnabled: Boolean,
        selectedTopics: Set<String>
    ): List<NewsItem> {
        if (!isFocusFilteringActive(focusModeEnabled, selectedTopics)) return items
        val normalizedTopics = selectedTopics.map { it.trim().lowercase() }.toSet()
        return items.filter { news ->
            val cat = news.category.trim().lowercase()
            normalizedTopics.any { topic ->
                cat == topic ||
                    cat.contains(topic) ||
                    topic.contains(cat) ||
                    matchesTopicKeywords(topic, "${news.title} ${news.summary} ${news.category}")
            }
        }
    }

    fun filterDossiersByFocus(
        dossiers: List<DossierItem>,
        focusModeEnabled: Boolean,
        selectedTopics: Set<String>
    ): List<DossierItem> {
        if (!isFocusFilteringActive(focusModeEnabled, selectedTopics)) return dossiers
        val normalizedTopics = selectedTopics.map { it.trim().lowercase() }.toSet()
        return dossiers.filter { dossier ->
            val haystack = "${dossier.title} ${dossier.subtitle} ${dossier.summary}"
            normalizedTopics.any { topic -> matchesTopicKeywords(topic, haystack) }
        }
    }

    private fun matchesTopicKeywords(normalizedTopic: String, haystackRaw: String): Boolean {
        val haystack = haystackRaw.lowercase()
        val tokens = when {
            normalizedTopic.contains("wetgeving") -> listOf("archiefwet", "wetgeving", "beleid", "avg", "gdpr", "woo", "privacy", "kader")
            normalizedTopic.contains("ai") || normalizedTopic.contains("ocr") -> listOf("ai", "htr", "ocr", "transkript", "herkenning", "gemini", "handwritten")
            normalizedTopic.contains("bewaren") -> listOf("duurzaam", "bewaren", "e-depot", "oais", "preservatie", "preservering", "premis", "erfgoed")
            normalizedTopic.contains("metadata") || normalizedTopic.contains("linked") -> listOf("metadata", "mdto", "linked", "lod", "sparql", "oai-pmh", "pid", "isad")
            normalizedTopic.contains("standaard") -> listOf("standaard", "nora", "mdto", "oais", "duto", "norm", "richtlijn")
            normalizedTopic.contains("digitalisering") -> listOf("digitalisering", "iiif", "scan", "beeldbank", "collectie")
            else -> listOf(normalizedTopic)
        }
        return tokens.any { token ->
            if (token.length <= 4 && !token.contains(" ") && !token.contains("-")) {
                Regex("\\b${Regex.escape(token)}\\b").containsMatchIn(haystack)
            } else {
                haystack.contains(token)
            }
        }
    }
}
