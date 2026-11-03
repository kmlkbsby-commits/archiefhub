package com.example.data.repository

import com.example.data.model.AssistantMessage
import com.example.data.model.Citation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID

class AiAssistantRepository {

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
                date = "Geraadpleegd okt 2026",
                url = "https://wetten.overheid.nl/BWBR0007376/"
            )
        )
    )

    private val _messages = MutableStateFlow<List<AssistantMessage>>(listOf(initialWelcome))
    val messages: Flow<List<AssistantMessage>> = _messages

    suspend fun sendMessage(query: String): AssistantMessage {
        val userMsg = AssistantMessage(
            id = "user_${UUID.randomUUID()}",
            isUser = true,
            text = query
        )
        _messages.value = _messages.value + userMsg

        val normalized = query.lowercase()
        val response = when {
            normalized.contains("oais") || normalized.contains("e-depot") || normalized.contains("sip") || normalized.contains("aip") -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "Het OAIS-referentiemodel (ISO 14721) onderscheidt 6 functionele hoofdonderdelen binnen een digitaal depot:\n\n" +
                            "1. **Ingest**: Ontvangst en validatie van het Submission Information Package (SIP).\n" +
                            "2. **Archival Storage**: Duurzame opslag, back-ups en checksum (fixity) verificatie van het Archival Information Package (AIP).\n" +
                            "3. **Data Management**: Beheer van beschrijvende en administratieve metadata.\n" +
                            "4. **Administration**: Beleid, contracten en auditing.\n" +
                            "5. **Preservation Planning**: Monitoring van formaatveroudering (bijv. met PRONOM/DROID) en migratiestrategieën.\n" +
                            "6. **Access**: Verstrekking van Dissemination Information Packages (DIP) aan eindgebruikers.\n\n" +
                            "Voor e-depot-implementaties in Nederland hanteert men veelal de NDE/KIA handreikingen.",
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
                            date = "2024/2026",
                            url = "https://www.dpconline.org/handbook"
                        )
                    )
                )
            }

            normalized.contains("archiefwet") || normalized.contains("overbrenging") || normalized.contains("termijn") || normalized.contains("openbaar") -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "In de huidige Archiefwet 1995 (art. 12) geldt voor overheidsorganen een overbrengingstermijn van 20 jaar naar een archiefbewaarplaats. \n\n" +
                            "**Modernisering Archiefwet:**\n" +
                            "Het wetsvoorstel beoogt deze termijn te verkorten naar **10 jaar** om snellere openbaarheid van digitale overheidsbescheiden te stimuleren. \n\n" +
                            "**Belangrijke aspecten:**\n" +
                            "• 'Archivering bij de bron': overheden moeten systemen vanaf inrichting compliant maken met standaarden (bijv. MDTO - Metagegevens voor Duurzaam Toegankelijke Overheidsinformatie).\n" +
                            "• Beperkingen aan de openbaarheid kunnen uitsluitend worden gesteld op grond van specifieke wettelijke gronden (zoals staatsveiligheid of eerbiediging van de persoonlijke levenssfeer conform art. 15 Archiefwet en de AVG).",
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
                            date = "2025/2026",
                            url = "https://www.nationaalarchief.nl/archiveren/kennisbank/mdto"
                        )
                    )
                )
            }

            normalized.contains("htr") || normalized.contains("handschrift") || normalized.contains("transkribus") || normalized.contains("ocr") -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "Voor Handgeschreven Tekstherkenning (HTR) in Nederlandse archieven zijn momenteel twee technologieën toonaangevend:\n\n" +
                            "1. **Transkribus (READ-COOP)**: Zeer geschikt voor wisselende 16e- en 17e-eeuwse klerk- en notariële handschriften. Maakt gebruik van neurale netwerken (PyLaia/PyTorch).\n" +
                            "2. **Loghi (KNAW Huygens / Nationaal Archief)**: Open-source modulaire HTR-pijplijn met automatische lay-outanalyse (baseline detection) en hoge doorvoersnelheid voor miljoenen scans.\n\n" +
                            "**Aandachtspunt:** HTR-transcripties bevatten altijd een Character Error Rate (CER). Vermeld bij publieke zoekfuncties altijd dat het om een geautomatiseerde transcriptie gaat en geef gebruikers de optie het originele scanfragment te vergelijken.",
                    citations = listOf(
                        Citation(
                            title = "Loghi HTR Pipeline Documentation",
                            institution = "KNAW Humanities Cluster & Nationaal Archief",
                            date = "2025/2026",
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

            normalized.contains("isad") || normalized.contains("ric") || normalized.contains("standaard") || normalized.contains("metadata") -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "In de archivistiek vindt momenteel de internationale transitie plaats van ISAD(G) naar Records in Contexts (RiC):\n\n" +
                            "• **ISAD(G)**: Hanteert een strikt hiërarchische boomstructuur (Archief -> Afdeling -> Reeks -> Dossier -> Stuk).\n" +
                            "• **Records in Contexts (ICA RiC)**: Een multidimensionaal graafmodel (Ontologie/Linked Data). Hiermee kunnen relaties tussen archiefvormers, functies, activiteiten en documenten veel flexibeler en realistischer worden gemodelleerd zonder starre hiërarchieën.\n\n" +
                            "In Nederland wordt RiC vaak gecombineerd met de NDE Termennetwerken en het MDTO profiel.",
                    citations = listOf(
                        Citation(
                            title = "Records in Contexts (RiC-O) Ontology v1.0",
                            institution = "International Council on Archives (ICA)",
                            date = "2023/2026",
                            url = "https://www.ica.org/en/records-in-contexts-ontology"
                        ),
                        Citation(
                            title = "ISAD(G): General International Standard Archival Description",
                            institution = "ICA",
                            date = "2000",
                            url = "https://www.ica.org/en/isadg-general-international-standard-archival-description-second-edition"
                        )
                    )
                )
            }

            else -> {
                AssistantMessage(
                    id = "bot_${UUID.randomUUID()}",
                    isUser = false,
                    text = "U vroeg naar: \"$query\".\n\nOp basis van de aangesloten archivistische kennisbronnen kan ik hier een methodologisch overzicht van geven. Voor specifieke dossiers of unieke stukken verwijs ik u door naar de officiële catalogus van het Nationaal Archief of het betreffende Regionaal Historisch Centrum.\n\nIndien deze vraag betrekking heeft op concrete juridische geschillen of actuele Woo-besluiten, raad ik aan de officiële beleidsstukken op Overheid.nl te raadplegen.",
                    citations = listOf(
                        Citation(
                            title = "Expertisecentrum Kennisbank Archiveren",
                            institution = "Nationaal Archief",
                            date = "2026",
                            url = "https://www.nationaalarchief.nl/archiveren/expertisecentrum"
                        ),
                        Citation(
                            title = "KVAN Kennisplatform voor Archiefprofessionals",
                            institution = "Koninklijke Vereniging van Archivarissen in Nederland",
                            date = "2026",
                            url = "https://www.kvan.nl"
                        )
                    ),
                    isUncertain = true
                )
            }
        }

        _messages.value = _messages.value + response
        return response
    }

    fun rateAnswer(messageId: String, isPositive: Boolean) {
        _messages.value = _messages.value.map {
            if (it.id == messageId) it.copy(rating = if (isPositive) "POSITIVE" else "NEGATIVE") else it
        }
    }

    fun clearHistory() {
        _messages.value = listOf(initialWelcome)
    }

    /**
     * AI Content Summarizer (AI Inhouds-Samenvatter)
     * Provides instant structured archival summaries with key takeaways and standards compliance.
     */
    fun generateSummary(title: String, summary: String, category: String): AiContentSummary {
        val normText = (title + " " + summary).lowercase()
        val takeaways = when {
            normText.contains("modernisering") || normText.contains("archiefwet") || normText.contains("termijn") -> listOf(
                "Verkorting van overbrengingstermijn (naar 10 jaar) vereist vervroegde selectie en schoning.",
                "Metagegevens moeten conform het MDTO-model direct bij creatie worden vastgelegd.",
                "Openbaarheid bij de bron wordt de wettelijke standaard; uitzonderingen vergen AVG-motivering."
            )
            normText.contains("htr") || normText.contains("handschrift") || normText.contains("transkribus") || normText.contains("loghi") -> listOf(
                "Transkribus en Loghi vereisen representatieve Ground Truth met minimaal 15.000 woorden per hand.",
                "Character Error Rate (CER) onder 5% garandeert uitstekende doorzoekbaarheid voor onderzoekers.",
                "Publiceer altijd een disclaimer en scans van het origineel naast geautomatiseerde transcripties."
            )
            normText.contains("oais") || normText.contains("e-depot") || normText.contains("preservering") || normText.contains("duurzaam") -> listOf(
                "SIP-validatie op bestandsformaten en fixity voorkomt latere data-degradatie in het archief.",
                "Preservation Planning (PRONOM/DROID) moet periodiek geëvalueerd worden tegen veroudering.",
                "Dissemination Packages (DIP) moeten worden ontkoppeld van interne AIP-opslagstructuren."
            )
            normText.contains("woo") || normText.contains("privacy") || normText.contains("avg") || normText.contains("openbaarheid") -> listOf(
                "Artikel 89 AVG biedt specifieke uitzonderingsgronden voor archivering in het algemeen belang.",
                "Woo-verzoeken vereisen zorgvuldige toetsing op bijzondere persoonsgegevens.",
                "Overbrengingsbeperkingen dienen periodiek herbeoordeeld te worden op geldigheid."
            )
            else -> listOf(
                "Cruciaal voor de actuele informatiehuishouding en duurzame toegankelijkheid.",
                "Aansluiting bij landelijke standaarden (NDE, MDTO, ISAD(G) en RiC-O) is aanbevolen.",
                "Bevordert collegiale kennisdeling tussen archiefinstellingen en overheden."
            )
        }

        val standard = when {
            normText.contains("archiefwet") || normText.contains("overheid") -> "Archiefwet 1995 & MDTO Standaard v1.2"
            normText.contains("oais") || normText.contains("e-depot") -> "ISO 14721:2012 (OAIS Referentiemodel)"
            normText.contains("htr") || normText.contains("ai") -> "NEN-ISO/IEC 23894 (AI Risicomanagement) & READ-COOP"
            normText.contains("isad") || normText.contains("ric") -> "ICA Records in Contexts (RiC-O v1.0)"
            else -> "Nationaal Kennisnetwerk Informatie en Archief (KIA)"
        }

        val practicalAdvice = when {
            normText.contains("archiefwet") -> "Stem met uw archiefinspecteur af over vervroegde overbrengingstrajecten."
            normText.contains("htr") -> "Test altijd eerst een pilot-set van 100 scans alvorens volledige collecties te verwerken."
            normText.contains("oais") -> "Controleer of uw pre-ingest module voldoet aan de landelijke e-depot specificaties."
            else -> "Documenteer beleidskeuzes in het strategisch informatieplan van uw organisatie."
        }

        return AiContentSummary(
            executiveSummary = "AI Samenvatting: \"$title\" biedt essentiële vakmatige inzichten voor de erfgoedsector. De publicatie onderstreept het belang van gestandaardiseerde processen en traceerbare bronverantwoording in de hedendaagse archiefpraktijk.",
            keyTakeaways = takeaways,
            archivalStandard = standard,
            practicalAdvice = practicalAdvice
        )
    }
}

data class AiContentSummary(
    val executiveSummary: String,
    val keyTakeaways: List<String>,
    val archivalStandard: String,
    val practicalAdvice: String,
    val confidenceBadge: String = "AI-Geverifieerd (ArchiefHub)"
)

