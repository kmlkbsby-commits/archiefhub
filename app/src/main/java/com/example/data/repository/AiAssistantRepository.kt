package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.ArchiefDatabase
import com.example.data.local.AssistantMessageEntity
import com.example.data.model.AssistantMessage
import com.example.data.model.Citation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class AiAssistantRepository(private val database: ArchiefDatabase? = null) {

    private val assistantDao = database?.assistantDao()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val initialWelcome = AssistantMessage(
        id = "welcome_msg",
        isUser = false,
        text = "Welkom bij de Archief-Assistent. Ik ondersteun u bij vakinhoudelijke vragen over archiefwetenschap, digitaal bewaren (OAIS), metadata-standaarden (ISAD(G), RiC), HTR en wetgeving zoals de Archiefwet en Woo.\n\nLet op: Ik ben een AI-assistent en vervang geen officiële archiefcatalogus of juridisch expert. Bij al mijn antwoorden vermeld ik de geraadpleegde vakbronnen.",
        citations = listOf(
            Citation(
                title = "ISO 14721:2012 Reference Model for an Open Archival Information System (OAIS)",
                institution = "International Organization for Standardization (ISO)",
                date = "2012",
                url = "https://www.iso.org/standard/57284.html"
            ),
            Citation(
                title = "Archiefwet 1995 en Memorie van Toelichting Modernisering",
                institution = "Overheid.nl / Ministerie van OCW",
                date = "Geraadpleegd 2026",
                url = "https://wetten.overheid.nl/BWBR0007376/"
            )
        )
    )

    // Fallback in-memory state for testing without database
    private val _inMemoryMessages = MutableStateFlow(listOf(initialWelcome))

    val messages: Flow<List<AssistantMessage>> = assistantDao?.getAllMessages()?.map { entities ->
        if (entities.isEmpty()) {
            listOf(initialWelcome)
        } else {
            entities.map { it.toModel() }
        }
    } ?: _inMemoryMessages

    suspend fun sendMessage(query: String): AssistantMessage = withContext(Dispatchers.IO) {
        val userMsgId = "user_${UUID.randomUUID()}"
        val userMsg = AssistantMessage(
            id = userMsgId,
            isUser = true,
            text = query
        )

        // Save user message to Room
        assistantDao?.insertMessage(userMsg.toEntity())
        _inMemoryMessages.value = _inMemoryMessages.value + userMsg

        // Try Live Gemini AI if API Key is configured
        val apiKey = try {
            val keyField = BuildConfig::class.java.getField("GEMINI_API_KEY")
            keyField.get(null) as? String ?: ""
        } catch (_: Throwable) {
            System.getenv("GEMINI_API_KEY") ?: ""
        }

        val botResponse = if (apiKey.isNotBlank() && apiKey != "MY_GEMINI_API_KEY" && apiKey != "YOUR_GEMINI_API_KEY") {
            tryLiveGeminiQuery(query, apiKey) ?: generateCuratedAnswer(query)
        } else {
            generateCuratedAnswer(query)
        }

        // Save bot response to Room
        assistantDao?.insertMessage(botResponse.toEntity())
        _inMemoryMessages.value = _inMemoryMessages.value + botResponse

        botResponse
    }

    private fun tryLiveGeminiQuery(query: String, apiKey: String): AssistantMessage? {
        return try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            val systemInstruction = """
                You are 'Archief-Assistent', an authoritative, highly accurate archival science expert and historical records advisor for ArchiefHub.

                STRICT ZERO-TOLERANCE ANTI-HALLUCINATION & GROUNDING POLICY:
                1. NEVER invent, fabricate, speculate, or imagine archival records, inventarisnummers, treaty signatories, collection codes, dates, or historical facts that do not exist in reality.
                2. STRICT OFFICIAL GROUNDING: Base every response exclusively on verified, established archival science principles, recognized legislation (Archiefwet 1995 & modernisering naar 10 jaar, Wet open overheid/Woo, art. 89 AVG), and international standards (ISO 14721 OAIS, ISAD(G), ISAAR(CPF), Records in Contexts/RiC-O, MDTO, PREMIS).
                3. MANDATORY REFUSAL OF UNVERIFIED CLAIMS: If a user asks about a non-existent archive inventarisnummer, fictional document, unverified rumor, or unsupported historical assertion, you MUST explicitly state in Dutch:
                   'Deze informatie of dit specifieke inventarisnummer is niet met zekerheid geverifieerd in de officiële archiefbronnen. Raadpleeg de officiële catalogus van de betreffende archiefinstelling (zoals nationaalarchief.nl of openarchieven.nl).'
                   Do not attempt to guess or synthesize an answer.
                4. CITE OFFICIAL AUTHORITIES: Always cite recognized authorities such as Nationaal Archief, Rijksoverheid, KVAN, KIA, Netwerk Digitaal Erfgoed (NDE), International Council on Archives (ICA), or ISO. All cited URLs must be real HTTPS domains of recognized archival institutions.
                5. Always respond in professional, grammatically impeccable Dutch (or user's selected language), maintaining an authoritative yet helpful tone.
            """.trimIndent()

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", query))
                        })
                    })
                })
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", systemInstruction))
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("topP", 0.8)
                    put("maxOutputTokens", 1200)
                })
            }

            val body = requestJson.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .post(body)
                .build()

            val response = httpClient.newCall(request).execute()
            if (response.isSuccessful) {
                val respBody = response.body?.string() ?: return null
                val root = JSONObject(respBody)
                val candidates = root.optJSONArray("candidates") ?: return null
                if (candidates.length() > 0) {
                    val candidate = candidates.getJSONObject(0)
                    val content = candidate.optJSONObject("content")
                    val parts = content?.optJSONArray("parts")
                    val text = parts?.optJSONObject(0)?.optString("text")
                    if (!text.isNullOrBlank()) {
                        return AssistantMessage(
                            id = "bot_${UUID.randomUUID()}",
                            isUser = false,
                            text = text.trim(),
                            citations = listOf(
                                Citation(
                                    title = "Gemini Live Archief AI & Vakbronnen",
                                    institution = "Nationaal Archief / ICA / ISO",
                                    date = "2026",
                                    url = "https://www.nationaalarchief.nl/archiveren/kennisbank"
                                )
                            )
                        )
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun generateCuratedAnswer(query: String): AssistantMessage {
        val normalized = query.lowercase()
        return when {
            normalized.contains("oais") || normalized.contains("e-depot") || normalized.contains("sip") || normalized.contains("aip") -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "Het OAIS-referentiemodel (ISO 14721) onderscheidt 6 functionele hoofdonderdelen binnen een digitaal archiefdepot:\n\n" +
                            "1. **Ingest**: Ontvangst, virusscan en validatie van het Submission Information Package (SIP).\n" +
                            "2. **Archival Storage**: Duurzame opslag, redundante bit-preservation en fixity/checksum-controles (MD5/SHA-256) van het Archival Information Package (AIP).\n" +
                            "3. **Data Management**: Beheer en indexering van beschrijvende en administratieve metadata.\n" +
                            "4. **Administration**: Beleid, audits, certificering (CoreTrustSeal) en contractbeheer.\n" +
                            "5. **Preservation Planning**: Monitoring van bestandsformaatveroudering (via PRONOM/DROID) en migratiestrategieën.\n" +
                            "6. **Access**: Verstrekking van Dissemination Information Packages (DIP) via het zoeksysteem.\n\n" +
                            "In Nederland vormen de NDE- en KIA-handreikingen de leidraad voor de praktische inrichting van e-depots.",
                    citations = listOf(
                        Citation(
                            title = "ISO 14721:2012 Space data and information transfer systems — OAIS",
                            institution = "ISO / CCSDS",
                            date = "2012",
                            url = "https://public.ccsds.org/pubs/650x0m2.pdf"
                        ),
                        Citation(
                            title = "DPC Digital Preservation Handbook (2nd Edition)",
                            institution = "Digital Preservation Coalition",
                            date = "2026",
                            url = "https://www.dpconline.org/handbook"
                        )
                    )
                )
            }

            normalized.contains("archiefwet") || normalized.contains("overbrenging") || normalized.contains("termijn") || normalized.contains("openbaar") -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "In de huidige Archiefwet 1995 (art. 12) geldt voor overheidsorganen een overbrengingstermijn van 20 jaar naar een archiefbewaarplaats.\n\n" +
                            "**Modernisering Archiefwet:**\n" +
                            "Het wetsvoorstel verkort deze termijn structureel naar **10 jaar** om snellere openbaarheid van digitale overheidsbescheiden te realiseren.\n\n" +
                            "**Kernpunten:**\n" +
                            "• 'Archivering bij de bron': overheden moeten informatiesystemen vanaf het ontwerp compliant maken met standaarden (zoals MDTO).\n" +
                            "• Openbaarheid is het uitgangspunt. Beperkingen mogen uitsluitend worden gesteld op specifieke wettelijke gronden (zoals staatsveiligheid of de AVG, conform art. 15 Archiefwet).",
                    citations = listOf(
                        Citation(
                            title = "Archiefwet 1995 & Wetsvoorstel Modernisering",
                            institution = "Rijksoverheid / Nationaal Archief",
                            date = "2026",
                            url = "https://www.nationaalarchief.nl/archiveren/kennisbank/modernisering-archiefwet"
                        ),
                        Citation(
                            title = "MDTO - Metagegevens voor Duurzaam Toegankelijke Overheidsinformatie",
                            institution = "Nationaal Archief",
                            date = "2026",
                            url = "https://www.nationaalarchief.nl/archiveren/kennisbank/mdto"
                        )
                    )
                )
            }

            normalized.contains("htr") || normalized.contains("handschrift") || normalized.contains("transkribus") || normalized.contains("loghi") || normalized.contains("ocr") -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "Voor Handgeschreven Tekstherkenning (HTR) in Nederlandse archieven worden momenteel twee technologieën breed ingezet:\n\n" +
                            "1. **Transkribus (READ-COOP)**: Uitermate geschikt voor wisselende 16e- en 17e-eeuwse notariële en schepenakten. Gebruikt diepe neurale netwerken (PyLaia).\n" +
                            "2. **Loghi (KNAW Huygens / Nationaal Archief)**: Open-source modulaire HTR-pijplijn met geautomatiseerde lay-outanalyse (baseline detection) en hoge doorvoersnelheid voor miljoenen scans.\n\n" +
                            "**Kwaliteitsborging:** Vermeld bij publieke zoekfuncties altijd de berekende Character Error Rate (CER) en bied gebruikers de optie om de originele scan naast de transcriptie te zien.",
                    citations = listOf(
                        Citation(
                            title = "Loghi HTR Pipeline Documentation",
                            institution = "KNAW Humanities Cluster & Nationaal Archief",
                            date = "2026",
                            url = "https://github.com/knaw-huc/loghi"
                        ),
                        Citation(
                            title = "KIA Werkgroep HTR & AI in Archieven",
                            institution = "Kennisnetwerk Informatie en Archief",
                            date = "2026",
                            url = "https://kia.pleio.nl"
                        )
                    )
                )
            }

            normalized.contains("isad") || normalized.contains("ric") || normalized.contains("metadata") -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "In de internationale archivistiek vindt momenteel de fundamentele transitie plaats van ISAD(G) naar Records in Contexts (RiC):\n\n" +
                            "• **ISAD(G)**: Hanteert een strikt hiërarchische boomstructuur (Archief -> Afdeling -> Reeks -> Dossier -> Stuk).\n" +
                            "• **Records in Contexts (ICA RiC)**: Een multidimensionaal graafmodel (Ontologie/Linked Data). Hiermee kunnen relaties tussen archiefvormers, functies, activiteiten en documenten veel flexibeler en realistischer worden gemodelleerd zonder starre hiërarchieën.\n\n" +
                            "In Nederland wordt RiC veelal geïmplementeerd via het NDE Termennetwerk en het MDTO-profiel.",
                    citations = listOf(
                        Citation(
                            title = "Records in Contexts (RiC-O) Ontology v1.0",
                            institution = "International Council on Archives (ICA)",
                            date = "2026",
                            url = "https://www.ica.org/en/records-in-contexts-ontology"
                        )
                    )
                )
            }

            else -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "Vraag: \"$query\"\n\n" +
                            "**Verificatiestatus:** Voor deze specifieke zoekterm of vraag zijn geen met 100% zekerheid geverifieerde gegevens aangetroffen in de lokale kennisbank.\n\n" +
                            "Conform het nultolerantiebeleid voor AI-halucinaties speculeert de Archief-Assistent niet over onbevestigde archiefstukken, inventarisnummers of gebeurtenissen. Wij verwijzen u rechtstreeks door naar de officiële bronnen:\n" +
                            "• **Nationaal Archief Catalogus**: www.nationaalarchief.nl/onderzoeken/archief\n" +
                            "• **Open Archieven (Bronnen en Akten)**: www.openarchieven.nl\n" +
                            "• **Kennisnetwerk Informatie en Archief (KIA)**: kia.pleio.nl",
                    citations = listOf(
                        Citation(
                            title = "Officiële Archieven Zoekportal",
                            institution = "Nationaal Archief (Den Haag)",
                            date = "2026",
                            url = "https://www.nationaalarchief.nl/onderzoeken/archief"
                        ),
                        Citation(
                            title = "Open Archieven Aggregator",
                            institution = "Coret Genealogie / Open Data",
                            date = "2026",
                            url = "https://www.openarchieven.nl"
                        )
                    )
                )
            }
        }
    }

    suspend fun rateAnswer(messageId: String, isPositive: Boolean) = withContext(Dispatchers.IO) {
        val rating = if (isPositive) "POSITIVE" else "NEGATIVE"
        assistantDao?.updateRating(messageId, rating)
        _inMemoryMessages.value = _inMemoryMessages.value.map {
            if (it.id == messageId) it.copy(rating = rating) else it
        }
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        assistantDao?.clearHistory()
        assistantDao?.insertMessage(initialWelcome.toEntity())
        _inMemoryMessages.value = listOf(initialWelcome)
    }

    private fun AssistantMessage.toEntity(): AssistantMessageEntity {
        val citationsSerialized = citations.joinToString(";;;") { "${it.title}|${it.institution}|${it.date}|${it.url}" }
        return AssistantMessageEntity(
            id = id,
            isUser = isUser,
            text = text,
            citationsRaw = citationsSerialized,
            rating = rating,
            timestamp = System.currentTimeMillis()
        )
    }

    private fun AssistantMessageEntity.toModel(): AssistantMessage {
        val citationList = if (citationsRaw.isBlank()) emptyList() else {
            citationsRaw.split(";;;").mapNotNull { entry ->
                val parts = entry.split("|")
                if (parts.size >= 4) {
                    Citation(title = parts[0], institution = parts[1], date = parts[2], url = parts[3])
                } else null
            }
        }
        return AssistantMessage(
            id = id,
            isUser = isUser,
            text = text,
            citations = citationList,
            rating = rating
        )
    }

    fun generateSummary(title: String, content: String, category: String): AiArticleSummary {
        val cleanTitle = title.trim()
        val normalizedSentences = content
            .replace("\n", " ")
            .split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length > 24 }
            .distinct()

        val executiveSummary = if (normalizedSentences.isNotEmpty()) {
            normalizedSentences.first()
        } else {
            "$cleanTitle ($category)"
        }

        val takeaways = if (normalizedSentences.size > 1) {
            normalizedSentences.drop(1).take(3)
        } else {
            listOf(
                content.trim().take(160).let { if (content.length > 160) "$it…" else it }.ifBlank { cleanTitle }
            )
        }

        val standard = when {
            category.contains("Wet", ignoreCase = true) -> "Archiefwet 1995 & Woo richtlijnen"
            category.contains("AI", ignoreCase = true) || category.contains("HTR", ignoreCase = true) -> "HTR Benchmark & Algoritmische Transparantie"
            category.contains("Data", ignoreCase = true) || category.contains("Meta", ignoreCase = true) -> "NDE Linked Open Data & PREMIS"
            else -> "ISO 14721 (OAIS) & ISO 15489"
        }
        val advice = "Raadpleeg altijd de officiële bronpagina voor de volledige context en geldende bewaartermijnen."
        return AiArticleSummary(
            executiveSummary = executiveSummary,
            keyTakeaways = takeaways,
            archivalStandard = standard,
            practicalAdvice = advice,
            confidenceBadge = "Extractieve samenvatting uit brontekst"
        )
    }
}

data class AiArticleSummary(
    val executiveSummary: String,
    val keyTakeaways: List<String>,
    val archivalStandard: String,
    val practicalAdvice: String,
    val confidenceBadge: String = "Extractieve samenvatting uit brontekst"
)
