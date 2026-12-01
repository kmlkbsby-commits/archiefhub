package com.example.data.repository

import android.util.Log
import com.example.data.local.ArchiefDatabase
import com.example.data.local.AssistantMessageEntity
import com.example.data.model.AssistantMessage
import com.example.data.model.Citation
import com.example.data.model.NewsItem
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

data class AiArticleSummary(
    val executiveSummary: String,
    val keyTakeaways: List<String>,
    val archivalStandard: String,
    val practicalAdvice: String
)

class AiAssistantRepository(private val database: ArchiefDatabase? = null) {

    private val assistantDao = database?.assistantDao()
    private val inMemoryMessages = MutableStateFlow<List<AssistantMessage>>(emptyList())

    companion object {
        private const val TAG = "AiAssistantRepo"
        const val MODEL_NAME = "gemini-3.8-flash"
        private const val TIMEOUT_MS = 60_000L

        private const val SYSTEM_PROMPT = """
            You are Archief-Assistent, an authoritative archival science, records management, and cultural heritage assistant built into ArchiefHub.
            Core rules:
            1. Respond strictly in the user's requested language (Dutch 'nl', English 'en', German 'de', French 'fr', or Spanish 'es').
            2. Ground answers in authentic archival standards and legislation: OAIS (ISO 14721), ISAD(G), ISAAR(CPF), Records in Contexts (RiC), PREMIS, Dublin Core, Europeana Data Model (EDM), MDTO, AVG/GDPR Art. 89, Dutch Archiefwet, and HTR/AI provenance ethics.
            3. Never invent archival record identifiers, laws, URLs, or personal names. If uncertain or jurisdiction-specific verification is required, explicitly advise verifying at the official institution (Nationaal Archief, KVAN, NDE, DPC, ICA, Europeana, PARES, FranceArchives, Bundesarchiv, The National Archives UK).
            4. Keep responses concise, structured, and practical for archivists, researchers, and heritage professionals. Do not give legally binding counsel.
        """
    }

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.35f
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

    suspend fun saveAssistantMessage(text: String, citations: List<Citation>): AssistantMessage {
        val msg = AssistantMessage(
            id = "msg_a_${UUID.randomUUID()}",
            isUser = false,
            text = text,
            citations = citations
        )
        persistMessage(msg)
        return msg
    }

    fun streamAssistantResponse(
        question: String,
        languageCode: String,
        history: List<AssistantMessage>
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

        val prompt = "Language preference: $langName ($languageCode).\nUser question: $question"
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
        val combined = "$question $answerText".lowercase()
        val catalog = listOf(
            listOf("nationaal archief", "archiefwet", "mdto", "overbrenging", "nl") to Citation(
                title = "Nationaal Archief — Kennisbank & Wetgeving",
                institution = "Nationaal Archief (Den Haag)",
                date = "Officieel portaal",
                url = "https://www.nationaalarchief.nl/"
            ),
            listOf("oais", "iso 14721", "e-depot", "bitcurator", "preserv", "dpc", "sip", "aip") to Citation(
                title = "Digital Preservation Handbook (OAIS / ISO 14721)",
                institution = "Digital Preservation Coalition (DPC)",
                date = "Standaard",
                url = "https://www.dpconline.org/digipres/guidance-and-good-practice"
            ),
            listOf("isad", "ric", "ica", "isaar", "archiefbeschrij") to Citation(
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
            listOf("europeana", "edm", "dublin core", "iiif") to Citation(
                title = "Europeana Data Model (EDM) Documentation",
                institution = "Europeana Pro",
                date = "Standaard",
                url = "https://pro.europeana.eu/page/edm-documentation"
            ),
            listOf("kvan", "avg", "gdpr", "openbaar", "verordening", "htr", "ocr", "ai") to Citation(
                title = "KVAN — Kennisnetwerk & Beroepsethiek",
                institution = "KVAN / KIA",
                date = "Vakorganisatie",
                url = "https://www.kvan.nl/"
            ),
            listOf("france", "siaf") to Citation(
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
            )
        )

        val matched = catalog.filter { (keywords, _) ->
            keywords.any { kw ->
                if (kw.length <= 4 && !kw.contains(" ")) {
                    Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(combined)
                } else {
                    combined.contains(kw)
                }
            }
        }.map { it.second }

        return if (matched.isNotEmpty()) {
            matched.distinctBy { it.url }.take(3)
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
