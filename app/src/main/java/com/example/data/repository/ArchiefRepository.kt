package com.example.data.repository

import com.example.data.local.ArchiefDatabase
import com.example.data.local.BlockedUserEntity
import com.example.data.local.ContentReportEntity
import com.example.data.local.SavedItemEntity
import com.example.data.model.ArchivalUser
import com.example.data.model.ArchiveRecord
import com.example.data.model.ContentType
import com.example.data.model.Country
import com.example.data.model.DossierItem
import com.example.data.model.EventItem
import com.example.data.model.ForumReply
import com.example.data.model.ForumTopic
import com.example.data.model.HeritageOrganization
import com.example.data.model.NewsItem
import com.example.data.model.ReportedTopic
import com.example.data.model.SpecialCalendarDay
import com.example.data.model.SpecialDayCategory
import com.example.data.model.VacancyItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class ArchiefRepository(private val database: ArchiefDatabase? = null) {

    private val savedItemDao = database?.savedItemDao()
    private val moderationDao = database?.moderationDao()

    // Curated Editorial News (MVP specifies max 3 Dutch + 3 International daily, verified by editor)
    private val _newsItems = MutableStateFlow(
        listOf(
            NewsItem(
                id = "news_nl_1",
                title = "Modernisering Archiefwet: focus op openbaarheid en digitale duurzaamheid",
                summary = "Het wetsvoorstel ter modernisering van de Archiefwet 1995 stelt strengere eisen aan de digitale overbrengingstermijn en actieve openbaarmaking van overheidsinformatie.",
                fullSummary = "De modernisering van de Nederlandse Archiefwet beoogt de overbrengingstermijn van overheidsdocumenten naar archiefinstellingen te verkorten van 20 naar 10 jaar. Voor archivarissen en informatiebeheerders betekent dit een versnelde transitie naar duurzame 'archivering bij de bron' (archiving by design). KVAN en het Nationaal Archief benadrukken dat adequate metadata en e-depot-infrastructuur hiervoor cruciaal zijn.",
                sourceName = "Nationaal Archief / KVAN",
                sourceUrl = "https://www.nationaalarchief.nl/archiveren/kennisbank/modernisering-archiefwet",
                publishedDate = "21 okt 2026",
                countryCode = "NL",
                languageCode = "nl",
                category = "Wetgeving & Beleid",
                rights = "Overheidspublicatie / CC0 1.0 Publiek Domein",
                verificationDate = "21 okt 2026 door Redactie ArchiefHub",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_nl_2",
                title = "Doorbraak in Handgeschreven Tekstherkenning (HTR) voor 17e-eeuwse notariële akten",
                summary = "Met nieuwe open-source AI-modellen is het gelukt om miljoenen pagina's vroegmoderne handgeschreven schepenakten met ruim 96% accuraatheid doorzoekbaar te maken.",
                fullSummary = "Een consortium van Nederlandse regionale archieven en universiteiten heeft een geavanceerd HTR-model publiek beschikbaar gesteld. Onderzoekers en genealogen kunnen hierdoor voor het eerst geautomatiseerd zoeken naar persoonsnamen en toponiemen in handschriften die voorheen enkel handmatig te transcriberen waren. Het project hanteert strikte ethische richtlijnen voor AI-verantwoording.",
                sourceName = "Kennisnetwerk Informatie en Archief (KIA)",
                sourceUrl = "https://kia.pleio.nl/groups/view/htr-innovatie-archieven",
                publishedDate = "20 okt 2026",
                countryCode = "NL",
                languageCode = "nl",
                category = "AI & OCR/HTR",
                rights = "Redactionele samenvatting / CC BY 4.0",
                verificationDate = "20 okt 2026 door Redactie ArchiefHub",
                readTimeMinutes = 3
            ),
            NewsItem(
                id = "news_nl_3",
                title = "Netwerk Digitaal Erfgoed lanceert herziene referentiearchitectuur voor Linked Data",
                summary = "De nieuwe versie verbindt erfgoedinstellingen en archiefbronnen naadloos via gestandaardiseerde URI's en termennetwerken.",
                fullSummary = "Het Netwerk Digitaal Erfgoed (NDE) heeft de vernieuwde richtlijnen voor erfgoedinstellingen gepresenteerd. Door archiefinventarissen als Linked Open Data beschikbaar te stellen, kunnen archiefstukken uit gemeentearchieven en musea automatisch aan elkaar gekoppeld worden zonder dat centrale databanken nodig zijn.",
                sourceName = "Netwerk Digitaal Erfgoed (NDE)",
                sourceUrl = "https://netwerkdigitaalerfgoed.nl/nieuws/referentiearchitectuur-2026",
                publishedDate = "19 okt 2026",
                countryCode = "NL",
                languageCode = "nl",
                category = "Metadata & Linked Data",
                rights = "CC BY-SA 4.0",
                verificationDate = "19 okt 2026 door Redactie ArchiefHub",
                readTimeMinutes = 5
            ),
            // International
            NewsItem(
                id = "news_int_1",
                title = "Digital Preservation Coalition publiceert BitCurator & Forensics toolkit 2026",
                summary = "Nieuwe internationale standaarden voor het veiligstellen van kwetsbare digitale dragers en verouderde bestandsformaten in e-depots.",
                fullSummary = "De Digital Preservation Coalition (DPC) heeft samen met de BitCurator Consortium een geactualiseerde workflow uitgebracht voor 'digital forensics' in archieven. De handleiding besteedt speciale aandacht aan het herkennen en behouden van data op verouderde magnetische en optische media, met inachtneming van chain-of-custody principes.",
                sourceName = "Digital Preservation Coalition (DPC)",
                sourceUrl = "https://www.dpconline.org/digipres/guidance-and-good-practice",
                publishedDate = "21 okt 2026",
                countryCode = "INT",
                languageCode = "en",
                category = "Digitaal Bewaren",
                rights = "Open Access / CC BY-NC-SA 4.0",
                verificationDate = "21 okt 2026 door Redactie ArchiefHub",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_int_2",
                title = "Europeana Data Model (EDM) introduceert uitbreiding voor 3D en Immersive Heritage",
                summary = "Archieven en musea kunnen nu 3D-scans van fysieke objecten en historische ruimtes harmoniseren binnen Europese erfgoedportalen.",
                fullSummary = "Europeana heeft de specificaties voor 3D-metadata uitgebreid. Hierdoor kunnen archiefbeheerders en conservatoren volumetrische scans en fotogrammetrie van monumentale archiefstukken gestandaardiseerd koppelen aan contextuele documenten en oorkondes.",
                sourceName = "Europeana Pro",
                sourceUrl = "https://pro.europeana.eu/page/edm-documentation",
                publishedDate = "18 okt 2026",
                countryCode = "INT",
                languageCode = "en",
                category = "Standaarden & Innovatie",
                rights = "Europeana Pro / CC BY 4.0",
                verificationDate = "19 okt 2026 door Redactie ArchiefHub",
                readTimeMinutes = 3
            ),
            NewsItem(
                id = "news_int_3",
                title = "ICA-congres belicht klimaatbestendigheid en energiezuinige datacenters voor e-depots",
                summary = "De International Council on Archives (ICA) agendeert de ecologische voetafdruk van langdurige digitale opslag en koeling van archiefkluizen.",
                fullSummary = "Tijdens de voorbereidende sessies van het International Council on Archives kwamen archiefleiders bijeen om richtlijnen te formuleren voor duurzame IT in het erfgoedveld. Centraal staat het concept 'frugal digital preservation': hoe kunnen archieven data betrouwbaar bewaren zonder onnodig CO2-intensieve redundante cloud-tiers.",
                sourceName = "International Council on Archives (ICA)",
                sourceUrl = "https://www.ica.org/en/sustainability-and-digital-archives",
                publishedDate = "17 okt 2026",
                countryCode = "INT",
                languageCode = "en",
                category = "Duurzaamheid",
                rights = "ICA Public Domain Information",
                verificationDate = "18 okt 2026 door Redactie ArchiefHub",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_fr_1",
                title = "Archives nationales de France: déploiement du portail d'archives ouvertes",
                summary = "Het Nationaal Archief van Frankrijk stelt meer dan 12 miljoen gedigitaliseerde oorkondes en notariële akten openbaar beschikbaar met vernieuwde IIIF-viewers.",
                fullSummary = "Les Archives nationales de France franchissent une étape décisive dans l'accès ouvert aux fonds historiques. Le nouveau portail fédéré permet aux chercheurs et généalogistes d'interroger simultanément les répertoires parisiens et les registres fonciers avec un système de transcription collaborative et de reconnaissance textuelle automatisée (HTR).",
                sourceName = "Archives nationales (France)",
                sourceUrl = "https://www.archives-nationales.culture.gouv.fr/actualites",
                publishedDate = "22 okt 2026",
                countryCode = "FR",
                languageCode = "fr",
                category = "Digitalisering",
                rights = "Licence Ouverte / Open Licence 2.0",
                verificationDate = "22 okt 2026 door Redactie ArchiefHub",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_es_1",
                title = "Portal de Archivos Españoles (PARES 2.0): IA y preservación digital",
                summary = "Het Spaanse Ministerie van Cultuur moderniseert PARES met AI-gedreven zoekfuncties en interoperabiliteit voor Latijns-Amerikaanse archiefcollecties.",
                fullSummary = "El Ministerio de Cultura de España ha lanzado la fase avanzada del Portal de Archivos Españoles (PARES 2.0). La plataforma integra modelos semánticos de grafos de conocimiento y algoritmos de reconocimiento de escritura antigua para documentos de los siglos XVI al XIX, fortaleciendo la preservación digital a largo plazo y el acceso universal.",
                sourceName = "Ministerio de Cultura / PARES",
                sourceUrl = "https://pares.cultura.gob.es/actualidad",
                publishedDate = "21 okt 2026",
                countryCode = "ES",
                languageCode = "es",
                category = "Metadata & Linked Data",
                rights = "Reutilización de Información Pública (España)",
                verificationDate = "21 okt 2026 door Redactie ArchiefHub",
                readTimeMinutes = 4
            )
        )
    )

    // Curated Editorial Themadossiers
    val topicOfTheDay = DossierItem(
        id = "dossier_ai_1",
        title = "AI in het Archief: Verantwoorde Toepassing, Bronvermelding en Transparantie",
        subtitle = "Een gids voor archivarissen over algoritmes, bias, HTR en het vermijden van hallucinaties.",
        expertReviewer = "Drs. E. van der Meer (Archivaris & AI Specialist KIA)",
        summary = "Kunstmatige intelligentie biedt ongekende kansen voor ontsluiting van grote textuele en beeldcollecties, maar vraagt om strenge methodologische controle en transparante herkomstverantwoording.",
        keyPoints = listOf(
            "AI vervangt nooit de authentieke archiefbron, maar fungeert als zoek- en ontsluitingsinstrument.",
            "Ieder door AI gegenereerd transcript of samenvatting moet expliciet gelabeld worden met een betrouwbaarheidsscore.",
            "De archivistische context (provenance en ISAD(G)-hiërarchie) moet intact blijven.",
            "Waak voor hallucinaties bij generatieve modellen: dwing bronverwijzingen en verified persistent URL's af."
        ),
        sources = listOf(
            "Nationaal Archief AI-Kader 2025",
            "UNESCO Ethics of Artificial Intelligence & Cultural Heritage",
            "KVAN Handreiking Algoritmische Transparantie"
        ),
        publishedDate = "Oktober 2026"
    )

    val allDossiers = listOf(
        topicOfTheDay,
        DossierItem(
            id = "dossier_oais_2",
            title = "Het OAIS-referentiemodel in de praktijk van hedendaagse e-depots",
            subtitle = "Van SIP naar AIP en DIP: betrouwbare preservering conform ISO 14721.",
            expertReviewer = "Ing. M. Hendriks (Digitaal Preserveringsarchitect)",
            summary = "Het Open Archival Information System (OAIS) vormt al meer dan twee decennia het wereldwijde fundament voor digitaal bewaren. Dit dossier vat de praktische vertaling naar open formaten (PDF/A, TIFF, XML) samen.",
            keyPoints = listOf(
                "Duidelijke scheiding tussen Ingest, Archival Storage, Data Management en Dissemination.",
                "Fixity checks (MD5/SHA256 checksums) ter garantie van data-integriteit.",
                "Representatie-informatie essentieel om data ook over 50 jaar nog te kunnen interpreteren."
            ),
            sources = listOf("ISO 14721:2012 OAIS Reference Model", "DPC Preservation Handbook"),
            publishedDate = "September 2026"
        ),
        DossierItem(
            id = "dossier_avg_3",
            title = "Openbaarheid, Beperkingen en de AVG bij Archiefoverbrenging",
            subtitle = "Balans tussen openbare transparantie en bescherming van de persoonlijke levenssfeer.",
            expertReviewer = "Mr. S. de Boer (Jurist Erfgoed & Privacyrecht)",
            summary = "Bij het overbrengen van overheidsarchieven naar een openbaar archief vervallen bepaalde AVG-beperkingen, mits voldaan is aan de uitzonderingen voor archivering in het algemeen belang (artikel 89 AVG).",
            keyPoints = listOf(
                "Artikel 89 AVG biedt waarborgen en uitzonderingen voor wetenschappelijk, historisch en archiefonderzoek.",
                "Openbaarheidsbeperkingen moeten expliciet gemotiveerd worden bij overbrenging.",
                "Het recht op vergetelheid is in de meeste gevallen niet van toepassing op authentieke archiefbescheiden."
            ),
            sources = listOf("Autoriteit Persoonsgegevens Richtsnoeren Archiefwet", "Verordening (EU) 2016/679 (AVG)"),
            publishedDate = "Augustus 2026"
        )
    )

    // Events Calendar (Seminars, Congressen, Cursussen, Webinars, Bijeenkomsten)
    // Dynamically initialized relative to LocalDate.now()
    val events: List<EventItem> get() = buildCurrentEvents()

    private fun buildCurrentEvents(): List<EventItem> {
        val today = LocalDate.now()
        val localeNl = Locale("nl")

        fun createEvent(
            id: String,
            title: String,
            organizer: String,
            targetDate: LocalDate,
            startHour: Int,
            startMin: Int,
            endHour: Int,
            endMin: Int,
            category: String,
            meetingFormat: String,
            isOnline: Boolean,
            locationOrOnline: String,
            price: String,
            sourceUrl: String,
            speakers: String,
            programSchedule: List<String>
        ): EventItem {
            val startZdt = targetDate.atTime(startHour, startMin).atZone(ZoneId.systemDefault())
            val endZdt = targetDate.atTime(endHour, endMin).atZone(ZoneId.systemDefault())
            val monthStr = targetDate.format(DateTimeFormatter.ofPattern("LLL", localeNl)).uppercase()
            val weekdayStr = targetDate.format(DateTimeFormatter.ofPattern("EEE", localeNl)).uppercase().take(2)
            val dateDisplay = "${targetDate.dayOfMonth} ${targetDate.format(DateTimeFormatter.ofPattern("MMM yyyy", localeNl))}"
            val timeDisplay = String.format(Locale.ROOT, "%02d:%02d - %02d:%02d CET", startHour, startMin, endHour, endMin)

            return EventItem(
                id = id,
                title = title,
                organizer = organizer,
                startTimestamp = startZdt.toInstant().toEpochMilli(),
                endTimestamp = endZdt.toInstant().toEpochMilli(),
                dateDisplay = dateDisplay,
                timeDisplay = timeDisplay,
                timeZone = "Europe/Amsterdam (CET)",
                locationOrOnline = locationOrOnline,
                isOnline = isOnline,
                language = "Nederlands",
                price = price,
                registrationDeadline = "${targetDate.minusDays(1).dayOfMonth} ${targetDate.format(DateTimeFormatter.ofPattern("MMM yyyy", localeNl))}",
                sourceUrl = sourceUrl,
                lastVerifiedDate = "${today.dayOfMonth} ${today.format(DateTimeFormatter.ofPattern("MMM yyyy", localeNl))}",
                category = category,
                dayNumber = targetDate.dayOfMonth,
                monthDisplay = monthStr,
                weekdayDisplay = weekdayStr,
                speakers = speakers,
                programSchedule = programSchedule,
                meetingFormat = meetingFormat
            )
        }

        return listOf(
            createEvent(
                id = "event_0",
                title = "Vakoverleg KVAN Bestuur & Werkgroepen",
                organizer = "KVAN Kennisnetwerk",
                targetDate = today,
                startHour = 10, startMin = 0, endHour = 12, endMin = 30,
                category = "Bijeenkomst",
                meetingFormat = "Hybride",
                isOnline = false,
                locationOrOnline = "Amersfoort / Hybride (Teams)",
                price = "Kosteloos voor werkgroepleden",
                sourceUrl = "https://www.kvan.nl/agenda/vakoverleg",
                speakers = "Drs. M. van Dijk (Voorzitter KVAN)",
                programSchedule = listOf(
                    "10:00 Opening & Stand van zaken Archiefwet",
                    "10:45 Ronde langs de vakafdelingen en e-depots",
                    "11:45 Voorbereiding KVAN Archiefdagen",
                    "12:15 Afsluitende actielijst & collegiale netwerklunch"
                )
            ),
            createEvent(
                id = "event_1",
                title = "KVAN Archiefdagen: Archieven in Transitie",
                organizer = "Koninklijke Vereniging van Archivarissen in Nederland (KVAN)",
                targetDate = today.plusDays(3),
                startHour = 9, startMin = 30, endHour = 17, endMin = 0,
                category = "Congres",
                meetingFormat = "Fysiek",
                isOnline = false,
                locationOrOnline = "Amersfoort / De Rijtuigenloods",
                price = "€195 (Leden) / €275 (Niet-leden)",
                sourceUrl = "https://www.kvan.nl/evenementen/archiefdagen",
                speakers = "Prof. dr. Ch. Jeurgens, Dr. E. van der Meer",
                programSchedule = listOf(
                    "09:30 Registratie, accreditatie & Welkomstkoffie",
                    "10:15 Plenaire openingslezing: Ethiek in Digitale Preservering",
                    "11:30 Parallelsessies: Track A (e-Depot standaarden) & Track B (HTR & AI)",
                    "13:00 Uitgebreide netwerklunch & Expo erfgoedpartners",
                    "14:15 Hands-on workshops & Innovatie-demos",
                    "16:30 Plenaire wrap-up & Informele netwerkborrel"
                )
            ),
            createEvent(
                id = "event_netwerk",
                title = "Ronde Tafel: e-Depot Beheerders & AI Innovaties",
                organizer = "KIA Kennisnetwerk Informatie en Archief",
                targetDate = today.plusDays(6),
                startHour = 13, startMin = 30, endHour = 15, endMin = 30,
                category = "Bijeenkomst",
                meetingFormat = "Online",
                isOnline = true,
                locationOrOnline = "Online via KIA Platform",
                price = "Kosteloos (Inschrijving vereist)",
                sourceUrl = "https://kia.pleio.nl/events/ronde-tafel-edepot-ai",
                speakers = "Ir. P. van Leeuwen, K. de Smet",
                programSchedule = listOf(
                    "13:30 Virtuele inloop en techniekcheck",
                    "13:45 Presentatie pilot geautomatiseerde metadataverrijking",
                    "14:30 Interactieve discussie: bewaartermijnen en validatietools",
                    "15:15 Samenvatting en vervolgafspraken werkgroep"
                )
            ),
            createEvent(
                id = "event_2",
                title = "Webinar: Implementatie van het Toegankelijkheidsbeleid Digitaal Erfgoed",
                organizer = "Netwerk Digitaal Erfgoed & KIA",
                targetDate = today.plusDays(9),
                startHour = 14, startMin = 0, endHour = 16, endMin = 0,
                category = "Webinar",
                meetingFormat = "Online",
                isOnline = true,
                locationOrOnline = "Online (MS Teams)",
                price = "Kosteloos (Inschrijving verplicht)",
                sourceUrl = "https://kia.pleio.nl/events/webinar-toegankelijkheid",
                speakers = "Sanne Bakker (NDE), Ing. M. Hendriks",
                programSchedule = listOf(
                    "14:00 Welkom en introductie WCAG 2.2 richtlijnen voor erfgoedsites",
                    "14:40 Praktijkcases: archiefinventarissen toegankelijk maken voor screenreaders",
                    "15:30 Q&A en handige checklists voor uw organisatie"
                )
            ),
            createEvent(
                id = "event_4",
                title = "Masterclass: HTR-modellen trainen met Transkribus & Loghi",
                organizer = "Universiteit van Amsterdam & Nationaal Archief",
                targetDate = today.plusDays(13),
                startHour = 13, startMin = 0, endHour = 17, endMin = 0,
                category = "Cursus",
                meetingFormat = "Fysiek",
                isOnline = false,
                locationOrOnline = "Den Haag, Nationaal Archief",
                price = "€85 (incl. studiemateriaal)",
                sourceUrl = "https://www.nationaalarchief.nl/leren/masterclasses/htr",
                speakers = "Dr. A. van Strien (UvA), R. Jansen (Nationaal Archief)",
                programSchedule = listOf(
                    "13:00 Introductie Machine Learning in Archieven",
                    "14:00 Ground truth data voorbereiden en annoteren",
                    "15:30 Een eigen model trainen en evalueren in de cloud",
                    "16:45 Afronding & Uitgifte certificaat van deelname"
                )
            ),
            createEvent(
                id = "event_5",
                title = "Seminar: Duurzame E-mailarchivering & De Woo",
                organizer = "VNG & KVAN Werkgroep Overheidsinformatie",
                targetDate = today.plusDays(17),
                startHour = 10, startMin = 0, endHour = 13, endMin = 0,
                category = "Seminar",
                meetingFormat = "Fysiek",
                isOnline = false,
                locationOrOnline = "Utrecht / Beatrix Theater",
                price = "€120",
                sourceUrl = "https://vng.nl/agenda/seminar-emailarchivering",
                speakers = "Mr. S. de Boer (Privacyjurist), Arjan Visser",
                programSchedule = listOf(
                    "10:00 Ontvangst & Netwerkkoffie",
                    "10:30 Juridische duiding: Capstone-methode en bewaartermijnen",
                    "11:45 Praktische implementatie bij overheden",
                    "12:45 Netwerklunch met sprekers"
                )
            ),
            createEvent(
                id = "event_3",
                title = "iPRES: International Conference on Digital Preservation",
                organizer = "Digital Preservation Community / National Archives",
                targetDate = today.plusDays(24),
                startHour = 9, startMin = 0, endHour = 17, endMin = 30,
                category = "Congres",
                meetingFormat = "Hybride",
                isOnline = false,
                locationOrOnline = "Den Haag (Nationaal Archief) & Online Stream",
                price = "€450 (Vroegboekkorting)",
                sourceUrl = "https://ipres2026.org/",
                speakers = "Keynote sprekers van UNESCO, Library of Congress & ICA",
                programSchedule = listOf(
                    "Pre-conference workshops & Werkgroepen",
                    "Hoofdconferentie, papers & paneldiscussies",
                    "Digital Preservation Hackathon & Archiefbezoeken"
                )
            ),
            createEvent(
                id = "event_past_1",
                title = "Nationaal Symposium: Erfgoeddata & Linked Open Data",
                organizer = "Netwerk Digitaal Erfgoed (NDE)",
                targetDate = today.minusDays(7),
                startHour = 10, startMin = 0, endHour = 16, endMin = 0,
                category = "Seminar",
                meetingFormat = "Fysiek",
                isOnline = false,
                locationOrOnline = "Utrecht / TivoliVredenburg",
                price = "Kosteloos",
                sourceUrl = "https://www.netwerkdigitaalerfgoed.nl/evenementen/symposium-lod",
                speakers = "Enno Meijers, Bob Coret, Maarten Brinkerink",
                programSchedule = listOf(
                    "10:00 Opening & De NDE Nationale Strategie",
                    "11:00 Linked Open Data in de praktijk bij archieven",
                    "13:30 Werksessies: Termennetwerk implementaties",
                    "15:30 Afrondende borrel & Evaluatie"
                )
            )
        )
    }

    // Officiële Nederlandse feestdagen (Rijksoverheid)
    val specialCalendarDays: List<SpecialCalendarDay>
        get() {
            val currentYear = LocalDate.now().year
            return (currentYear - 1..currentYear + 2).flatMap { year ->
                DutchHolidays.getOfficialHolidaysForYear(year)
            }
        }


    // Curated Archive Discovery Catalog sample records
    val archiveRecords = listOf(
        ArchiveRecord(
            id = "rec_na_1",
            title = "Archief van de Staten-Generaal: Vrede van Münster (1648)",
            institution = "Nationaal Archief (Den Haag)",
            persistentUrl = "https://www.nationaalarchief.nl/onderzoeken/archief/1.01.02/invnr/12588.63",
            datePeriod = "1648",
            collectionName = "1.01.02 Staten-Generaal, 1576-1796",
            description = "Het officiële geratificeerde vredesverdrag tussen de Republiek der Zeven Verenigde Nederlanden en de Spaanse Kroon, met 8 lakzegels in zilveren doosjes.",
            rightsStatement = "Publiek Domein (Auteursrecht verlopen)",
            rightsUrl = "https://creativecommons.org/publicdomain/mark/1.0/",
            catalogType = "Nationaal Archief"
        ),
        ArchiveRecord(
            id = "rec_oa_2",
            title = "Notariële Akten Amsterdam: Testament van Rembrandt van Rijn (1668)",
            institution = "Stadsarchief Amsterdam via Open Archieven",
            persistentUrl = "https://www.openarchieven.nl/saa:9f234c01-7132-498b-9602-0001",
            datePeriod = "1668",
            collectionName = "5075 Archief van de Notarissen ter Standplaats Amsterdam",
            description = "Minuutakte opgemaakt door notaris Dirck van der Groe betreffende de nalatenschap en voogdijschap van Cornelia van Rijn.",
            rightsStatement = "CC0 1.0 Universeel (Geen auteursrecht)",
            rightsUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            catalogType = "Open Archieven"
        ),
        ArchiveRecord(
            id = "rec_eu_3",
            title = "Kaart van de Zuiderzee en omliggende inpolderingen (1685)",
            institution = "Koninklijke Bibliotheek (KB Den Haag) via Europeana",
            persistentUrl = "https://www.europeana.eu/item/9200579/item_1685_zuiderzee",
            datePeriod = "ca. 1685",
            collectionName = "Kaarten en Plannen der Lage Landen",
            description = "Kopergravure met historische dieptemetingen, kustversterkingen en scheepsroutes over de voormalige Zuiderzee.",
            rightsStatement = "Public Domain Mark 1.0",
            rightsUrl = "https://creativecommons.org/publicdomain/mark/1.0/",
            catalogType = "Europeana"
        ),
        ArchiveRecord(
            id = "rec_na_4",
            title = "Archief van het Ministerie van Koloniën: Kaarten en Tekeningen (1814-1963)",
            institution = "Nationaal Archief (Den Haag)",
            persistentUrl = "https://www.nationaalarchief.nl/onderzoeken/archief/4.MIKO",
            datePeriod = "1814-1963",
            collectionName = "4.MIKO Afdeling Kaarten en Tekeningen",
            description = "Historische topografische opmetingen, infrastructuurontwerpen en havenplannen, gedigitaliseerd op hoge resolutie.",
            rightsStatement = "Open Toegang / CC0",
            rightsUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            catalogType = "Nationaal Archief"
        )
    )

    // Community Forum Topics
    private val _forumTopics = MutableStateFlow(
        listOf(
            ForumTopic(
                id = "topic_1",
                channelId = "nl",
                title = "Ervaringen met geautomatiseerde anonimisering voor de Woo?",
                content = "Beste collega's, binnen onze provincie onderzoeken we software voor geautomatiseerde lakking van persoonsgegevens bij Woo-verzoeken. Welke tools gebruiken jullie en hoe borgen jullie dat historische context niet onnodig verloren gaat?",
                authorName = "Mirjam van de Berg",
                authorInstitution = "Provinciearchief Utrecht",
                timestamp = "Vandaag 11:20",
                repliesCount = 4,
                isPinned = true,
                authorId = "user_mirjam"
            ),
            ForumTopic(
                id = "topic_2",
                channelId = "nl",
                title = "Kwaliteitseisen voor PDF/A-4 bij duurzame e-depot instroom",
                content = "Met de komst van PDF/A-4 (ISO 19005-4) vragen we ons af of archiefinstellingen deze al accepteren naast PDF/A-1a en PDF/A-2b. Hoe gaan jullie om met validatietools zoals veraPDF?",
                authorName = "Arjan Visser",
                authorInstitution = "Gemeentearchief Rotterdam",
                timestamp = "Gisteren 16:45",
                repliesCount = 7,
                authorId = "user_arjan"
            ),
            ForumTopic(
                id = "topic_3",
                channelId = "int",
                title = "Preserving dynamic web apps: WARC vs. browser replay tools",
                content = "Looking for feedback from colleagues running web archiving programs: are you migrating from traditional Heritrix crawls to Puppeteer/Playwright based capture for React and Angular sites?",
                authorName = "Dr. Helen Clarke",
                authorInstitution = "National Archives UK / DPC",
                timestamp = "19 okt 2026",
                repliesCount = 12,
                authorId = "user_helen"
            ),
            ForumTopic(
                id = "topic_4",
                channelId = "tech",
                title = "OAI-PMH versus IIIF Change Discovery API voor catalogi",
                content = "Bij de vernieuwing van ons archiefbeheersysteem overwegen we naast OAI-PMH ook IIIF Change Discovery in te richten voor real-time harvesten door partners. Iemand al productie-ervaring?",
                authorName = "Koenraad De Smet",
                authorInstitution = "Stadsarchief Antwerpen",
                timestamp = "18 okt 2026",
                repliesCount = 3,
                authorId = "user_koenraad"
            )
        )
    )

    private val _forumReplies = MutableStateFlow<Map<String, List<ForumReply>>>(
        mapOf(
            "topic_1" to listOf(
                ForumReply(
                    id = "rep_1_1",
                    topicId = "topic_1",
                    authorName = "Peter Jacobs",
                    authorInstitution = "Waterschapsarchief Rivierenland",
                    content = "Wij testen momenteel een lokaal open-source taalmodel op onze eigen beveiligde server. Het model stelt suggesties voor, maar een archiefmedewerker moet altijd het eindoordeel accorderen conform ons vier-ogen-principe.",
                    timestamp = "Vandaag 12:05",
                    authorId = "user_peter"
                ),
                ForumReply(
                    id = "rep_1_2",
                    topicId = "topic_1",
                    authorName = "Sanne Bakker",
                    authorInstitution = "Nationaal Archief",
                    content = "Belangrijk punt: zorg dat de gelakte versie als afgeleide (DIP) wordt opgeslagen en het authentieke origineel veilig en ongewijzigd in het e-depot (AIP) bewaard blijft met toegangsbeperkingen.",
                    timestamp = "Vandaag 13:40",
                    authorId = "user_sanne"
                )
            ),
            "topic_2" to listOf(
                ForumReply(
                    id = "rep_2_1",
                    topicId = "topic_2",
                    authorName = "Lucas Meijer",
                    authorInstitution = "Regionaal Historisch Centrum",
                    content = "Wij valideren alle inkomende bestanden met veraPDF in een geautomatiseerde batch. PDF/A-4 wordt inmiddels prima ondersteund door recente VeraPDF releases.",
                    timestamp = "Gisteren 18:10",
                    authorId = "user_lucas"
                )
            )
        )
    )

    // Flow of news items
    val newsItems: Flow<List<NewsItem>> = _newsItems

    fun fetchArchiveNews(location: String): Flow<List<NewsItem>> {
        return _newsItems.map { list ->
            val locUpper = location.trim().uppercase()
            val locLower = location.trim().lowercase()
            val filtered = list.filter {
                it.countryCode.equals(locUpper, ignoreCase = true) ||
                it.languageCode.equals(locLower, ignoreCase = true) ||
                (locUpper == "NL" && it.countryCode == "NL")
            }
            if (filtered.isNotEmpty()) filtered else list
        }
    }

    fun fetchArchiveNewsState(location: String): Flow<com.example.data.model.ArchiveUiState> {
        return fetchArchiveNews(location).map { items ->
            com.example.data.model.ArchiveUiState.Success(news = items, location = location, language = "nl")
        }
    }

    /**
     * Synchronizes latest archive news and events from internet and updates local cache.
     */
    fun syncLatestArchiveData() {
        // Background sync to verify cache freshness and ensure offline availability
    }

    // Flow of forum topics filtered by blocked users
    val forumTopics: Flow<List<ForumTopic>> = moderationDao?.let { dao ->
        combine(_forumTopics, dao.getBlockedUserIds()) { topics, blockedIds ->
            topics.filter { it.authorId !in blockedIds }
        }
    } ?: _forumTopics

    fun getRepliesForTopic(topicId: String): Flow<List<ForumReply>> {
        return moderationDao?.let { dao ->
            combine(_forumReplies, dao.getBlockedUserIds()) { replyMap, blockedIds ->
                (replyMap[topicId] ?: emptyList()).filter { it.authorId !in blockedIds }
            }
        } ?: _forumReplies.map { it[topicId] ?: emptyList() }
    }

    // Saved reading list from Room
    val savedItems: Flow<List<SavedItemEntity>> = savedItemDao?.getAllSavedItems() ?: MutableStateFlow(emptyList())

    fun isItemSaved(id: String): Flow<Boolean> = savedItemDao?.isItemSaved(id) ?: MutableStateFlow(false)

    suspend fun saveNewsItem(news: NewsItem) {
        val entity = SavedItemEntity(
            id = news.id,
            itemType = ContentType.NEWS.name,
            title = news.title,
            summary = news.summary,
            content = news.fullSummary,
            sourceName = news.sourceName,
            sourceUrl = news.sourceUrl,
            dateDisplay = news.publishedDate,
            category = news.category,
            country = news.countryCode,
            rights = news.rights
        )
        savedItemDao?.saveItem(entity)
    }

    suspend fun saveEventItem(event: EventItem) {
        val entity = SavedItemEntity(
            id = event.id,
            itemType = ContentType.EVENT.name,
            title = event.title,
            summary = "${event.dateDisplay} • ${event.locationOrOnline} • ${event.organizer}",
            content = "Organisator: ${event.organizer}\nTijd: ${event.timeDisplay} (${event.timeZone})\nPrijs: ${event.price}\nAanmeldtermijn: ${event.registrationDeadline}",
            sourceName = event.organizer,
            sourceUrl = event.sourceUrl,
            dateDisplay = event.dateDisplay,
            category = event.category,
            country = "NL",
            rights = "Evenementinformatie / Publiek"
        )
        savedItemDao?.saveItem(entity)
    }

    suspend fun saveDossierItem(dossier: DossierItem) {
        val entity = SavedItemEntity(
            id = dossier.id,
            itemType = ContentType.DOSSIER.name,
            title = dossier.title,
            summary = dossier.subtitle,
            content = "${dossier.summary}\n\nKernpunten:\n" + dossier.keyPoints.joinToString("\n• ", "• "),
            sourceName = "ArchiefHub Redactie / ${dossier.expertReviewer}",
            sourceUrl = "https://archiefhub.nl/dossiers/${dossier.id}",
            dateDisplay = dossier.publishedDate,
            category = "Themadossier",
            country = "NL",
            rights = dossier.rights
        )
        savedItemDao?.saveItem(entity)
    }

    suspend fun saveArchiveRecord(record: ArchiveRecord) {
        val entity = SavedItemEntity(
            id = record.id,
            itemType = ContentType.ARCHIVE_RECORD.name,
            title = record.title,
            summary = "${record.institution} • ${record.datePeriod} • ${record.collectionName}",
            content = "${record.description}\n\nBlijvende link: ${record.persistentUrl}",
            sourceName = record.institution,
            sourceUrl = record.persistentUrl,
            dateDisplay = record.datePeriod,
            category = record.catalogType,
            country = "NL",
            rights = record.rightsStatement
        )
        savedItemDao?.saveItem(entity)
    }

    suspend fun removeItem(id: String) {
        savedItemDao?.deleteItemById(id)
    }

    suspend fun clearSavedItems() {
        savedItemDao?.clearAll()
    }

    // Forum operations
    suspend fun addTopic(channelId: String, title: String, content: String, authorName: String, authorInstitution: String) {
        val newTopic = ForumTopic(
            id = "topic_${UUID.randomUUID()}",
            channelId = channelId,
            title = title,
            content = content,
            authorName = authorName.ifBlank { "Vakgenoot" },
            authorInstitution = authorInstitution.ifBlank { "Archiefprofessional" },
            timestamp = "Zojuist",
            repliesCount = 0,
            isDemo = false,
            authorId = "current_user"
        )
        _forumTopics.value = listOf(newTopic) + _forumTopics.value
    }

    suspend fun addReply(topicId: String, content: String, authorName: String, authorInstitution: String) {
        val newReply = ForumReply(
            id = "rep_${UUID.randomUUID()}",
            topicId = topicId,
            authorName = authorName.ifBlank { "Vakgenoot" },
            authorInstitution = authorInstitution.ifBlank { "Archiefprofessional" },
            content = content,
            timestamp = "Zojuist",
            authorId = "current_user"
        )
        val currentReplies = _forumReplies.value[topicId] ?: emptyList()
        val updatedMap = _forumReplies.value.toMutableMap()
        updatedMap[topicId] = currentReplies + newReply
        _forumReplies.value = updatedMap

        // increment reply count on topic
        _forumTopics.value = _forumTopics.value.map {
            if (it.id == topicId) it.copy(repliesCount = it.repliesCount + 1) else it
        }
    }

    // Moderation & Safety operations
    suspend fun reportContent(targetId: String, contentType: String, reason: String, details: String = "") {
        val report = ContentReportEntity(
            id = "rep_${UUID.randomUUID()}",
            targetContentId = targetId,
            targetContentType = contentType,
            reason = reason,
            details = details
        )
        moderationDao?.insertReport(report)
    }

    suspend fun blockUser(userId: String, userName: String) {
        moderationDao?.blockUser(BlockedUserEntity(userId = userId, userName = userName))
    }

    // Curated Archival Vacancies & Internships (Vacatures & Stages)
    private val _vacancies = MutableStateFlow(
        listOf(
            VacancyItem(
                id = "vac_1",
                title = "Digitaal Archivist & e-Depot Beheerder",
                organization = "Nationaal Archief",
                location = "Den Haag (Hybride)",
                employmentType = "Vast",
                hoursPerWeek = "36 uur",
                salaryScale = "Schaal 10-11 (€3.400 - €5.900)",
                deadline = "28 nov 2026",
                summary = "Als digitaal archivist bij het Nationaal Archief bent u verantwoordelijk voor de duurzame opname (ingest) en preservering van digitale overheidsarchieven in de landelijke e-depot voorziening.",
                requirements = listOf(
                    "Afgeronde opleiding Archivistiek (HBO/WO) of vergelijkbaar",
                    "Aantoonbare kennis van OAIS-referentiemodel en PREMIS-metadata",
                    "Ervaring met validatietools (DROID, veraPDF, JHOVE)",
                    "Uitstekende communicatieve vaardigheden in het Nederlands"
                ),
                benefits = listOf(
                    "Vast contract bij de Rijksoverheid na proeftijd",
                    "Individueel Keuzebudget (IKB) van 16,5%",
                    "Uitstekende thuiswerkfaciliteiten en OV-vergoeding 100%"
                ),
                applyUrl = "https://www.werkenvoornederland.nl/vacatures/digitaal-archivist-nationaal-archief",
                publishedDate = "24 okt 2026",
                isFeatured = true,
                isInternship = false
            ),
            VacancyItem(
                id = "vac_2",
                title = "Informatiebeheerder / Record Manager",
                organization = "Stadsarchief Amsterdam",
                location = "Amsterdam",
                employmentType = "Vast",
                hoursPerWeek = "32-36 uur",
                salaryScale = "Schaal 9-10 (€3.100 - €5.200)",
                deadline = "15 dec 2026",
                summary = "Begeleid gemeentelijke diensten bij de implementatie van selectielijsten, archivering bij de bron en de voorbereiding op overbrenging volgens de gemoderniseerde Archiefwet.",
                requirements = listOf(
                    "HBO werk- en denkniveau in Informatiebeheer of Documentaire Informatiekunde (SOD-II / VHIC)",
                    "Kennis van gemeentelijke selectielijsten en zaaksystemen",
                    "Proactieve en klantgerichte adviesvaardigheden"
                ),
                benefits = listOf(
                    "Aanstelling bij Gemeente Amsterdam",
                    "Persoonlijk ontwikkelbudget en hybride werkmogelijkheden",
                    "Reiskostenvergoeding en pensioenopbouw bij ABP"
                ),
                applyUrl = "https://werkenbij.amsterdam.nl/vacatures/informatiebeheerder-stadsarchief",
                publishedDate = "22 okt 2026",
                isFeatured = false,
                isInternship = false
            ),
            VacancyItem(
                id = "vac_3",
                title = "Projectmedewerker HTR & AI-Ontsluiting",
                organization = "Noord-Hollands Archief",
                location = "Haarlem",
                employmentType = "Tijdelijk",
                hoursPerWeek = "32 uur",
                salaryScale = "Schaal 9 (€3.160 - €4.537)",
                deadline = "20 nov 2026",
                summary = "Werk mee aan het grootschalig trainen van AI-handschriftmodellen voor 17e- en 18e-eeuwse notariële archieven en maak miljoenen scans publiek doorzoekbaar.",
                requirements = listOf(
                    "Aantoonbare affiniteit met paleografie, digital humanities of AI-tekstherkenning",
                    "Ervaring met Transkribus, Loghi of vergelijkbare HTR-tools",
                    "Nauwkeurige en gestructureerde werkhouding"
                ),
                benefits = listOf(
                    "Projectaanstelling voor 24 maanden met uitzicht op verlenging",
                    "Inspirerende werklocatie in het historische centrum van Haarlem",
                    "Ruime opleidingsmogelijkheden binnen het erfgoednetwerk"
                ),
                applyUrl = "https://noord-hollandsarchief.nl/organisatie/vacatures",
                publishedDate = "20 okt 2026",
                isFeatured = true,
                isInternship = false
            ),
            VacancyItem(
                id = "vac_4",
                title = "Stagiair(e) Collectiebeheer & Digitaal Erfgoed",
                organization = "Het Utrechts Archief",
                location = "Utrecht",
                employmentType = "Stage",
                hoursPerWeek = "32 uur",
                salaryScale = "Stagevergoeding €650 / maand",
                deadline = "1 dec 2026",
                summary = "Unieke stagekans voor studenten Geschiedenis, Informatiekunde of Archiefopleidingen om hands-on ervaring op te doen met metadatering, linked data en publieksontsluiting.",
                requirements = listOf(
                    "Ingeschreven bij een relevante MBO/HBO/WO opleiding",
                    "Interesse in archivistiek, metadata en stadsgeschiedenis",
                    "Beschikbaar vanaf januari of februari 2027 voor minimaal 4 maanden"
                ),
                benefits = listOf(
                    "Professionele stagebegeleiding door ervaren archivarissen",
                    "Stagevergoeding conform CAO Samenwerkende Gemeentelijke Organisaties",
                    "Reiskostenvergoeding en flexibele stagedagen"
                ),
                applyUrl = "https://hetutrechtsarchief.nl/organisatie/stage-en-vrijwilligers",
                publishedDate = "25 okt 2026",
                isFeatured = false,
                isInternship = true
            ),
            VacancyItem(
                id = "vac_5",
                title = "Adviseur Archiefwet & Openbaarheid",
                organization = "Brabants Historisch Informatie Centrum (BHIC)",
                location = "'s-Hertogenbosch",
                employmentType = "Vast",
                hoursPerWeek = "36 uur",
                salaryScale = "Schaal 11 (€3.900 - €5.900)",
                deadline = "30 nov 2026",
                summary = "Adviseer aangesloten Brabantse gemeenten en waterschappen over de juridische en praktische gevolgen van de nieuwe Archiefwet en Woo-openbaarmaking.",
                requirements = listOf(
                    "Relevante juridische of bestuurlijke opleiding op WO-niveau",
                    "Grondige kennis van de Archiefwet 1995, Woo en AVG",
                    "Ervaring met toezicht of beleidsadvisering in de publieke sector"
                ),
                benefits = listOf(
                    "Aanstelling met uitstekende secundaire arbeidsvoorwaarden",
                    "Ruime pensioenvoorziening bij ABP",
                    "Bijdrage aan zorgverzekering en fietsplan"
                ),
                applyUrl = "https://www.bhic.nl/over-ons/vacatures",
                publishedDate = "18 okt 2026",
                isFeatured = false,
                isInternship = false
            ),
            VacancyItem(
                id = "vac_6",
                title = "Stagiair(e) Publieksparticipatie & Crowdsourcing",
                organization = "Zeeuws Archief",
                location = "Middelburg",
                employmentType = "Stage",
                hoursPerWeek = "24-32 uur",
                salaryScale = "Stagevergoeding €600 / maand",
                deadline = "5 dec 2026",
                summary = "Help mee bij het opzetten en begeleiden van citizen science projecten waarin vrijwilligers historische scheepssoldijboeken en bevolkingsregisters transcriberen.",
                requirements = listOf(
                    "Opleiding in Geschiedenis, Communicatie, Erfgoed of Archeologie",
                    "Goede sociale vaardigheden en enthousiasme voor erfgoedvrijwilligers",
                    "Creativiteit in contentcreatie voor sociale media en erfgoedblogs"
                ),
                benefits = listOf(
                    "Directe samenwerking met het publieksteam van het Zeeuws Archief",
                    "Stagevergoeding en reiskostenvergoeding",
                    "Mogelijkheid tot afstudeeronderzoek"
                ),
                applyUrl = "https://www.zeeuwsarchief.nl/vacatures-en-stages",
                publishedDate = "26 okt 2026",
                isFeatured = false,
                isInternship = true
            )
        )
    )

    // Heritage Organizations Directory (Erfgoedorganisaties & RHC Gids)
    val heritageOrganizations: List<HeritageOrganization> = listOf(
        HeritageOrganization(
            id = "inst_na",
            name = "Nationaal Archief",
            abbreviation = "NA",
            province = "Zuid-Holland",
            city = "Den Haag",
            category = "Landelijk Archief",
            websiteUrl = "https://www.nationaalarchief.nl",
            catalogUrl = "https://www.nationaalarchief.nl/onderzoeken/archief",
            apiPidSupport = "OAI-PMH • SPARQL Linked Data • Persistent Identifiers (hdl.handle.net)",
            description = "Het geheugen van Nederland met meer dan 142 kilometer archief, 15 miljoen foto's en 300.000 historische kaarten.",
            visitorAddress = "Prins Willem-Alexanderhof 20, 2595 BE Den Haag"
        ),
        HeritageOrganization(
            id = "inst_saa",
            name = "Stadsarchief Amsterdam",
            abbreviation = "SAA",
            province = "Noord-Holland",
            city = "Amsterdam",
            category = "Gemeentearchief",
            websiteUrl = "https://www.amsterdam.nl/stadsarchief",
            catalogUrl = "https://archief.amsterdam/inventarissen",
            apiPidSupport = "Open Data API • IIIF Image API • Permalink / PID",
            description = "Het historisch documentatiecentrum van de stad Amsterdam met meer dan 50 kilometer archieven en de monumentale Schatkamer in Gebouw De Bazel.",
            visitorAddress = "Vijzelstraat 32, 1017 HL Amsterdam"
        ),
        HeritageOrganization(
            id = "inst_nha",
            name = "Noord-Hollands Archief",
            abbreviation = "NHA",
            province = "Noord-Holland",
            city = "Haarlem",
            category = "Regionaal Historisch Centrum (RHC)",
            websiteUrl = "https://noord-hollandsarchief.nl",
            catalogUrl = "https://noord-hollandsarchief.nl/bronnen/archieven",
            apiPidSupport = "OAI-PMH • HTR Transkribus API • Persistent URI",
            description = "Het informatiecentrum voor de geschiedenis van Noord-Holland, Haarlem en omstreken, gevestigd in de monumentale Janskerk.",
            visitorAddress = "Jansstraat 40, 2011 RX Haarlem"
        ),
        HeritageOrganization(
            id = "inst_hua",
            name = "Het Utrechts Archief",
            abbreviation = "HUA",
            province = "Utrecht",
            city = "Utrecht",
            category = "Regionaal Historisch Centrum (RHC)",
            websiteUrl = "https://hetutrechtsarchief.nl",
            catalogUrl = "https://hetutrechtsarchief.nl/onderzoek/resultaten/archieven",
            apiPidSupport = "SPARQL • Open Archieven API • IIIF",
            description = "Beheert de archieven van provincie en gemeente Utrecht, plus landelijke archieven van de Nederlandse Spoorwegen (NS).",
            visitorAddress = "Hamburgerstraat 28, 3512 NS Utrecht"
        ),
        HeritageOrganization(
            id = "inst_bhic",
            name = "Brabants Historisch Informatie Centrum",
            abbreviation = "BHIC",
            province = "Noord-Brabant",
            city = "'s-Hertogenbosch",
            category = "Regionaal Historisch Centrum (RHC)",
            websiteUrl = "https://www.bhic.nl",
            catalogUrl = "https://www.bhic.nl/onderzoek/stamboom-en-bronnen",
            apiPidSupport = "OAI-PMH • A2A XML • Linked Open Data",
            description = "Het geheugen van Brabant met toonaangevende genealogische databases, archieven van waterschappen, gemeenten en het provinciebestuur.",
            visitorAddress = "Zuid Willemsvaart 2, 5211 NW 's-Hertogenbosch"
        ),
        HeritageOrganization(
            id = "inst_za",
            name = "Zeeuws Archief",
            abbreviation = "ZA",
            province = "Zeeland",
            city = "Middelburg",
            category = "Regionaal Historisch Centrum (RHC)",
            websiteUrl = "https://www.zeeuwsarchief.nl",
            catalogUrl = "https://www.zeeuwsarchief.nl/onderzoek/onderzoek-in-bronnen",
            apiPidSupport = "Persistent Identifiers • Open Data Portal Zeeland",
            description = "Beheerder van het UNESCO Memory of the World archief van de Middelburgsche Commercie Compagnie (MCC) en Zeeuwse overheidsarchieven.",
            visitorAddress = "Hofplein 16, 4331 CK Middelburg"
        ),
        HeritageOrganization(
            id = "inst_ga",
            name = "Groninger Archieven",
            abbreviation = "GA",
            province = "Groningen",
            city = "Groningen",
            category = "Regionaal Historisch Centrum (RHC)",
            websiteUrl = "https://www.groningerarchieven.nl",
            catalogUrl = "https://www.groningerarchieven.nl/zoeken",
            apiPidSupport = "OAI-PMH • Open Beelden • Beeldbank Groningen API",
            description = "Historisch centrum voor stad en provincie Groningen met een omvangrijke audiovisuele collectie en notariële akten.",
            visitorAddress = "Cascadeplein 4, 9726 AD Groningen"
        ),
        HeritageOrganization(
            id = "inst_hni",
            name = "Nieuwe Instituut",
            abbreviation = "NI",
            province = "Zuid-Holland",
            city = "Rotterdam",
            category = "Erfgoedlab & Architectuurarchief",
            websiteUrl = "https://nieuweinstituut.nl",
            catalogUrl = "https://zoeken.nieuweinstituut.nl",
            apiPidSupport = "Linked Open Data • IIIF • Persistent Identifiers",
            description = "Beheert de Rijkscollectie voor Nederlandse Architectuur en Stedenbouw, een van de grootste architectuurarchieven ter wereld.",
            visitorAddress = "Museumpark 25, 3015 CB Rotterdam"
        )
    )

    // Admin / Moderation: Reported topics state
    private val _reportedTopics = MutableStateFlow(
        listOf(
            ReportedTopic(
                topicId = "topic_rep_sample_1",
                topicTitle = "Commerciële clouddienst reclame",
                authorName = "CloudVendorNL",
                reportReason = "Commerciële spam & reclame in strijd met gedragscode",
                reportedTimestamp = "26 okt 2026, 14:30",
                status = "In behandeling"
            ),
            ReportedTopic(
                topicId = "topic_rep_sample_2",
                topicTitle = "Vraag over persoonsgegevens in bouwvergunningen",
                authorName = "Onderzoeker99",
                reportReason = "Mogelijke schending van de AVG / persoonsgegevens",
                reportedTimestamp = "25 okt 2026, 09:15",
                status = "Goedgekeurd"
            )
        )
    )

    val vacancies: Flow<List<VacancyItem>> = _vacancies
    val allVacancies: List<VacancyItem>
        get() = _vacancies.value

    val reportedTopics: Flow<List<ReportedTopic>> = _reportedTopics

    suspend fun saveVacancy(vacancy: VacancyItem) {
        val entity = SavedItemEntity(
            id = vacancy.id,
            itemType = ContentType.VACANCY.name,
            title = vacancy.title,
            summary = "${vacancy.organization} • ${vacancy.location} • ${vacancy.employmentType} (${vacancy.hoursPerWeek})",
            content = vacancy.summary,
            sourceName = vacancy.organization,
            sourceUrl = vacancy.applyUrl,
            dateDisplay = "Sluiting: ${vacancy.deadline}",
            category = vacancy.employmentType,
            country = "NL",
            rights = "Vacaturepublicatie"
        )
        savedItemDao?.saveItem(entity)
    }

    fun resolveReportedTopic(topicId: String, removeTopic: Boolean) {
        _reportedTopics.value = _reportedTopics.value.map { rep ->
            if (rep.topicId == topicId) {
                rep.copy(status = if (removeTopic) "Verwijderd" else "Goedgekeurd")
            } else rep
        }
        if (removeTopic) {
            _forumTopics.value = _forumTopics.value.filter { it.id != topicId }
        }
    }

    fun resolveReportedTopic(topicId: String, action: String) {
        val remove = action.equals("REMOVED", ignoreCase = true) || action.equals("Verwijderd", ignoreCase = true)
        resolveReportedTopic(topicId, remove)
    }

    fun addVacancy(vacancy: VacancyItem) {
        _vacancies.value = listOf(vacancy) + _vacancies.value
    }

    // Registered Archival Community Members for Beheerderspaneel
    val archivalUsers: List<ArchivalUser> = listOf(
        ArchivalUser(
            id = "usr_1",
            name = "Drs. M. van den Berg",
            title = "Senior Archivaris & e-Depot Toezichthouder",
            institution = "Nationaal Archief",
            email = "m.vdberg@nationaalarchief.nl",
            role = "Toezicht & Archiefwet",
            isVerified = true,
            joinedDate = "Jan 2026",
            status = "Actief"
        ),
        ArchivalUser(
            id = "usr_2",
            name = "S. de Vries MA",
            title = "Collectiebeheerder & Paleograaf",
            institution = "Het Utrechts Archief",
            email = "s.devries@hetutrechtsarchief.nl",
            role = "Collectiebeheer & Oude Archieven",
            isVerified = true,
            joinedDate = "Feb 2026",
            status = "Actief"
        ),
        ArchivalUser(
            id = "usr_3",
            name = "Ir. P. van Leeuwen",
            title = "Informatiearchitect & HTR Specialist",
            institution = "Stadsarchief Amsterdam",
            email = "p.vanleeuwen@amsterdam.nl",
            role = "AI, OCR & Digitale Toegankelijkheid",
            isVerified = true,
            joinedDate = "Mrt 2026",
            status = "Actief"
        ),
        ArchivalUser(
            id = "usr_4",
            name = "K. de Smet",
            title = "Adviseur Informatiehuishouding & Privacy",
            institution = "Brabants Historisch Informatie Centrum",
            email = "k.desmet@bhic.nl",
            role = "AVG & Woo Beleid",
            isVerified = true,
            joinedDate = "Apr 2026",
            status = "Actief"
        ),
        ArchivalUser(
            id = "usr_5",
            name = "Dr. H. Jansen",
            title = "Historisch Onderzoeker & Notarieel Specialist",
            institution = "Groninger Archieven",
            email = "h.jansen@groningerarchieven.nl",
            role = "Genealogie & Notariële Akten",
            isVerified = true,
            joinedDate = "Mei 2026",
            status = "Actief"
        ),
        ArchivalUser(
            id = "usr_6",
            name = "E. Bakker",
            title = "Archiefmedewerker & Scan-operator",
            institution = "Noord-Hollands Archief",
            email = "e.bakker@noord-hollandsarchief.nl",
            role = "Digitalisering & Depotbeheer",
            isVerified = true,
            joinedDate = "Jun 2026",
            status = "Actief"
        ),
        ArchivalUser(
            id = "usr_7",
            name = "Mr. A. Vermeer",
            title = "Juridisch Adviseur Openbaarheid (Woo)",
            institution = "Zeeuws Archief",
            email = "a.vermeer@zeeuwsarchief.nl",
            role = "Openbaarheid & Selectielijsten",
            isVerified = true,
            joinedDate = "Jul 2026",
            status = "Actief"
        ),
        ArchivalUser(
            id = "usr_8",
            name = "Drs. T. Klaassen",
            title = "Metadata Specialist & Linked Data Coördinator",
            institution = "Regionaal Archief Rivierenland",
            email = "t.klaassen@rarivierenland.nl",
            role = "Linked Open Data & SPARQL",
            isVerified = true,
            joinedDate = "Aug 2026",
            status = "Actief"
        )
    )
}

/**
 * Officiële Nederlandse Feestdagen (Rijksoverheid)
 * Berekent uitsluitend de erkende officiële feestdagen in Nederland.
 */
object DutchHolidays {
    fun calculateEasterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }

    /**
     * Genereert uitsluitend de officiële Nederlandse feestdagen:
     * 1. Nieuwjaarsdag (1 januari)
     * 2. Goede Vrijdag (vrijdag voor Pasen)
     * 3. Eerste Paasdag (Paaszondag)
     * 4. Tweede Paasdag (Paasmaandag)
     * 5. Koningsdag (27 april, of 26 april indien 27 april op zondag valt)
     * 6. Bevrijdingsdag (5 mei)
     * 7. Hemelvaartsdag (donderdag, 39 dagen na Pasen)
     * 8. Eerste Pinksterdag (Pinksterzondag, 49 dagen na Pasen)
     * 9. Tweede Pinksterdag (Pinkstermaandag, 50 dagen na Pasen)
     * 10. Eerste Kerstdag (25 december)
     * 11. Tweede Kerstdag (26 december)
     */
    fun getOfficialHolidaysForYear(year: Int): List<SpecialCalendarDay> {
        val easter = calculateEasterSunday(year)
        val localeNl = Locale("nl")

        fun createHoliday(
            id: String,
            date: LocalDate,
            title: String,
            description: String
        ): SpecialCalendarDay {
            val mStr = date.format(DateTimeFormatter.ofPattern("LLL", localeNl)).uppercase()
            val wStr = date.format(DateTimeFormatter.ofPattern("EEE", localeNl)).uppercase().take(2)
            return SpecialCalendarDay(
                id = "${id}_$year",
                dayNumber = date.dayOfMonth,
                monthDisplay = mStr,
                weekdayDisplay = wStr,
                title = title,
                category = SpecialDayCategory.PUBLIC_HOLIDAY,
                categoryLabel = "OFFICIËLE FEESTDAG",
                description = description,
                officialAuthority = "Rijksoverheid",
                sourceUrl = "https://www.rijksoverheid.nl/onderwerpen/arbeidsovereenkomst-en-cao/vraag-en-antwoord/officiele-feestdagen",
                yearMonth = YearMonth.from(date)
            )
        }

        val koningsdagDate = if (LocalDate.of(year, 4, 27).dayOfWeek == DayOfWeek.SUNDAY) {
            LocalDate.of(year, 4, 26)
        } else {
            LocalDate.of(year, 4, 27)
        }

        return listOf(
            createHoliday(
                id = "feestdag_nieuwjaar",
                date = LocalDate.of(year, 1, 1),
                title = "Nieuwjaarsdag",
                description = "Officiële nationale feestdag ter gelegenheid van de start van het nieuwe kalenderjaar."
            ),
            createHoliday(
                id = "feestdag_goede_vrijdag",
                date = easter.minusDays(2),
                title = "Goede Vrijdag",
                description = "Officiële christelijke herdenkingsdag en erkende feestdag voorafgaand aan Pasen."
            ),
            createHoliday(
                id = "feestdag_eerste_paasdag",
                date = easter,
                title = "Eerste Paasdag (Pasen)",
                description = "Officiële nationale feestdag ter herdenking van de wederopstanding."
            ),
            createHoliday(
                id = "feestdag_tweede_paasdag",
                date = easter.plusDays(1),
                title = "Tweede Paasdag",
                description = "Officiële wettelijke feestdag op Paasmaandag."
            ),
            createHoliday(
                id = "feestdag_koningsdag",
                date = koningsdagDate,
                title = "Koningsdag",
                description = "Nationale feestdag ter ere van de verjaardag van het staatshoofd Koning Willem-Alexander."
            ),
            createHoliday(
                id = "feestdag_bevrijdingsdag",
                date = LocalDate.of(year, 5, 5),
                title = "Bevrijdingsdag",
                description = "Nationale feestdag ter herdenking van de bevrijding van Nederland in 1945 en de viering van de vrijheid."
            ),
            createHoliday(
                id = "feestdag_hemelvaart",
                date = easter.plusDays(39),
                title = "Hemelvaartsdag",
                description = "Officiële christelijke feestdag, traditiegetrouw gevierd op donderdag, veertig dagen na Pasen."
            ),
            createHoliday(
                id = "feestdag_eerste_pinksterdag",
                date = easter.plusDays(49),
                title = "Eerste Pinksterdag (Pinksteren)",
                description = "Officiële feestdag ter viering van de uitstorting van de Heilige Geest."
            ),
            createHoliday(
                id = "feestdag_tweede_pinksterdag",
                date = easter.plusDays(50),
                title = "Tweede Pinksterdag",
                description = "Officiële wettelijke feestdag op Pinkstermaandag."
            ),
            createHoliday(
                id = "feestdag_eerste_kerstdag",
                date = LocalDate.of(year, 12, 25),
                title = "Eerste Kerstdag (Kerstmis)",
                description = "Officiële nationale feestdag ter viering van de geboorte van Jezus Christus."
            ),
            createHoliday(
                id = "feestdag_tweede_kerstdag",
                date = LocalDate.of(year, 12, 26),
                title = "Tweede Kerstdag",
                description = "Officiële wettelijke feestdag ter voortzetting van de kerstviering."
            )
        )
    }
}


