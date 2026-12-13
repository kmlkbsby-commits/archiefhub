package com.example

import com.example.data.model.DossierItem
import com.example.data.model.NewsItem
import com.example.data.rag.LocalRagEngine
import com.example.data.repository.AiAssistantRepository
import com.example.domain.community.ForumFaqFormatter
import com.example.domain.community.LinkedFaqRef
import com.example.domain.focus.FocusModeHelper
import com.example.util.AppStrings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ProductionAuditAndWiringTest {

    @Test
    fun focusModeHelperFiltersByTopicAndEvaluatesQuietHoursBoundaries() {
        // Quiet hours boundary checks (22:00 - 07:00)
        assertFalse(FocusModeHelper.isWithinQuietHours(LocalTime.of(21, 59)))
        assertTrue(FocusModeHelper.isWithinQuietHours(LocalTime.of(22, 0)))
        assertTrue(FocusModeHelper.isWithinQuietHours(LocalTime.of(2, 30)))
        assertTrue(FocusModeHelper.isWithinQuietHours(LocalTime.of(6, 59)))
        assertFalse(FocusModeHelper.isWithinQuietHours(LocalTime.of(7, 0)))

        assertFalse(FocusModeHelper.shouldDeferBackgroundSync(false, LocalTime.of(23, 0)))
        assertTrue(FocusModeHelper.shouldDeferBackgroundSync(true, LocalTime.of(23, 0)))
        assertFalse(FocusModeHelper.shouldDeferBackgroundSync(true, LocalTime.of(14, 0)))

        val newsHtr = NewsItem(
            id = "n_htr",
            title = "Handwritten Text Recognition update voor notariele archieven",
            summary = "Nieuw HTR-model met provenance-metadata.",
            fullSummary = "Uitgebreide HTR-evaluatie.",
            sourceName = "Nationaal Archief",
            sourceUrl = "https://www.nationaalarchief.nl/htr",
            publishedDate = "2026-12-01",
            countryCode = "NL",
            languageCode = "nl",
            category = "AI & OCR/HTR",
            rights = "CC0",
            verificationDate = "2026-12-01"
        )
        val newsOais = NewsItem(
            id = "n_oais",
            title = "Duurzame e-depot migratie conform OAIS",
            summary = "AIP-validatie in regionaal archief.",
            fullSummary = "Preserveringsbeleid voor digitale bestanden.",
            sourceName = "KVAN",
            sourceUrl = "https://www.kvan.nl/edepot",
            publishedDate = "2026-12-01",
            countryCode = "NL",
            languageCode = "nl",
            category = "Digitaal Bewaren",
            rights = "CC BY 4.0",
            verificationDate = "2026-12-01"
        )
        val news = listOf(newsHtr, newsOais)

        // Inactive focus mode returns all items
        assertEquals(2, FocusModeHelper.filterNewsByFocus(news, false, setOf("AI & OCR/HTR")).size)

        // Active focus mode with selected topics narrows strictly
        val htrFiltered = FocusModeHelper.filterNewsByFocus(news, true, setOf("AI & OCR/HTR"))
        assertEquals(listOf("n_htr"), htrFiltered.map { it.id })

        val oaisFiltered = FocusModeHelper.filterNewsByFocus(news, true, setOf("Digitaal Bewaren"))
        assertEquals(listOf("n_oais"), oaisFiltered.map { it.id })

        val dossierLaw = DossierItem(
            id = "d_law",
            title = "Archiefwet herziening 2026",
            subtitle = "Overbrengingstermijn en openbaarheid",
            expertReviewer = "Nationaal Archief",
            summary = "Wettelijke kaders voor overbrenging en AVG.",
            keyPoints = listOf("10 jaar termijn"),
            sources = listOf("https://www.nationaalarchief.nl/"),
            publishedDate = "2026-11-15"
        )
        val dossierOais = DossierItem(
            id = "d_oais",
            title = "E-depot en OAIS ISO 14721",
            subtitle = "Fixity en PREMIS",
            expertReviewer = "DPC",
            summary = "Duurzame preservatie van digitale archiefbescheiden.",
            keyPoints = listOf("SIP/AIP/DIP"),
            sources = listOf("https://www.dpconline.org/"),
            publishedDate = "2026-11-10"
        )

        val filteredDossiers = FocusModeHelper.filterDossiersByFocus(
            dossiers = listOf(dossierLaw, dossierOais),
            focusModeEnabled = true,
            selectedTopics = setOf("Wetgeving & Beleid")
        )
        assertEquals(listOf("d_law"), filteredDossiers.map { it.id })
    }

    @Test
    fun forumFaqFormatterEncodesDecodesAndSerializesRefsLosslessly() {
        val refs = listOf(
            LinkedFaqRef(
                documentId = "kb_mdto",
                title = "MDTO | Metadatastandaard",
                sourceUrl = "https://www.nationaalarchief.nl/mdto"
            ),
            LinkedFaqRef(
                documentId = "kb_oais",
                title = "OAIS ISO 14721",
                sourceUrl = "https://www.dpconline.org/digipres/guidance-and-good-practice"
            )
        )
        val rawBody = "Hoe koppelen we MDTO-bestanden aan een OAIS AIP?"
        val encoded = ForumFaqFormatter.encodeTopicContentWithRefs(rawBody, refs)

        assertTrue(encoded.contains("[KB_REF|kb_mdto|"))
        assertTrue(encoded.contains("[KB_REF|kb_oais|"))

        val parsed = ForumFaqFormatter.parseContentAndRefs(encoded)
        assertEquals(rawBody, parsed.cleanContent)
        assertEquals(2, parsed.refs.size)
        assertEquals("kb_mdto", parsed.refs[0].documentId)
        assertEquals("MDTO - Metadatastandaard", parsed.refs[0].title)
        assertEquals("https://www.nationaalarchief.nl/mdto", parsed.refs[0].sourceUrl)

        val storageRaw = ForumFaqFormatter.serializeRefsForStorage(parsed.refs)
        val restored = ForumFaqFormatter.deserializeRefsFromStorage(storageRaw)
        assertEquals(parsed.refs, restored)
    }

    @Test
    fun aiAssistantRepositoryRetrievesGroundedKbSuggestionsForCommunity() = runBlocking {
        val repo = AiAssistantRepository(
            database = null,
            localRagEngine = LocalRagEngine(ragChunkDao = null)
        )
        val chunks = repo.retrieveRagContext(
            question = "Wat zijn de richtlijnen voor OAIS en MDTO bij overbrenging?",
            topK = 5
        )
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.all { it.documentId.isNotBlank() && it.sourceUrl.startsWith("https://") })
        assertTrue(chunks.any {
            it.documentTitle.contains("OAIS", ignoreCase = true) ||
                it.documentTitle.contains("MDTO", ignoreCase = true) ||
                it.content.contains("OAIS", ignoreCase = true) ||
                it.content.contains("MDTO", ignoreCase = true)
        })
    }

    @Test
    fun appStringsExposesFocusAndFaqTranslationsInAllFiveLanguages() {
        val langs = listOf("nl", "en", "de", "fr", "es")
        val titles = langs.map { code ->
            val bundle = AppStrings.get(code).focusFaq
            assertTrue(bundle.focusModeTitle.isNotBlank())
            assertTrue(bundle.quietHoursActiveBadge.isNotBlank())
            assertTrue(bundle.faqSuggestionsTitle.isNotBlank())
            assertTrue(bundle.faqAttachBtn.isNotBlank())
            bundle.focusModeTitle
        }.toSet()
        assertTrue(titles.size >= 4)
    }
}
