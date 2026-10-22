package com.example.data.repository

import com.example.data.local.ArchiefDatabase
import com.example.data.local.BlockedUserEntity
import com.example.data.local.ContentReportEntity
import com.example.data.local.SavedItemEntity
import com.example.data.model.ArchiveRecord
import com.example.data.model.ContentType
import com.example.data.model.Country
import com.example.data.model.DossierItem
import com.example.data.model.EventItem
import com.example.data.model.ForumReply
import com.example.data.model.ForumTopic
import com.example.data.model.NewsItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class ArchiefRepository(private val database: ArchiefDatabase) {

    private val savedItemDao = database.savedItemDao()
    private val moderationDao = database.moderationDao()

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
                summary = "Nieuwe internationale standaarden voor het veilig veiligstellen van kwetsbare digitale dragers en verouderde bestandsformaten in e-depots.",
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
    val events = listOf(
        EventItem(
            id = "event_0",
            title = "Vakoverleg KVAN Bestuur & Werkgroepen",
            organizer = "KVAN Kennisnetwerk",
            startTimestamp = System.currentTimeMillis() + 86400000L * 2, // in 2 days
            endTimestamp = System.currentTimeMillis() + 86400000L * 2 + 9000000L,
            dateDisplay = "23 okt 2026",
            timeDisplay = "10:00 - 12:30 CET",
            locationOrOnline = "Amersfoort / Hybride (Teams)",
            isOnline = false,
            language = "Nederlands",
            price = "Kosteloos voor werkgroepleden",
            registrationDeadline = "22 okt 2026",
            sourceUrl = "https://www.kvan.nl/agenda/vakoverleg-okt2026",
            lastVerifiedDate = "21 okt 2026",
            category = "Bijeenkomst",
            dayNumber = 23,
            monthDisplay = "OKT",
            weekdayDisplay = "VR",
            meetingFormat = "Hybride",
            speakers = "Drs. M. van Dijk (Voorzitter KVAN)",
            programSchedule = listOf(
                "10:00 Opening & Stand van zaken Archiefwet",
                "10:45 Ronde langs de vakafdelingen en e-depots",
                "11:45 Voorbereiding KVAN Archiefdagen",
                "12:15 Afsluitende actielijst & collegiale netwerklunch"
            )
        ),
        EventItem(
            id = "event_1",
            title = "KVAN Archiefdagen 2026: Archieven in Transitie",
            organizer = "Koninklijke Vereniging van Archivarissen in Nederland (KVAN)",
            startTimestamp = System.currentTimeMillis() + 86400000L * 5, // in 5 days
            endTimestamp = System.currentTimeMillis() + 86400000L * 6,
            dateDisplay = "26-27 okt 2026",
            timeDisplay = "09:30 - 17:00 CET",
            locationOrOnline = "Amersfoort / De Rijtuigenloods",
            isOnline = false,
            language = "Nederlands",
            price = "€195 (Leden) / €275 (Niet-leden)",
            registrationDeadline = "23 okt 2026",
            sourceUrl = "https://www.kvan.nl/evenementen/archiefdagen-2026",
            lastVerifiedDate = "21 okt 2026",
            category = "Congres",
            dayNumber = 26,
            monthDisplay = "OKT",
            weekdayDisplay = "MA",
            meetingFormat = "Fysiek",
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
        EventItem(
            id = "event_netwerk",
            title = "Ronde Tafel: e-Depot Beheerders & AI Innovaties",
            organizer = "KIA Kennisnetwerk Informatie en Archief",
            startTimestamp = System.currentTimeMillis() + 86400000L * 8,
            endTimestamp = System.currentTimeMillis() + 86400000L * 8 + 7200000L,
            dateDisplay = "29 okt 2026",
            timeDisplay = "13:30 - 15:30 CET",
            locationOrOnline = "Online via KIA Platform",
            isOnline = true,
            language = "Nederlands",
            price = "Kosteloos (Inschrijving vereist)",
            registrationDeadline = "28 okt 2026",
            sourceUrl = "https://kia.pleio.nl/events/ronde-tafel-edepot-ai",
            lastVerifiedDate = "21 okt 2026",
            category = "Bijeenkomst",
            dayNumber = 29,
            monthDisplay = "OKT",
            weekdayDisplay = "DO",
            meetingFormat = "Online",
            speakers = "Ir. P. van Leeuwen, K. de Smet",
            programSchedule = listOf(
                "13:30 Virtuele inloop en techniekcheck",
                "13:45 Presentatie pilot geautomatiseerde metadataverrijking",
                "14:30 Interactieve discussie: bewaartermijnen en validatietools",
                "15:15 Samenvatting en vervolgafspraken werkgroep"
            )
        ),
        EventItem(
            id = "event_2",
            title = "Webinar: Implementatie van het Toegankelijkheidsbeleid Digitaal Erfgoed",
            organizer = "Netwerk Digitaal Erfgoed & KIA",
            startTimestamp = System.currentTimeMillis() + 86400000L * 10,
            endTimestamp = System.currentTimeMillis() + 86400000L * 10 + 7200000L,
            dateDisplay = "31 okt 2026",
            timeDisplay = "14:00 - 16:00 CET",
            locationOrOnline = "Online (MS Teams)",
            isOnline = true,
            language = "Nederlands",
            price = "Kosteloos (Inschrijving verplicht)",
            registrationDeadline = "30 okt 2026",
            sourceUrl = "https://kia.pleio.nl/events/webinar-toegankelijkheid-2026",
            lastVerifiedDate = "20 okt 2026",
            category = "Webinar",
            dayNumber = 31,
            monthDisplay = "OKT",
            weekdayDisplay = "ZA",
            meetingFormat = "Online",
            speakers = "Sanne Bakker (NDE), Ing. M. Hendriks",
            programSchedule = listOf(
                "14:00 Welkom en introductie WCAG 2.2 richtlijnen voor erfgoedsites",
                "14:40 Praktijkcases: archiefinventarissen toegankelijk maken voor screenreaders",
                "15:30 Q&A en handige checklists voor uw organisatie"
            )
        ),
        EventItem(
            id = "event_4",
            title = "Masterclass: HTR-modellen trainen met Transkribus & Loghi",
            organizer = "Universiteit van Amsterdam & Nationaal Archief",
            startTimestamp = System.currentTimeMillis() + 86400000L * 14,
            endTimestamp = System.currentTimeMillis() + 86400000L * 14 + 14400000L,
            dateDisplay = "4 nov 2026",
            timeDisplay = "13:00 - 17:00 CET",
            locationOrOnline = "Den Haag, Nationaal Archief",
            isOnline = false,
            language = "Nederlands & Engels",
            price = "€85 (incl. studiemateriaal)",
            registrationDeadline = "1 nov 2026",
            sourceUrl = "https://www.nationaalarchief.nl/leren/masterclasses/htr-2026",
            lastVerifiedDate = "18 okt 2026",
            category = "Cursus",
            dayNumber = 4,
            monthDisplay = "NOV",
            weekdayDisplay = "WO",
            meetingFormat = "Fysiek",
            speakers = "Dr. A. van Strien (UvA), R. Jansen (Nationaal Archief)",
            programSchedule = listOf(
                "13:00 Introductie Machine Learning in Archieven",
                "14:00 Ground truth data voorbereiden en annoteren",
                "15:30 Een eigen model trainen en evalueren in de cloud",
                "16:45 Afronding & Uitgifte certificaat van deelname"
            )
        ),
        EventItem(
            id = "event_5",
            title = "Seminar: Duurzame E-mailarchivering & De Woo",
            organizer = "VNG & KVAN Werkgroep Overheidsinformatie",
            startTimestamp = System.currentTimeMillis() + 86400000L * 18,
            endTimestamp = System.currentTimeMillis() + 86400000L * 18 + 10800000L,
            dateDisplay = "8 nov 2026",
            timeDisplay = "10:00 - 13:00 CET",
            locationOrOnline = "Utrecht / Beatrix Theater",
            isOnline = false,
            language = "Nederlands",
            price = "€120",
            registrationDeadline = "5 nov 2026",
            sourceUrl = "https://vng.nl/agenda/seminar-emailarchivering-2026",
            lastVerifiedDate = "21 okt 2026",
            category = "Seminar",
            dayNumber = 8,
            monthDisplay = "NOV",
            weekdayDisplay = "ZO",
            meetingFormat = "Fysiek",
            speakers = "Mr. S. de Boer (Privacyjurist), Arjan Visser",
            programSchedule = listOf(
                "10:00 Ontvangst & Netwerkkoffie",
                "10:30 Juridische duiding: Capstone-methode en bewaartermijnen",
                "11:45 Praktische implementatie bij provincies en gemeenten",
                "12:45 Netwerklunch met sprekers"
            )
        ),
        EventItem(
            id = "event_3",
            title = "iPRES 2026: International Conference on Digital Preservation",
            organizer = "Digital Preservation Community / National Archives",
            startTimestamp = System.currentTimeMillis() + 86400000L * 24,
            endTimestamp = System.currentTimeMillis() + 86400000L * 28,
            dateDisplay = "14-18 nov 2026",
            timeDisplay = "Hele dagen",
            locationOrOnline = "Gent, België & Online Stream",
            isOnline = false,
            language = "Engels",
            price = "€450 (Vroegboekkorting)",
            registrationDeadline = "1 nov 2026",
            sourceUrl = "https://ipres2026.org/",
            lastVerifiedDate = "19 okt 2026",
            category = "Congres",
            dayNumber = 14,
            monthDisplay = "NOV",
            weekdayDisplay = "ZA",
            meetingFormat = "Hybride",
            speakers = "Keynote sprekers van UNESCO, Library of Congress & ICA",
            programSchedule = listOf(
                "14 nov: Pre-conference workshops & Werkgroepen",
                "15-17 nov: Hoofdconferentie, papers & paneldiscussies",
                "18 nov: Digital Preservation Hackathon & Archiefbezoeken"
            )
        )
    )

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
            institution = "Koninklijke Bibliotheek van België via Europeana",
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

    // Flow of forum topics filtered by blocked users
    val forumTopics: Flow<List<ForumTopic>> = combine(
        _forumTopics,
        moderationDao.getBlockedUserIds()
    ) { topics, blockedIds ->
        topics.filter { it.authorId !in blockedIds }
    }

    fun getRepliesForTopic(topicId: String): Flow<List<ForumReply>> {
        return combine(
            _forumReplies,
            moderationDao.getBlockedUserIds()
        ) { replyMap, blockedIds ->
            (replyMap[topicId] ?: emptyList()).filter { it.authorId !in blockedIds }
        }
    }

    // Saved reading list from Room
    val savedItems: Flow<List<SavedItemEntity>> = savedItemDao.getAllSavedItems()

    fun isItemSaved(id: String): Flow<Boolean> = savedItemDao.isItemSaved(id)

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
        savedItemDao.saveItem(entity)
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
        savedItemDao.saveItem(entity)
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
        savedItemDao.saveItem(entity)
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
        savedItemDao.saveItem(entity)
    }

    suspend fun removeItem(id: String) {
        savedItemDao.deleteItemById(id)
    }

    suspend fun clearSavedItems() {
        savedItemDao.clearAll()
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
        moderationDao.insertReport(report)
    }

    suspend fun blockUser(userId: String, userName: String) {
        moderationDao.blockUser(BlockedUserEntity(userId = userId, userName = userName))
    }
}
