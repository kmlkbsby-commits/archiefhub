package com.example.data.repository

import android.util.Log
import com.example.data.local.ArchiefDatabase
import com.example.data.local.AssistantMessageEntity
import com.example.data.model.ArchiveRecord
import com.example.data.model.AssistantMessage
import com.example.data.model.Citation
import com.example.data.model.DossierItem
import com.example.data.model.NewsItem
import com.example.data.rag.LocalRagEngine
import com.example.data.rag.RetrievedRagChunk
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class AiArticleSummary(
    val executiveSummary: String,
    val keyTakeaways: List<String>,
    val archivalStandard: String,
    val practicalAdvice: String
)

data class AssistantGroundingSource(
    val title: String,
    val institution: String,
    val date: String,
    val url: String,
    val excerpt: String
)

data class EvaluatedAssistantResponse(
    val displayText: String,
    val citations: List<Citation>,
    val isRefused: Boolean,
    val redirectInstitutions: List<Citation>
)

@Singleton
class AiAssistantRepository @Inject constructor(
    private val database: ArchiefDatabase?,
    private val localRagEngine: LocalRagEngine?
) {
    constructor(database: ArchiefDatabase? = null) : this(
        database = database,
        localRagEngine = LocalRagEngine(database?.ragChunkDao())
    )

    private val assistantDao = database?.assistantDao()
    private val inMemoryMessages = MutableStateFlow<List<AssistantMessage>>(emptyList())

    suspend fun retrieveRagContext(
        question: String,
        news: List<NewsItem> = emptyList(),
        records: List<ArchiveRecord> = emptyList(),
        topK: Int = 4
    ): List<RetrievedRagChunk> {
        val engine = localRagEngine ?: return emptyList()
        engine.ensureStandardsIndexed()
        if (news.isNotEmpty()) {
            engine.indexNewsItems(news)
        }
        if (records.isNotEmpty()) {
            engine.indexArchiveRecords(records)
        }
        return engine.retrieveTopK(question, topK = topK)
    }

    fun buildGroundingWithRag(
        question: String,
        news: List<NewsItem>,
        dossiers: List<DossierItem>,
        records: List<ArchiveRecord>,
        ragChunks: List<RetrievedRagChunk>
    ): List<AssistantGroundingSource> {
        val ragSources = ragChunks.map { chunk ->
            AssistantGroundingSource(
                title = "${chunk.documentTitle} — ${chunk.sectionHeading}",
                institution = chunk.institution,
                date = "RAG ${(chunk.similarityScore * 100).toInt()}%",
                url = chunk.sourceUrl,
                excerpt = chunk.content.take(320)
            )
        }
        val directSources = buildGroundingSources(
            question = question,
            news = news,
            dossiers = dossiers,
            records = records,
            maxSources = 4
        )
        return (ragSources + directSources)
            .distinctBy { it.url + "|" + it.title }
            .take(6)
    }

    companion object {
        private const val TAG = "AiAssistantRepo"
        const val MODEL_NAME = "gemini-3.8-flash"
        private const val TIMEOUT_MS = 60_000L
        const val REFUSE_MARKER = "[REFUSE]"

        private const val SYSTEM_PROMPT = """
            You are Archief-Assistent, an authoritative archival science, records management, and cultural heritage assistant built into ArchiefHub.
            Strict Refuse-or-Cite rules:
            1. Respond strictly in the user's requested language (Dutch 'nl', English 'en', German 'de', French 'fr', or Spanish 'es').
            2. Ground answers ONLY in authentic archival standards and legislation (OAIS ISO 14721, ISAD(G), ISAAR(CPF), Records in Contexts RiC, PREMIS, Dublin Core, Europeana Data Model EDM, MDTO, AVG/GDPR Art. 89, Dutch Archiefwet, HTR/AI provenance ethics) or the verified [VERIFIED CONTEXT] records provided in the prompt.
            3. Every factual claim must cite a verified source URL inline using [SOURCE: <exact_url>] from either the verified context or the official portals listed below.
            4. REFUSE WHEN EVIDENCE IS MISSING: If the user asks about unknown private dossiers, unverified inventory/call numbers, unprovided dates, fabricated facts, non-archival topics, or questions you cannot verify strictly from authentic archival standards or the provided [VERIFIED CONTEXT], DO NOT GUESS OR INVENT. Start your response with the exact token [REFUSE] followed by a brief, polite explanation in the requested language stating that verified evidence is not available in the current sources and recommending verification at the official archival institution.
            5. Official portals allowed for citation/redirection:
               - https://www.nationaalarchief.nl/ (Nationaal Archief, Archiefwet, MDTO)
               - https://www.dpconline.org/digipres/guidance-and-good-practice (DPC, OAIS ISO 14721, Digital Preservation)
               - https://www.ica.org/ (ICA, ISAD(G), ISAAR(CPF), RiC)
               - https://netwerkdigitaalerfgoed.nl/ (NDE, Linked Data, Termennetwerk)
               - https://pro.europeana.eu/page/edm-documentation (Europeana EDM, IIIF)
               - https://www.kvan.nl/ (KVAN, AVG Art. 89, HTR ethics)
               - https://francearchives.gouv.fr/ (FranceArchives)
               - https://pares.cultura.gob.es/ (PARES)
               - https://www.bundesarchiv.de/ (Bundesarchiv)
               - https://www.nationalarchives.gov.uk/ (The National Archives UK)
        """

        val VERIFIED_STANDARDS_CATALOG: List<Pair<List<String>, Citation>> = listOf(
            listOf("nationaal archief", "archiefwet", "mdto", "overbrenging", "nl", "bewaartermijn") to Citation(
                title = "Nationaal Archief — Kennisbank & Wetgeving",
                institution = "Nationaal Archief (Den Haag)",
                date = "Officieel portaal",
                url = "https://www.nationaalarchief.nl/"
            ),
            listOf("oais", "iso 14721", "e-depot", "bitcurator", "preserv", "dpc", "sip", "aip", "dip", "premis", "fixity") to Citation(
                title = "Digital Preservation Handbook (OAIS / ISO 14721)",
                institution = "Digital Preservation Coalition (DPC)",
                date = "Standaard",
                url = "https://www.dpconline.org/digipres/guidance-and-good-practice"
            ),
            listOf("isad", "ric", "ica", "isaar", "archiefbeschrij", "records in contexts") to Citation(
                title = "ICA Standards — ISAD(G) & Records in Contexts",
                institution = "International Council on Archives (ICA)",
                date = "Internationaal",
                url = "https://www.ica.org/"
            ),
            listOf("nde", "linked data", "termennetwerk", "uri", "rdf") to Citation(
                title = "Netwerk Digitaal Erfgoed — Referentiearchitectuur",
                institution = "NDE",
                date = "Architectuur",
                url = "https://netwerkdigitaalerfgoed.nl/"
            ),
            listOf("europeana", "edm", "dublin core", "iiif", "oai-pmh", "oai_dc") to Citation(
                title = "Europeana Data Model (EDM) Documentation",
                institution = "Europeana Pro",
                date = "Standaard",
                url = "https://pro.europeana.eu/page/edm-documentation"
            ),
            listOf("kvan", "avg", "gdpr", "openbaar", "verordening", "htr", "ocr", "provenance", "rgpd") to Citation(
                title = "KVAN — Kennisnetwerk & Beroepsethiek",
                institution = "KVAN / KIA",
                date = "Vakorganisatie",
                url = "https://www.kvan.nl/"
            ),
            listOf("france", "siaf", "francearchives") to Citation(
                title = "FranceArchives (SIAF)",
                institution = "Archives de France",
                date = "Nationaal portaal",
                url = "https://francearchives.gouv.fr/"
            ),
            listOf("pares", "spaan", "espana", "españa") to Citation(
                title = "PARES — Portal de Archivos Españoles",
                institution = "Ministerio de Cultura",
                date = "Nationaal portaal",
                url = "https://pares.cultura.gob.es/"
            ),
            listOf("bundesarchiv", "deutsch") to Citation(
                title = "Das Bundesarchiv",
                institution = "Bundesarchiv Deutschland",
                date = "Federaal portaal",
                url = "https://www.bundesarchiv.de/"
            ),
            listOf("national archives", "kew", "pronom", "droid") to Citation(
                title = "The National Archives (UK) Guidance",
                institution = "The National Archives",
                date = "Officieel portaal",
                url = "https://www.nationalarchives.gov.uk/"
            )
        )

        val DEFAULT_OFFICIAL_REDIRECTS: List<Citation> = listOf(
            Citation(
                title = "Nationaal Archief Kennisbank",
                institution = "Nationaal Archief (Den Haag)",
                date = "Officieel portaal",
                url = "https://www.nationaalarchief.nl/"
            ),
            Citation(
                title = "KVAN Kennisnetwerk Informatie en Archief",
                institution = "KVAN / KIA",
                date = "Vakorganisatie",
                url = "https://www.kvan.nl/"
            ),
            Citation(
                title = "International Council on Archives (ICA)",
                institution = "ICA",
                date = "Standaardportaal",
                url = "https://www.ica.org/"
            )
        )

        fun buildGroundingSources(
            question: String,
            news: List<NewsItem>,
            dossiers: List<DossierItem>,
            records: List<ArchiveRecord>,
            maxSources: Int = 6
        ): List<AssistantGroundingSource> {
            val tokens = question.lowercase()
                .split(Regex("[^\\p{L}\\p{Nd}]+"))
                .filter { it.length >= 3 }
                .toSet()

            fun score(text: String): Int {
                if (tokens.isEmpty()) return 0
                val lower = text.lowercase()
                return tokens.count { lower.contains(it) }
            }

            val candidates = buildList {
                records.forEach { rec ->
                    add(
                        score("${rec.title} ${rec.institution} ${rec.collectionName} ${rec.description}") to
                            AssistantGroundingSource(
                                title = rec.title,
                                institution = rec.institution,
                                date = rec.datePeriod,
                                url = rec.persistentUrl,
                                excerpt = rec.description.take(260)
                            )
                    )
                }
                dossiers.forEach { dos ->
                    add(
                        score("${dos.title} ${dos.subtitle} ${dos.summary}") to
                            AssistantGroundingSource(
                                title = dos.title,
                                institution = dos.expertReviewer,
                                date = dos.publishedDate,
                                url = "https://www.nationaalarchief.nl/",
                                excerpt = dos.summary.take(260)
                            )
                    )
                }
                news.forEach { item ->
                    add(
                        score("${item.title} ${item.sourceName} ${item.summary}") to
                            AssistantGroundingSource(
                                title = item.title,
                                institution = item.sourceName,
                                date = item.publishedDate,
                                url = item.sourceUrl,
                                excerpt = item.summary.take(240)
                            )
                    )
                }
            }

            return candidates
                .filter { it.first > 0 }
                .sortedByDescending { it.first }
                .map { it.second }
                .distinctBy { it.url + it.title }
                .take(maxSources)
        }
    }

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
                maxOutputTokens = 1400
            },
            systemInstruction = content {
                text(SYSTEM_PROMPT.trimIndent())
            }
        )
    }

    private val summarySchema by lazy {
        Schema.obj(
            properties = mapOf(
                "executiveSummary" to Schema.string(
                    description = "Concise 2-3 sentence summary of the archival article in the requested language."
                ),
                "keyTakeaways" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 4 concise bullet takeaways relevant to archivists and heritage professionals."
                ),
                "archivalStandard" to Schema.string(
                    description = "Primary standard, legislation, or framework referenced (e.g., OAIS, MDTO, EDM, Archiefwet, AVG Art. 89)."
                ),
                "practicalAdvice" to Schema.string(
                    description = "1-2 sentences of practical guidance for heritage institutions or researchers."
                )
            )
        )
    }

    private val summaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = summarySchema
            }
        )
    }

    val messagesFlow: Flow<List<AssistantMessage>> = if (assistantDao != null) {
        assistantDao.getAllMessages().map { entities ->
            entities.map { entity ->
                AssistantMessage(
                    id = entity.id,
                    isUser = entity.isUser,
                    text = entity.text,
                    citations = parseCitations(entity.citationsRaw),
                    rating = entity.rating,
                    isUncertain = entity.isUncertain,
                    redirectInstitutions = parseCitations(entity.redirectInstitutionsRaw),
                    timestamp = entity.timestamp
                )
            }
        }
    } else {
        inMemoryMessages
    }

    suspend fun saveUserMessage(text: String): AssistantMessage {
        val msg = AssistantMessage(
            id = "msg_u_${UUID.randomUUID()}",
            isUser = true,
            text = text
        )
        persistMessage(msg)
        return msg
    }

    suspend fun saveAssistantMessage(
        text: String,
        citations: List<Citation>,
        isRefused: Boolean = false,
        redirectInstitutions: List<Citation> = emptyList()
    ): AssistantMessage {
        val msg = AssistantMessage(
            id = "msg_a_${UUID.randomUUID()}",
            isUser = false,
            text = text,
            citations = citations,
            isUncertain = isRefused,
            redirectInstitutions = redirectInstitutions
        )
        persistMessage(msg)
        return msg
    }

    fun streamAssistantResponse(
        question: String,
        languageCode: String,
        history: List<AssistantMessage>,
        groundingSources: List<AssistantGroundingSource> = emptyList()
    ): Flow<String> = flow {
        val langName = when (languageCode.lowercase()) {
            "en" -> "English"
            "de" -> "German (Deutsch)"
            "fr" -> "French (Français)"
            "es" -> "Spanish (Español)"
            else -> "Dutch (Nederlands)"
        }

        val chatHistory = history
            .filter { it.text.isNotBlank() }
            .takeLast(8)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val contextBlock = if (groundingSources.isNotEmpty()) {
            buildString {
                appendLine("[VERIFIED CONTEXT]")
                groundingSources.forEachIndexed { idx, src ->
                    appendLine("${idx + 1}. ${src.title} | ${src.institution} (${src.date}) | URL: ${src.url}")
                    if (src.excerpt.isNotBlank()) {
                        appendLine("   Excerpt: ${src.excerpt}")
                    }
                }
            }
        } else {
            "[VERIFIED CONTEXT]\nNo live record excerpts matched this query directly; answer only if grounded in verified archival standards, otherwise start with [REFUSE]."
        }

        val prompt = """
            Language preference: $langName ($languageCode).
            $contextBlock
            User question: $question
        """.trimIndent()
        val accumulated = StringBuilder()

        try {
            withTimeout(TIMEOUT_MS) {
                val chat = chatModel.startChat(history = chatHistory)
                chat.sendMessageStream(prompt).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("AI model returned an empty response.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            throw e
        }
    }

    fun evaluateRefuseOrCite(
        question: String,
        rawAnswer: String,
        standardRefusalMessage: String,
        groundingSources: List<AssistantGroundingSource> = emptyList()
    ): EvaluatedAssistantResponse {
        val trimmed = rawAnswer.trim()
        val explicitRefuse = trimmed.startsWith(REFUSE_MARKER, ignoreCase = true) ||
            trimmed.contains(REFUSE_MARKER, ignoreCase = true)

        val cleanedText = trimmed
            .replace(Regex("\\[REFUSE]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[SOURCE:\\s*(https?://[^\\]]+)]", RegexOption.IGNORE_CASE), "")
            .trim()

        // Extract explicit [SOURCE: <url>] tags that exist in verified catalogs or live context
        val sourceTagUrls = Regex("\\[SOURCE:\\s*(https?://[^\\]\\s]+)]", RegexOption.IGNORE_CASE)
            .findAll(trimmed)
            .map { it.groupValues[1].trim() }
            .toList()

        val verifiedPool = buildMap {
            VERIFIED_STANDARDS_CATALOG.forEach { (_, cit) -> put(cit.url.trimEnd('/'), cit) }
            groundingSources.forEach { src ->
                put(
                    src.url.trimEnd('/'),
                    Citation(
                        title = src.title,
                        institution = src.institution,
                        date = src.date,
                        url = src.url
                    )
                )
            }
        }

        val explicitCitations = sourceTagUrls.mapNotNull { url ->
            val key = url.trimEnd('/')
            verifiedPool[key] ?: verifiedPool.entries.firstOrNull { key.startsWith(it.key) }?.value
        }.distinctBy { it.url }

        val keywordCitations = matchCatalogCitations("$question $cleanedText")
        val combinedCitations = (explicitCitations + keywordCitations).distinctBy { it.url }.take(3)

        val shouldRefuse = explicitRefuse || combinedCitations.isEmpty()

        return if (shouldRefuse) {
            val redirects = if (keywordCitations.isNotEmpty()) {
                keywordCitations
            } else {
                DEFAULT_OFFICIAL_REDIRECTS
            }
            val finalRefusalBody = if (cleanedText.isNotBlank() && explicitRefuse) {
                "$standardRefusalMessage\n\n$cleanedText"
            } else {
                standardRefusalMessage
            }
            EvaluatedAssistantResponse(
                displayText = finalRefusalBody,
                citations = emptyList(),
                isRefused = true,
                redirectInstitutions = redirects
            )
        } else {
            EvaluatedAssistantResponse(
                displayText = cleanedText,
                citations = combinedCitations,
                isRefused = false,
                redirectInstitutions = emptyList()
            )
        }
    }

    private fun matchCatalogCitations(combinedInput: String): List<Citation> {
        val combined = combinedInput.lowercase()
        return VERIFIED_STANDARDS_CATALOG.filter { (keywords, _) ->
            keywords.any { kw ->
                if (kw.length <= 4 && !kw.contains(" ")) {
                    Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(combined)
                } else {
                    combined.contains(kw)
                }
            }
        }.map { it.second }.distinctBy { it.url }.take(3)
    }

    suspend fun summarizeArticle(
        newsItem: NewsItem,
        languageCode: String
    ): AiArticleSummary {
        val langName = when (languageCode.lowercase()) {
            "en" -> "English"
            "de" -> "German (Deutsch)"
            "fr" -> "French (Français)"
            "es" -> "Spanish (Español)"
            else -> "Dutch (Nederlands)"
        }
        val prompt = """
            Produce a structured JSON archival summary strictly in $langName ($languageCode).
            Title: ${newsItem.title}
            Source: ${newsItem.sourceName}
            Category: ${newsItem.category}
            Summary: ${newsItem.summary}
            Full Details: ${newsItem.fullSummary}
        """.trimIndent()

        return try {
            val response = withTimeout(TIMEOUT_MS) {
                summaryModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: throw IllegalStateException("AI summary returned empty response.")
            parseArticleSummaryJson(rawJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini structured summary failed", e)
            throw e
        }
    }

    fun parseArticleSummaryJson(rawJson: String): AiArticleSummary {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        val jsonPayload = if (startIdx in 0 until endIdx) {
            cleaned.substring(startIdx, endIdx + 1)
        } else {
            cleaned
        }
        val json = JSONObject(jsonPayload)
        val exec = json.optString("executiveSummary").trim()
        val array = json.optJSONArray("keyTakeaways")
        val takeaways = if (array != null) {
            (0 until array.length()).mapNotNull { idx ->
                array.optString(idx)?.trim()?.takeIf { it.isNotEmpty() }
            }
        } else {
            emptyList()
        }
        val standard = json.optString("archivalStandard").trim()
        val advice = json.optString("practicalAdvice").trim()
        if (exec.isBlank() && takeaways.isEmpty() && standard.isBlank() && advice.isBlank()) {
            throw IllegalStateException("AI summary JSON contained no usable fields.")
        }
        return AiArticleSummary(
            executiveSummary = exec,
            keyTakeaways = takeaways,
            archivalStandard = standard,
            practicalAdvice = advice
        )
    }

    fun extractRelevantCitations(question: String, answerText: String): List<Citation> {
        val matched = matchCatalogCitations("$question $answerText")
        return if (matched.isNotEmpty()) {
            matched
        } else {
            listOf(
                Citation(
                    title = "International Council on Archives (ICA)",
                    institution = "ICA",
                    date = "Standaardportaal",
                    url = "https://www.ica.org/"
                ),
                Citation(
                    title = "Nationaal Archief Kennisbank",
                    institution = "Nationaal Archief",
                    date = "Officieel portaal",
                    url = "https://www.nationaalarchief.nl/"
                )
            )
        }
    }

    private suspend fun persistMessage(msg: AssistantMessage) {
        if (assistantDao != null) {
            assistantDao.insertMessage(
                AssistantMessageEntity(
                    id = msg.id,
                    isUser = msg.isUser,
                    text = msg.text,
                    citationsRaw = serializeCitations(msg.citations),
                    rating = msg.rating,
                    isUncertain = msg.isUncertain,
                    redirectInstitutionsRaw = serializeCitations(msg.redirectInstitutions),
                    timestamp = msg.timestamp
                )
            )
        } else {
            inMemoryMessages.value = inMemoryMessages.value + msg
        }
    }

    suspend fun rateMessage(messageId: String, rating: String) {
        assistantDao?.updateRating(messageId, rating)
        inMemoryMessages.value = inMemoryMessages.value.map {
            if (it.id == messageId) it.copy(rating = rating) else it
        }
    }

    suspend fun getMessagesOnce(): List<AssistantMessage> {
        val dao = assistantDao ?: return inMemoryMessages.value
        return dao.getAllMessagesOnce().map { entity ->
            AssistantMessage(
                id = entity.id,
                isUser = entity.isUser,
                text = entity.text,
                citations = parseCitations(entity.citationsRaw),
                rating = entity.rating,
                isUncertain = entity.isUncertain,
                redirectInstitutions = parseCitations(entity.redirectInstitutionsRaw),
                timestamp = entity.timestamp
            )
        }
    }

    suspend fun clearHistory() {
        assistantDao?.clearHistory()
        inMemoryMessages.value = emptyList()
    }

    private fun serializeCitations(citations: List<Citation>): String {
        return citations.joinToString(";;;") {
            listOf(it.title, it.institution, it.date, it.url)
                .joinToString("|") { field -> field.replace("|", " ").replace(";;;", " ") }
        }
    }

    private fun parseCitations(raw: String): List<Citation> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";;;").mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size >= 4) {
                Citation(parts[0], parts[1], parts[2], parts[3])
            } else {
                null
            }
        }
    }
}
