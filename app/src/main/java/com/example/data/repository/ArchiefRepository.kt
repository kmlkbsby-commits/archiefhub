package com.example.data.repository

import com.example.data.local.ArchiefDatabase
import com.example.data.local.BlockedUserEntity
import com.example.data.local.ContentReportEntity
import com.example.data.local.ForumReplyEntity
import com.example.data.local.ForumTopicEntity
import com.example.data.local.NewsItemEntity
import com.example.data.local.RecentlyViewedEntity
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
import com.example.data.model.normalizeFirestoreSavedItemType
import com.example.util.LocalizedDateFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

class ArchiefRepository(
    private val database: ArchiefDatabase? = null,
    private val firestoreRepository: FirestoreRepository? = null
) {

    private val savedItemDao = database?.savedItemDao()
    private val newsDao = database?.newsDao()
    private val moderationDao = database?.moderationDao()
    private val forumDao = database?.forumDao()
    private val recentlyViewedDao = database?.recentlyViewedDao()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    private val syncMutex = Mutex()
    @Volatile
    private var lastSuccessfulSyncEpochMs: Long = 0L
    private val syncCooldownMs = 3 * 60 * 1000L

    private val _lastUpdatedTime = MutableStateFlow(
        LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
    )
    val lastUpdatedTime: StateFlow<String> = _lastUpdatedTime.asStateFlow()

    private val _inMemoryRecentlyViewed = MutableStateFlow<List<RecentlyViewedEntity>>(emptyList())

    // Curated Editorial News (MVP specifies max 3 Dutch + 3 International daily, verified by editor)
    private val _newsItems = MutableStateFlow(
        listOf(
            NewsItem(
                id = "news_nl_1",
                title = "Modernisering Archiefwet: focus op openbaarheid en digitale duurzaamheid",
                summary = "Het wetsvoorstel ter modernisering van de Archiefwet 1995 richt zich op een kortere overbrengingstermijn en actieve openbaarmaking van overheidsinformatie.",
                fullSummary = "De modernisering van de Nederlandse Archiefwet beoogt de overbrengingstermijn van overheidsdocumenten naar archiefinstellingen te verkorten van 20 naar 10 jaar. Voor archivarissen en informatiebeheerders betekent dit een transitie naar duurzame 'archivering bij de bron' (archiving by design). KVAN en het Nationaal Archief benadrukken dat gestandaardiseerde metadata (MDTO) en betrouwbare e-depots hiervoor essentieel zijn.",
                sourceName = "Nationaal Archief",
                sourceUrl = "https://www.nationaalarchief.nl/",
                publishedDate = "Actueel dossier",
                countryCode = "NL",
                languageCode = "nl",
                category = "Wetgeving & Beleid",
                rights = "Overheidspublicatie / CC0 1.0 Publiek Domein",
                verificationDate = "Geverifieerde bron (Nationaal Archief)",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_nl_2",
                title = "Handgeschreven Tekstherkenning (HTR) voor historische notariële akten",
                summary = "Open-source AI- en HTR-pijplijnen maken miljoenen vroegmoderne schepenakten en registers geautomatiseerd doorzoekbaar.",
                fullSummary = "Samenwerkingsverbanden van Nederlandse archiefinstellingen en onderzoeksclusters zetten HTR-modellen zoals Loghi en Transkribus in om moeilijk leesbare handschriften doorzoekbaar te maken op persoonsnamen en toponiemen, waarbij de oorspronkelijke scan en provenance altijd inzichtelijk blijven.",
                sourceName = "KVAN / KIA",
                sourceUrl = "https://www.kvan.nl/nieuws",
                publishedDate = "Vakoverzicht",
                countryCode = "NL",
                languageCode = "nl",
                category = "AI & OCR/HTR",
                rights = "Institutioneel nieuwsportaal",
                verificationDate = "Geverifieerde bron (KVAN)",
                readTimeMinutes = 3
            ),
            NewsItem(
                id = "news_nl_3",
                title = "Netwerk Digitaal Erfgoed (NDE): Referentiearchitectuur voor Linked Data",
                summary = "De NDE-richtlijnen verbinden erfgoedinstellingen en archiefbronnen via gestandaardiseerde URI's en het Termennetwerk.",
                fullSummary = "Het Netwerk Digitaal Erfgoed (NDE) ontwikkelt nationale afspraken en voorzieningen voor bruikbaar en duurzaam digitaal erfgoed. Door archiefinventarissen als Linked Open Data aan te bieden kunnen instellingen collecties verbinden zonder centrale opslag.",
                sourceName = "Netwerk Digitaal Erfgoed (NDE)",
                sourceUrl = "https://netwerkdigitaalerfgoed.nl/nieuws",
                publishedDate = "Vakoverzicht",
                countryCode = "NL",
                languageCode = "nl",
                category = "Metadata & Linked Data",
                rights = "NDE / CC BY-SA 4.0",
                verificationDate = "Geverifieerde bron (NDE)",
                readTimeMinutes = 5
            ),
            // International
            NewsItem(
                id = "news_int_1",
                title = "Digital Preservation Coalition (DPC): Guidance & BitCurator Workflows",
                summary = "Internationale praktijkrichtlijnen voor het veiligstellen van digitale dragers en bestandsformaten in e-depots conform OAIS.",
                fullSummary = "De Digital Preservation Coalition (DPC) biedt uitgebreide richtlijnen en de Digital Preservation Handbook voor duurzame bewaring van digitale archieven, digital forensics, fixity-controles en formaatmigratie.",
                sourceName = "Digital Preservation Coalition (DPC)",
                sourceUrl = "https://www.dpconline.org/digipres/guidance-and-good-practice",
                publishedDate = "Internationale standaard",
                countryCode = "INT",
                languageCode = "en",
                category = "Digitaal Bewaren",
                rights = "DPC Open Access Guidance",
                verificationDate = "Geverifieerde bron (DPC)",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_int_2",
                title = "Europeana Data Model (EDM): Europese interoperabiliteit voor erfgoedmetadata",
                summary = "Technische specificaties en documentatie voor het harmoniseren van archief- en collectiebeschrijvingen binnen Europeana.",
                fullSummary = "Het Europeana Data Model (EDM) biedt een semantisch kader dat archieven, bibliotheken en musea in staat stelt om objecten, vervaardigers, plaatsen en rechtenverklaringen gestandaardiseerd te ontsluiten op Europees niveau.",
                sourceName = "Europeana Pro",
                sourceUrl = "https://pro.europeana.eu/page/edm-documentation",
                publishedDate = "Europese standaard",
                countryCode = "INT",
                languageCode = "en",
                category = "Metadata & Linked Data",
                rights = "Europeana Pro / CC BY 4.0",
                verificationDate = "Geverifieerde bron (Europeana Pro)",
                readTimeMinutes = 3
            ),
            NewsItem(
                id = "news_int_3",
                title = "International Council on Archives (ICA): Wereldwijde archiefstandaarden & RiC",
                summary = "De International Council on Archives publiceert internationale richtlijnen voor archiefbeheer, Records in Contexts en duurzame opslag.",
                fullSummary = "De International Council on Archives (ICA) ondersteunt archivarissen wereldwijd met internationale beschrijvingsstandaarden zoals ISAD(G), ISAAR(CPF) en de ontologie Records in Contexts (RiC-O) voor moderne relationele archiefbeschrijving.",
                sourceName = "International Council on Archives (ICA)",
                sourceUrl = "https://www.ica.org/",
                publishedDate = "Internationale raad",
                countryCode = "INT",
                languageCode = "en",
                category = "Standaarden & Beleid",
                rights = "ICA Open Information",
                verificationDate = "Geverifieerde bron (ICA)",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_fr_1",
                title = "FranceArchives: Le portail national des archives de France",
                summary = "Het Franse nationale archiefportaal bundelt inventarissen en gedigitaliseerde archiefcollecties van departementale en nationale archieven.",
                fullSummary = "FranceArchives biedt één toegangspoort tot archiefinstellingen in heel Frankrijk, beheerd door het Service interministériel des Archives de France (SIAF), met richtlijnen voor openbare data, collectiebeschrijving en digitale toegankelijkheid.",
                sourceName = "FranceArchives (SIAF)",
                sourceUrl = "https://francearchives.gouv.fr/",
                publishedDate = "Nationaal portaal",
                countryCode = "FR",
                languageCode = "fr",
                category = "Digitalisering",
                rights = "Licence Ouverte / Open Licence 2.0",
                verificationDate = "Geverifieerde bron (FranceArchives)",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_es_1",
                title = "Portal de Archivos Españoles (PARES): Open toegang tot Spaanse rijksarchieven",
                summary = "Het Spaanse Ministerie van Cultuur ontsluit via PARES gedigitaliseerde archieven, waaronder het Archivo General de Indias en historische staatsarchieven.",
                fullSummary = "PARES is het officiële platform van het Spaanse Ministerie van Cultuur voor onderzoek en verspreiding van het Spaanse documentaire erfgoed. Onderzoekers vinden er hoge-resolutie scans en uitgebreide archiefbeschrijvingen uit Spaanse rijksarchieven.",
                sourceName = "Ministerio de Cultura / PARES",
                sourceUrl = "https://pares.cultura.gob.es/",
                publishedDate = "Nationaal portaal",
                countryCode = "ES",
                languageCode = "es",
                category = "Metadata & Linked Data",
                rights = "Ministerio de Cultura (España)",
                verificationDate = "Geverifieerde bron (PARES)",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_de_1",
                title = "Das Bundesarchiv: Zugänge zum deutschen Archivgut & Digitale Überlieferung",
                summary = "Het Duitse Bundesarchiv ontsluit federale archieven en standaarden voor elektronische tussenarchivering en duurzame bewaring.",
                fullSummary = "Das Bundesarchiv beheert documenten van de Duitse centrale overheidsorganen en stelt gedigitaliseerde archieven, zoekinstrumenten en richtlijnen voor langdurige digitale preservering beschikbaar via het officiële portaal.",
                sourceName = "Bundesarchiv Deutschland",
                sourceUrl = "https://www.bundesarchiv.de/",
                publishedDate = "Federaal portaal",
                countryCode = "DE",
                languageCode = "de",
                category = "Digitaal Bewaren",
                rights = "Bundesarchiv / Open Access",
                verificationDate = "Geverifieerde bron (Bundesarchiv)",
                readTimeMinutes = 4
            ),
            NewsItem(
                id = "news_uk_1",
                title = "The National Archives (UK): Digital Preservation & Archival Guidance",
                summary = "The National Archives in Kew biedt professionele richtlijnen voor informatiebeheer, digitaal bewaren en archiefontsluiting.",
                fullSummary = "The National Archives (UK) ondersteunt overheidsinstellingen en archiefprofessionals wereldwijd met DROID voor bestandsformaatidentificatie, PRONOM-register en leidraden voor duurzame openbaarmaking van archieven.",
                sourceName = "The National Archives (UK)",
                sourceUrl = "https://www.nationalarchives.gov.uk/",
                publishedDate = "Officieel portaal",
                countryCode = "UK",
                languageCode = "en",
                category = "Wetgeving & Beleid",
                rights = "Open Government Licence v3.0",
                verificationDate = "Geverifieerde bron (TNA UK)",
                readTimeMinutes = 4
            )
        )
    )

    // Curated Editorial Themadossiers (Verified institutional principles, zero invented names)
    val topicOfTheDay = DossierItem(
        id = "dossier_ai_1",
        title = "AI in het Archief: Verantwoorde Toepassing, Bronvermelding en Transparantie",
        subtitle = "Overzicht van archivistische principes rondom HTR, zoektechnologie en halucinatiepreventie.",
        expertReviewer = "Redactie ArchiefHub • Nationaal Archief & KVAN Kaders",
        summary = "Kunstmatige intelligentie biedt waardevolle ondersteuning bij het ontsluiten van omvangrijke tekst- en beeldcollecties, mits strikte methodologische controle en transparante bronverantwoording vooropstaan.",
        keyPoints = listOf(
            "AI vervangt nooit de authentieke archiefbron, maar fungeert als zoek- en ontsluitingsinstrument.",
            "Automatisch gegenereerde transcripties of samenvattingen moeten herleidbaar blijven naar het oorspronkelijke dossier.",
            "De archivistische context (herkomstbeginsel/provenance en ISAD(G)/RiC-hiërarchie) moet intact blijven.",
            "Voorkom speculatie of hallucinaties: verwijs uitsluitend naar geverifieerde archiefinstellingen en officiële portalen."
        ),
        sources = listOf(
            "Nationaal Archief Kennisbank",
            "UNESCO Ethics of Artificial Intelligence & Cultural Heritage",
            "KVAN Professionele Gedragslijn"
        ),
        publishedDate = "Redactioneel dossier"
    )

    val allDossiers = listOf(
        topicOfTheDay,
        DossierItem(
            id = "dossier_oais_2",
            title = "Het OAIS-referentiemodel in de praktijk van hedendaagse e-depots",
            subtitle = "Van SIP naar AIP en DIP: betrouwbare preservering conform ISO 14721.",
            expertReviewer = "Redactie ArchiefHub • ISO 14721 / DPC Richtlijnen",
            summary = "Het Open Archival Information System (OAIS) vormt het internationale referentiekader voor digitaal bewaren. Dit overzicht vat de zes kernfuncties en het gebruik van duurzame formaten samen.",
            keyPoints = listOf(
                "Duidelijke scheiding tussen Ingest, Archival Storage, Data Management, Administration, Preservation Planning en Access.",
                "Fixity checks (MD5/SHA-256 checksums) ter verificatie van bit-integriteit.",
                "Representatie-informatie (PREMIS / MDTO) essentieel om digitale bestanden op lange termijn leesbaar te houden."
            ),
            sources = listOf("ISO 14721:2012 OAIS Reference Model", "DPC Digital Preservation Handbook"),
            publishedDate = "Standaardenkader"
        ),
        DossierItem(
            id = "dossier_avg_3",
            title = "Openbaarheid, Beperkingen en de AVG bij Archiefoverbrenging",
            subtitle = "Balans tussen openbare transparantie en bescherming van de persoonlijke levenssfeer.",
            expertReviewer = "Redactie ArchiefHub • Archiefwet & AVG Art. 89 Kaders",
            summary = "Bij het overbrengen van overheidsarchieven naar een openbare archiefbewaarplaats gelden specifieke waarborgen voor archivering in het algemeen belang (artikel 89 AVG).",
            keyPoints = listOf(
                "Artikel 89 AVG biedt juridische kaders en waarborgen voor wetenschappelijk, historisch en archiefonderzoek.",
                "Openbaarheidsbeperkingen worden bij overbrenging gemotiveerd vastgelegd conform de Archiefwet.",
                "Raadpleeg altijd de voorwaarden van de beherende archiefbewaarplaats voordat scans of persoonsgegevens worden hergebruikt."
            ),
            sources = listOf("Autoriteit Persoonsgegevens", "Verordening (EU) 2016/679 (AVG) & Archiefwet 1995"),
            publishedDate = "Juridisch kader"
        )
    )

    @Volatile
    private var cachedEventsDate: LocalDate? = null
    @Volatile
    private var cachedEvents: List<EventItem> = emptyList()

    private val eventsLock = Any()

    // Events Calendar (Seminars, Congressen, Cursussen, Webinars, Bijeenkomsten)
    // Cached per LocalDate to avoid allocating ZonedDateTime lists on every read
    val events: List<EventItem>
        get() {
            val today = LocalDate.now()
            val existing = cachedEvents
            if (cachedEventsDate == today && existing.isNotEmpty()) {
                return existing
            }
            return synchronized(eventsLock) {
                val recheck = cachedEvents
                if (cachedEventsDate == today && recheck.isNotEmpty()) {
                    recheck
                } else {
                    val built = buildCurrentEvents(today)
                    cachedEvents = built
                    cachedEventsDate = today
                    built
                }
            }
        }

    private fun buildCurrentEvents(today: LocalDate = LocalDate.now()): List<EventItem> {
        val monthYearFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.forLanguageTag("nl-NL"))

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
            val monthStr = LocalizedDateFormatter.getMonthAbbr(targetDate.monthValue, "nl").uppercase()
            val weekdayStr = LocalizedDateFormatter.getWeekdayAbbr(targetDate, "nl")
            val dateDisplay = "${targetDate.dayOfMonth} ${LocalizedDateFormatter.getMonthAbbr(targetDate.monthValue, "nl")} ${targetDate.year}"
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
                registrationDeadline = "${targetDate.minusDays(1).dayOfMonth} ${targetDate.format(monthYearFormatter)}",
                sourceUrl = sourceUrl,
                lastVerifiedDate = "${today.dayOfMonth} ${today.format(monthYearFormatter)}",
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
                title = "KVAN Vakbijeenkomst & Werkgroepen",
                organizer = "KVAN Kennisnetwerk",
                targetDate = today,
                startHour = 10, startMin = 0, endHour = 12, endMin = 30,
                category = "Bijeenkomst",
                meetingFormat = "Zie officieel portaal",
                isOnline = false,
                locationOrOnline = "KVAN Agenda (Landelijk / Online)",
                price = "Zie KVAN-portaal",
                sourceUrl = "https://www.kvan.nl/agenda",
                speakers = "Koninklijke Vereniging van Archivarissen in Nederland",
                programSchedule = listOf(
                    "Raadpleeg het actuele programma via www.kvan.nl/agenda",
                    "Onderwerpen: Archiefwet, e-depot en informatiebeheer"
                )
            ),
            createEvent(
                id = "event_1",
                title = "KVAN Archiefdagen & Vakcongressen",
                organizer = "Koninklijke Vereniging van Archivarissen in Nederland (KVAN)",
                targetDate = today.plusDays(3),
                startHour = 9, startMin = 30, endHour = 17, endMin = 0,
                category = "Congres",
                meetingFormat = "Fysiek / Hybride",
                isOnline = false,
                locationOrOnline = "Nederland (Zie KVAN-agenda)",
                price = "Zie officiële registratie",
                sourceUrl = "https://www.kvan.nl/agenda",
                speakers = "KVAN & Archiefpartners",
                programSchedule = listOf(
                    "Bekijk de actuele congresdata, sprekers en aanmelding op www.kvan.nl/agenda"
                )
            ),
            createEvent(
                id = "event_netwerk",
                title = "KIA Kennissessies: e-Depot & Informatiehuishouding",
                organizer = "KIA Kennisnetwerk Informatie en Archief",
                targetDate = today.plusDays(6),
                startHour = 13, startMin = 30, endHour = 15, endMin = 30,
                category = "Bijeenkomst",
                meetingFormat = "Online",
                isOnline = true,
                locationOrOnline = "Online via KIA Platform",
                price = "Kosteloos (Zie KIA)",
                sourceUrl = "https://kia.pleio.nl/",
                speakers = "Kennisnetwerk Informatie en Archief (KIA)",
                programSchedule = listOf(
                    "Overleg en kennisdeling via het officiële KIA-platform (kia.pleio.nl)"
                )
            ),
            createEvent(
                id = "event_2",
                title = "Netwerk Digitaal Erfgoed (NDE) Bijeenkomsten",
                organizer = "Netwerk Digitaal Erfgoed (NDE)",
                targetDate = today.plusDays(9),
                startHour = 14, startMin = 0, endHour = 16, endMin = 0,
                category = "Webinar",
                meetingFormat = "Online",
                isOnline = true,
                locationOrOnline = "Online (NDE Agenda)",
                price = "Kosteloos (Zie NDE)",
                sourceUrl = "https://netwerkdigitaalerfgoed.nl/agenda",
                speakers = "Netwerk Digitaal Erfgoed",
                programSchedule = listOf(
                    "Bekijk actuele NDE webinars en workshops op netwerkdigitaalerfgoed.nl/agenda"
                )
            ),
            createEvent(
                id = "event_4",
                title = "Nationaal Archief: Lezingen & Workshops",
                organizer = "Nationaal Archief",
                targetDate = today.plusDays(13),
                startHour = 13, startMin = 0, endHour = 17, endMin = 0,
                category = "Cursus",
                meetingFormat = "Fysiek / Hybride",
                isOnline = false,
                locationOrOnline = "Den Haag, Nationaal Archief",
                price = "Zie website Nationaal Archief",
                sourceUrl = "https://www.nationaalarchief.nl/beleven/agenda",
                speakers = "Nationaal Archief (Den Haag)",
                programSchedule = listOf(
                    "Bekijk het officiële activiteitenoverzicht op www.nationaalarchief.nl/beleven/agenda"
                )
            ),
            createEvent(
                id = "event_5",
                title = "Gelders Archief: Cursussen & Publieksactiviteiten",
                organizer = "Gelders Archief",
                targetDate = today.plusDays(17),
                startHour = 10, startMin = 0, endHour = 13, endMin = 0,
                category = "Seminar",
                meetingFormat = "Fysiek / Online",
                isOnline = false,
                locationOrOnline = "Arnhem, Westervoortsedijk 67-D",
                price = "Zie Gelders Archief",
                sourceUrl = "https://www.geldersarchief.nl/",
                speakers = "Gelders Archief (Arnhem)",
                programSchedule = listOf(
                    "Bezoek www.geldersarchief.nl voor lezingen, cursussen paleografie en exposities"
                )
            ),
            createEvent(
                id = "event_3",
                title = "Digital Preservation Coalition (DPC): Events & Training",
                organizer = "Digital Preservation Coalition",
                targetDate = today.plusDays(24),
                startHour = 9, startMin = 0, endHour = 17, endMin = 30,
                category = "Congres",
                meetingFormat = "Online / Hybride",
                isOnline = true,
                locationOrOnline = "Internationaal / Online",
                price = "Zie DPC-portaal",
                sourceUrl = "https://www.dpconline.org/",
                speakers = "Digital Preservation Coalition (DPC)",
                programSchedule = listOf(
                    "Actuele internationale cursussen en bijeenkomsten op www.dpconline.org"
                )
            ),
            createEvent(
                id = "event_past_1",
                title = "NDE & Erfgoednetwerk Terugblik",
                organizer = "Netwerk Digitaal Erfgoed (NDE)",
                targetDate = today.minusDays(7),
                startHour = 10, startMin = 0, endHour = 16, endMin = 0,
                category = "Seminar",
                meetingFormat = "Fysiek / Online",
                isOnline = false,
                locationOrOnline = "Nederland (NDE Agenda)",
                price = "Kosteloos",
                sourceUrl = "https://netwerkdigitaalerfgoed.nl/agenda",
                speakers = "Netwerk Digitaal Erfgoed",
                programSchedule = listOf(
                    "Raadpleeg verslagen en bijeenkomsten via netwerkdigitaalerfgoed.nl/agenda"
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


    // Verified Official Archive Catalog Entry Points
    val archiveRecords = listOf(
        ArchiveRecord(
            id = "rec_na_1",
            title = "Archief van de Staten-Generaal (1576-1796) — Toegang 1.01.02",
            institution = "Nationaal Archief (Den Haag)",
            persistentUrl = "https://www.nationaalarchief.nl/onderzoeken/archief/1.01.02",
            datePeriod = "1576-1796",
            collectionName = "1.01.02 Staten-Generaal",
            description = "Officiële inventaris van resoluties, tractaten en akten van de Staten-Generaal der Verenigde Nederlanden bij het Nationaal Archief.",
            rightsStatement = "Publiek Domein / CC0 (Nationaal Archief)",
            rightsUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            catalogType = "Nationaal Archief"
        ),
        ArchiveRecord(
            id = "rec_oa_2",
            title = "Inventarissen & Notariële Archieven — Stadsarchief Amsterdam",
            institution = "Stadsarchief Amsterdam",
            persistentUrl = "https://archief.amsterdam/inventarissen",
            datePeriod = "16e eeuw - heden",
            collectionName = "Archiefinventarissen Stadsarchief Amsterdam",
            description = "Rechtstreekse toegang tot alle beschreven archieven, notariële akten en doop-, trouw- en begraafboeken van Amsterdam.",
            rightsStatement = "Open Toegang / CC0",
            rightsUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            catalogType = "Stadsarchief Amsterdam"
        ),
        ArchiveRecord(
            id = "rec_eu_3",
            title = "Europeana Cultureel Erfgoedportaal",
            institution = "Europeana Foundation",
            persistentUrl = "https://www.europeana.eu/",
            datePeriod = "Historisch - heden",
            collectionName = "Europeana Digitale Collecties",
            description = "Miljoenen gedigitaliseerde archiefstukken, boeken, kaarten en audiovisuele bronnen uit meer dan 3.000 Europese erfgoedinstellingen.",
            rightsStatement = "Diverse open licenties (RightsStatements.org)",
            rightsUrl = "https://www.europeana.eu/",
            catalogType = "Europeana"
        ),
        ArchiveRecord(
            id = "rec_oa_4",
            title = "Open Archieven — Genealogische & Burgerlijke Bronnen",
            institution = "Open Archieven",
            persistentUrl = "https://www.openarchieven.nl/",
            datePeriod = "16e - 20e eeuw",
            collectionName = "Open Data Nederlandse & Belgische archieven",
            description = "Doorzoek historische persoonsgegevens en akten afkomstig uit open datasets van regionale en gemeentelijke archiefinstellingen.",
            rightsStatement = "Open Data / CC0 / CC-BY",
            rightsUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            catalogType = "Open Archieven"
        ),
        ArchiveRecord(
            id = "rec_ga_5",
            title = "Gelders Archief — Archieven en Bronnen uit Gelderland",
            institution = "Gelders Archief (Arnhem)",
            persistentUrl = "https://www.geldersarchief.nl/",
            datePeriod = "9e eeuw - heden",
            collectionName = "Ruim 2.500 Gelderse archieven",
            description = "Beheert meer dan 38 kilometer archief vanaf de 9e eeuw (Keppel Fragment), rechterlijke archieven, kadastrale kaarten en burgerlijke stand.",
            rightsStatement = "Publiek Domein / Open Data (Gelders Archief)",
            rightsUrl = "https://www.geldersarchief.nl/",
            catalogType = "Gelders Archief"
        )
    )

    // Community Forum Topics - Clean slate for genuine user-created topics
    private val _forumTopics = MutableStateFlow<List<ForumTopic>>(emptyList())

    private val _forumReplies = MutableStateFlow<Map<String, List<ForumReply>>>(emptyMap())

    val newsItems: Flow<List<NewsItem>> = if (newsDao != null) {
        combine(_newsItems, newsDao.getAllCachedNews()) { curated, cached ->
            val cachedItems = cached.map { entity ->
                NewsItem(
                    id = entity.id,
                    title = entity.title,
                    summary = entity.summary,
                    fullSummary = entity.fullSummary,
                    sourceName = entity.sourceName,
                    sourceUrl = entity.sourceUrl,
                    publishedDate = entity.publishedDate,
                    countryCode = entity.countryCode,
                    languageCode = entity.languageCode,
                    category = entity.category,
                    rights = entity.rights,
                    verificationDate = entity.verificationDate,
                    readTimeMinutes = entity.readTimeMinutes,
                    publishedEpochMillis = entity.publishedEpochMillis
                )
            }
            (cachedItems + curated).distinctBy { it.id }
        }
    } else {
        _newsItems
    }

    fun fetchArchiveNews(location: String): Flow<List<NewsItem>> {
        return newsItems.map { list ->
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

    /**
     * Synchronizes latest official Rijksoverheid RSS items when online and caches them in Room.
     * Uses single-flight synchronization and a 3-minute cooldown unless [force] is true.
     * Returns true when the sync succeeded (or cache is fresh), false when fetching failed.
     */
    suspend fun syncLatestArchiveData(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val nowMs = System.currentTimeMillis()
            if (!force && lastSuccessfulSyncEpochMs > 0L && (nowMs - lastSuccessfulSyncEpochMs) < syncCooldownMs) {
                return@withLock true
            }

            val fetched = fetchRijksoverheidRssItems("https://feeds.rijksoverheid.nl/nieuws.rss")
                ?: return@withLock false

            _lastUpdatedTime.value = LocalTime.now().format(TIME_HH_MM_FORMATTER)
            lastSuccessfulSyncEpochMs = System.currentTimeMillis()

            if (fetched.isNotEmpty()) {
                val existingIds = _newsItems.value.map { it.id }.toSet()
                val newUnique = fetched.filter { it.id !in existingIds }
                if (newUnique.isNotEmpty()) {
                    _newsItems.value = (newUnique + _newsItems.value).distinctBy { it.id }
                    newsDao?.insertAll(
                        newUnique.map { item ->
                            NewsItemEntity(
                                id = item.id,
                                title = item.title,
                                summary = item.summary,
                                fullSummary = item.fullSummary,
                                sourceName = item.sourceName,
                                sourceUrl = item.sourceUrl,
                                publishedDate = item.publishedDate,
                                countryCode = item.countryCode,
                                languageCode = item.languageCode,
                                category = item.category,
                                rights = item.rights,
                                verificationDate = item.verificationDate,
                                readTimeMinutes = item.readTimeMinutes,
                                publishedEpochMillis = item.publishedEpochMillis
                            )
                        }
                    )
                }
            }
            true
        }
    }

    private fun fetchRijksoverheidRssItems(feedUrl: String): List<NewsItem>? {
        return try {
            val request = Request.Builder()
                .url(feedUrl)
                .header("User-Agent", "ArchiefHub/1.0 (Android; Culture & Archives)")
                .build()
            val xml = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return null
                }
                response.body?.string().orEmpty()
            }
            if (xml.isBlank()) return emptyList()

            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            val results = mutableListOf<NewsItem>()
            var inItem = false
            var tagName = ""
            var title = ""
            var link = ""
            var desc = ""
            var pubDate = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && results.size < 3) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        tagName = parser.name ?: ""
                        if (tagName.equals("item", ignoreCase = true)) {
                            inItem = true
                            title = ""
                            link = ""
                            desc = ""
                            pubDate = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inItem) {
                            val txt = parser.text.orEmpty()
                            when {
                                tagName.equals("title", ignoreCase = true) -> title += txt
                                tagName.equals("link", ignoreCase = true) -> link += txt
                                tagName.equals("description", ignoreCase = true) -> desc += txt
                                tagName.equals("pubDate", ignoreCase = true) -> pubDate += txt
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("item", ignoreCase = true) && inItem) {
                            inItem = false
                            val cleanTitle = title.trim()
                            val cleanLink = link.trim()
                            val cleanDesc = desc.replace(Regex("<[^>]*>"), "").trim()
                            val relevant = cleanTitle.contains("archief", ignoreCase = true) ||
                                cleanTitle.contains("erfgoed", ignoreCase = true) ||
                                cleanTitle.contains("open", ignoreCase = true) ||
                                cleanTitle.contains("cultuur", ignoreCase = true) ||
                                cleanTitle.contains("informatie", ignoreCase = true) ||
                                cleanTitle.contains("digitaal", ignoreCase = true)
                            if (cleanTitle.isNotBlank() && cleanLink.startsWith("https://") && relevant) {
                                results.add(
                                    NewsItem(
                                        id = "rss_ro_${cleanLink.hashCode()}",
                                        title = cleanTitle,
                                        summary = cleanDesc.ifBlank { cleanTitle },
                                        fullSummary = cleanDesc.ifBlank { cleanTitle },
                                        sourceName = "Rijksoverheid (Live RSS)",
                                        sourceUrl = cleanLink,
                                        publishedDate = pubDate.take(16).ifBlank { "Live" },
                                        countryCode = "NL",
                                        languageCode = "nl",
                                        category = "Wetgeving & Beleid",
                                        rights = "Rijksoverheid Open Data / CC0",
                                        verificationDate = "Live gesynchroniseerd uit Rijksoverheid RSS",
                                        readTimeMinutes = 3
                                    )
                                )
                            }
                        }
                        tagName = ""
                    }
                }
                eventType = parser.next()
            }
            results
        } catch (_: Exception) {
            null
        }
    }

    // Flow of forum topics filtered by blocked users and persisted in Room
    val forumTopics: Flow<List<ForumTopic>> = if (forumDao != null) {
        val blockedFlow = moderationDao?.getBlockedUserIds() ?: MutableStateFlow(emptyList())
        combine(forumDao.getAllTopics(), blockedFlow, _forumTopics) { dbEntities, blockedIds, memoryTopics ->
            val blockedSet = blockedIds.toSet()
            if (dbEntities.isNotEmpty()) {
                val dbTopics = dbEntities.filter { it.authorId !in blockedSet }.map { entity ->
                    ForumTopic(
                        id = entity.id,
                        channelId = entity.channelId,
                        title = entity.title,
                        content = entity.content,
                        authorName = entity.authorName,
                        authorInstitution = entity.authorInstitution,
                        timestamp = entity.timestamp,
                        repliesCount = entity.repliesCount,
                        isPinned = entity.isPinned,
                        isDemo = entity.isDemo,
                        authorId = entity.authorId
                    )
                }
                // Also merge any memory seed topics that are not in DB
                val dbIds = dbTopics.map { it.id }.toSet()
                val extraSeed = memoryTopics.filter { it.id !in dbIds && it.authorId !in blockedSet }
                dbTopics + extraSeed
            } else {
                memoryTopics.filter { it.authorId !in blockedSet }
            }
        }
    } else {
        moderationDao?.let { dao ->
            combine(_forumTopics, dao.getBlockedUserIds()) { topics, blockedIds ->
                val blockedSet = blockedIds.toSet()
                topics.filter { it.authorId !in blockedSet }
            }
        } ?: _forumTopics
    }

    fun getRepliesForTopic(topicId: String): Flow<List<ForumReply>> {
        val blockedFlow = moderationDao?.getBlockedUserIds() ?: MutableStateFlow(emptyList())
        return if (forumDao != null) {
            combine(forumDao.getRepliesForTopic(topicId), blockedFlow, _forumReplies) { dbEntities, blockedIds, memoryReplies ->
                val blockedSet = blockedIds.toSet()
                val dbReplies = dbEntities.filter { it.authorId !in blockedSet }.map { entity ->
                    ForumReply(
                        id = entity.id,
                        topicId = entity.topicId,
                        authorName = entity.authorName,
                        authorInstitution = entity.authorInstitution,
                        content = entity.content,
                        timestamp = entity.timestamp,
                        authorId = entity.authorId
                    )
                }
                if (dbReplies.isNotEmpty()) {
                    dbReplies
                } else {
                    (memoryReplies[topicId] ?: emptyList()).filter { it.authorId !in blockedSet }
                }
            }
        } else {
            moderationDao?.let { dao ->
                combine(_forumReplies, dao.getBlockedUserIds()) { replyMap, blockedIds ->
                    val blockedSet = blockedIds.toSet()
                    (replyMap[topicId] ?: emptyList()).filter { it.authorId !in blockedSet }
                }
            } ?: _forumReplies.map { it[topicId] ?: emptyList() }
        }
    }

    // Saved reading list from Room
    val savedItems: Flow<List<SavedItemEntity>> = savedItemDao?.getAllSavedItems() ?: MutableStateFlow(emptyList())

    fun isItemSaved(id: String): Flow<Boolean> = savedItemDao?.isItemSaved(id) ?: MutableStateFlow(false)

    suspend fun syncSavedItemsFromCloud(cloudItems: List<SavedItemEntity>) {
        if (savedItemDao != null && cloudItems.isNotEmpty()) {
            savedItemDao.saveAll(cloudItems)
        }
    }

    suspend fun saveNewsItem(news: NewsItem) {
        val entity = SavedItemEntity(
            id = news.id,
            itemType = normalizeFirestoreSavedItemType(ContentType.NEWS.name),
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
        firestoreRepository?.takeIf { it.currentUser() != null }?.upsertSavedItem(entity)
    }

    suspend fun saveEventItem(event: EventItem) {
        val entity = SavedItemEntity(
            id = event.id,
            itemType = normalizeFirestoreSavedItemType(ContentType.EVENT.name),
            title = event.title,
            summary = "${event.dateDisplay} • ${event.locationOrOnline} • ${event.organizer}",
            content = "${event.organizer}\n${event.timeDisplay} (${event.timeZone})\n${event.price}\n${event.registrationDeadline}",
            sourceName = event.organizer,
            sourceUrl = event.sourceUrl,
            dateDisplay = event.dateDisplay,
            category = event.category,
            country = "NL",
            rights = "Public Event Information"
        )
        savedItemDao?.saveItem(entity)
        firestoreRepository?.takeIf { it.currentUser() != null }?.upsertSavedItem(entity)
    }

    suspend fun saveDossierItem(dossier: DossierItem) {
        val entity = SavedItemEntity(
            id = dossier.id,
            itemType = normalizeFirestoreSavedItemType(ContentType.DOSSIER.name),
            title = dossier.title,
            summary = dossier.subtitle,
            content = "${dossier.summary}\n\n" + dossier.keyPoints.joinToString("\n• ", "• "),
            sourceName = dossier.expertReviewer,
            sourceUrl = "https://www.nationaalarchief.nl/",
            dateDisplay = dossier.publishedDate,
            category = "Themadossier",
            country = "NL",
            rights = dossier.rights
        )
        savedItemDao?.saveItem(entity)
        firestoreRepository?.takeIf { it.currentUser() != null }?.upsertSavedItem(entity)
    }

    suspend fun saveArchiveRecord(record: ArchiveRecord) {
        val entity = SavedItemEntity(
            id = record.id,
            itemType = normalizeFirestoreSavedItemType(ContentType.ARCHIVE_RECORD.name),
            title = record.title,
            summary = "${record.institution} • ${record.datePeriod} • ${record.collectionName}",
            content = "${record.description}\n\nPID: ${record.persistentUrl}",
            sourceName = record.institution,
            sourceUrl = record.persistentUrl,
            dateDisplay = record.datePeriod,
            category = record.catalogType,
            country = "NL",
            rights = record.rightsStatement
        )
        savedItemDao?.saveItem(entity)
        firestoreRepository?.takeIf { it.currentUser() != null }?.upsertSavedItem(entity)
    }

    suspend fun removeItem(id: String) {
        savedItemDao?.deleteItemById(id)
        firestoreRepository?.takeIf { it.currentUser() != null }?.deleteSavedItem(id)
    }

    suspend fun clearSavedItems() {
        savedItemDao?.clearAll()
        firestoreRepository?.takeIf { it.currentUser() != null }?.clearAllSavedItems()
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
        if (forumDao != null) {
            forumDao.insertTopic(
                ForumTopicEntity(
                    id = newTopic.id,
                    channelId = newTopic.channelId,
                    title = newTopic.title,
                    content = newTopic.content,
                    authorName = newTopic.authorName,
                    authorInstitution = newTopic.authorInstitution,
                    timestamp = newTopic.timestamp,
                    repliesCount = newTopic.repliesCount,
                    isPinned = newTopic.isPinned,
                    isDemo = newTopic.isDemo,
                    authorId = newTopic.authorId
                )
            )
        }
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
        if (forumDao != null) {
            forumDao.insertReply(
                ForumReplyEntity(
                    id = newReply.id,
                    topicId = newReply.topicId,
                    authorName = newReply.authorName,
                    authorInstitution = newReply.authorInstitution,
                    content = newReply.content,
                    timestamp = newReply.timestamp,
                    authorId = newReply.authorId
                )
            )
            forumDao.incrementReplyCount(topicId)
        }
        val currentReplies = _forumReplies.value[topicId] ?: emptyList()
        val updatedMap = _forumReplies.value.toMutableMap()
        updatedMap[topicId] = currentReplies + newReply
        _forumReplies.value = updatedMap

        // increment reply count on topic
        _forumTopics.value = _forumTopics.value.map {
            if (it.id == topicId) it.copy(repliesCount = it.repliesCount + 1) else it
        }
    }

    // Moderation & Safety operations + Bug Reports
    suspend fun reportContent(targetId: String, contentType: String, reason: String, details: String = "") {
        val reportId = "rep_${UUID.randomUUID()}"
        val report = ContentReportEntity(
            id = reportId,
            targetContentId = targetId,
            targetContentType = contentType,
            reason = reason,
            details = details
        )
        moderationDao?.insertReport(report)
        val formattedTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val newReport = ReportedTopic(
            topicId = targetId,
            topicTitle = if (contentType == "BUG_REPORT") "Probleemmelding ($targetId)" else "Gemeld bericht ($targetId)",
            authorName = details.ifBlank { "Gebruiker" },
            reportReason = reason,
            reportedTimestamp = "Vandaag, $formattedTime",
            status = "In behandeling"
        )
        _reportedTopics.value = listOf(newReport) + _reportedTopics.value
    }

    suspend fun blockUser(userId: String, userName: String) {
        moderationDao?.blockUser(BlockedUserEntity(userId = userId, userName = userName))
    }

    // Recently Viewed persistence
    val recentlyViewed: Flow<List<RecentlyViewedEntity>> =
        recentlyViewedDao?.getRecentItems() ?: _inMemoryRecentlyViewed

    suspend fun recordRecentlyViewed(id: String, itemType: String, title: String, sourceName: String) {
        val entity = RecentlyViewedEntity(
            id = id,
            itemType = itemType,
            title = title,
            sourceName = sourceName,
            viewedTimestamp = System.currentTimeMillis()
        )
        recentlyViewedDao?.insertOrUpdate(entity)
        _inMemoryRecentlyViewed.value = (listOf(entity) + _inMemoryRecentlyViewed.value.filter { it.id != id }).take(12)
    }

    suspend fun clearRecentlyViewed() {
        recentlyViewedDao?.clearAll()
        _inMemoryRecentlyViewed.value = emptyList()
    }

    // Verified Institutional Career & Internship Portals (Zero invented salaries or deadlines)
    private val _vacancies = MutableStateFlow(
        listOf(
            VacancyItem(
                id = "vac_1",
                title = "Werken bij Nationaal Archief & Rijksoverheid",
                organization = "Nationaal Archief",
                location = "Den Haag",
                employmentType = "Vast",
                hoursPerWeek = "Zie portaal",
                salaryScale = "CAO Rijk",
                deadline = "Actueel portaal",
                summary = "Bekijk actuele vacatures voor digitaal archivarissen, e-depot beheerders en adviseurs informatiehuishouding bij het Nationaal Archief en ministeries.",
                requirements = listOf(
                    "Raadpleeg functie-eisen per openstaande vacature op WerkenVoorNederland.nl"
                ),
                benefits = listOf(
                    "Arbeidsvoorwaarden conform CAO Rijk"
                ),
                applyUrl = "https://www.werkenvoornederland.nl/",
                publishedDate = "Officieel portaal",
                isFeatured = true,
                isInternship = false
            ),
            VacancyItem(
                id = "vac_2",
                title = "Vacatures Stadsarchief & Gemeente Amsterdam",
                organization = "Stadsarchief Amsterdam",
                location = "Amsterdam",
                employmentType = "Vast",
                hoursPerWeek = "Zie portaal",
                salaryScale = "CAO Gemeenten",
                deadline = "Actueel portaal",
                summary = "Actuele functies in archiefbeheer, record management en collectieontsluiting bij het Stadsarchief Amsterdam.",
                requirements = listOf(
                    "Bekijk actuele vereisten via werkenbij.amsterdam.nl"
                ),
                benefits = listOf(
                    "Arbeidsvoorwaarden conform Gemeente Amsterdam"
                ),
                applyUrl = "https://werkenbij.amsterdam.nl/",
                publishedDate = "Officieel portaal",
                isFeatured = false,
                isInternship = false
            ),
            VacancyItem(
                id = "vac_3",
                title = "Werken & Stage bij Gelders Archief (Arnhem)",
                organization = "Gelders Archief",
                location = "Arnhem",
                employmentType = "Tijdelijk",
                hoursPerWeek = "Zie portaal",
                salaryScale = "CAO Samenwerkende Gemeentelijke Organisaties",
                deadline = "Actueel portaal",
                summary = "Overzicht van openstaande functies, projectopdrachten en vrijwilligerswerk bij het Gelders Archief aan de Westervoortsedijk in Arnhem.",
                requirements = listOf(
                    "Raadpleeg actuele projecten en openstaande functies bij Gelders Archief"
                ),
                benefits = listOf(
                    "Werken met unieke Gelderse archieven en moderne digitaliseringsstudio"
                ),
                applyUrl = "https://www.geldersarchief.nl/",
                publishedDate = "Officieel portaal",
                isFeatured = true,
                isInternship = false
            ),
            VacancyItem(
                id = "vac_4",
                title = "Stages & Vrijwilligers — Het Utrechts Archief",
                organization = "Het Utrechts Archief",
                location = "Utrecht",
                employmentType = "Stage",
                hoursPerWeek = "In overleg",
                salaryScale = "Stagevergoeding conform CAO",
                deadline = "Doorlopend",
                summary = "Informatie over stageplaatsen en onderzoeksopdrachten voor studenten Geschiedenis, Erfgoedstudies en Archivistiek bij Het Utrechts Archief.",
                requirements = listOf(
                    "Ingeschreven bij een relevante opleiding Geschiedenis, Informatiekunde of Archivistiek"
                ),
                benefits = listOf(
                    "Begeleiding door archiefspecialisten in Utrecht"
                ),
                applyUrl = "https://hetutrechtsarchief.nl/",
                publishedDate = "Officieel portaal",
                isFeatured = false,
                isInternship = true
            ),
            VacancyItem(
                id = "vac_5",
                title = "Vacatures & Projecten — BHIC ('s-Hertogenbosch)",
                organization = "Brabants Historisch Informatie Centrum (BHIC)",
                location = "'s-Hertogenbosch",
                employmentType = "Vast",
                hoursPerWeek = "Zie portaal",
                salaryScale = "CAO Provincies / SGO",
                deadline = "Actueel portaal",
                summary = "Bekijk actuele functies voor archiefinspecteurs, informatieadviseurs en publieksmedewerkers bij het BHIC.",
                requirements = listOf(
                    "Bekijk actuele functieprofielen op bhic.nl"
                ),
                benefits = listOf(
                    "Aanstelling bij een regionaal historisch centrum in Noord-Brabant"
                ),
                applyUrl = "https://www.bhic.nl/",
                publishedDate = "Officieel portaal",
                isFeatured = false,
                isInternship = false
            ),
            VacancyItem(
                id = "vac_6",
                title = "Stages & Vacatures — Zeeuws Archief (Middelburg)",
                organization = "Zeeuws Archief",
                location = "Middelburg",
                employmentType = "Stage",
                hoursPerWeek = "In overleg",
                salaryScale = "Zie portaal",
                deadline = "Actueel portaal",
                summary = "Stage- en loopbaanmogelijkheden bij het Zeeuws Archief op het gebied van collectiebeheer, digitalisering en publieksbereik.",
                requirements = listOf(
                    "Affiniteit met historie, erfgoedcommunicatie of archivistiek"
                ),
                benefits = listOf(
                    "Praktijkervaring in Middelburg bij het RHC van Zeeland"
                ),
                applyUrl = "https://www.zeeuwsarchief.nl/",
                publishedDate = "Officieel portaal",
                isFeatured = false,
                isInternship = true
            )
        )
    )

    // Heritage Organizations Directory (Erfgoedorganisaties & RHC Gids — met Gelders Archief)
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
            apiPidSupport = "OAI-PMH, SPARQL Linked Data, Persistent Identifiers",
            description = "Het nationale archief van Nederland met meer dan 142 kilometer archief, 15 miljoen foto's en 300.000 historische kaarten.",
            visitorAddress = "Prins Willem-Alexanderhof 20, 2595 BE Den Haag"
        ),
        HeritageOrganization(
            id = "inst_gelders",
            name = "Gelders Archief",
            abbreviation = "GA-ARN",
            province = "Gelderland",
            city = "Arnhem",
            category = "Regionaal Historisch Centrum (RHC)",
            websiteUrl = "https://www.geldersarchief.nl",
            catalogUrl = "https://www.geldersarchief.nl/bronnen/archieven",
            apiPidSupport = "OAI-PMH, Persistent Identifiers (PID), IIIF",
            description = "Beheert ruim 2.500 archieven (meer dan 38 kilometer), 145+ TB digitale data en stukken vanaf de 9e eeuw uit Gelderland en omstreken.",
            visitorAddress = "Westervoortsedijk 67-D, 6827 AT Arnhem"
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
            apiPidSupport = "Open Data API, IIIF Image API, Permalink / PID",
            description = "Het historisch documentatiecentrum van de stad Amsterdam met meer dan 50 kilometer archieven in Gebouw De Bazel.",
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
            apiPidSupport = "OAI-PMH, Persistent URI, HTR",
            description = "Het informatiecentrum voor de geschiedenis van Noord-Holland, Haarlem en omstreken, gevestigd in de Janskerk.",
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
            apiPidSupport = "SPARQL, Open Archieven API, IIIF",
            description = "Beheert de archieven van provincie en gemeente Utrecht, en de archieven van de Nederlandse Spoorwegen.",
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
            apiPidSupport = "OAI-PMH, A2A XML, Linked Open Data",
            description = "Het historische geheugen van Brabant met archieven van waterschappen, gemeenten en het provinciebestuur.",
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
            apiPidSupport = "Persistent Identifiers, Open Data Portal Zeeland",
            description = "Beheerder van het UNESCO Memory of the World archief van de Middelburgsche Commercie Compagnie (MCC) en Zeeuwse archieven.",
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
            apiPidSupport = "OAI-PMH, Open Beelden, Beeldbank Groningen",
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
            apiPidSupport = "Linked Open Data, IIIF, Persistent Identifiers",
            description = "Beheert de Rijkscollectie voor Nederlandse Architectuur en Stedenbouw in Rotterdam.",
            visitorAddress = "Museumpark 25, 3015 CB Rotterdam"
        )
    )

    // Admin / Moderation: Starts empty — populated strictly by genuine user reports / bug reports
    private val _reportedTopics = MutableStateFlow<List<ReportedTopic>>(emptyList())

    val vacancies: Flow<List<VacancyItem>> = _vacancies
    val allVacancies: List<VacancyItem>
        get() = _vacancies.value

    val reportedTopics: Flow<List<ReportedTopic>> = if (moderationDao != null) {
        combine(moderationDao.getAllReports(), _reportedTopics) { dbReports, memReports ->
            val mappedDb = dbReports.map { entity ->
                val displayStatus = when (entity.status) {
                    "Goedgekeurd", "APPROVED" -> "Goedgekeurd"
                    "Verwijderd", "REMOVED" -> "Verwijderd"
                    else -> "In behandeling"
                }
                ReportedTopic(
                    topicId = entity.targetContentId,
                    topicTitle = if (entity.targetContentType == "BUG_REPORT") {
                        "Foutmelding: ${entity.targetContentId}"
                    } else {
                        "Melding (${entity.targetContentType}): ${entity.targetContentId}"
                    },
                    authorName = entity.details.ifBlank { "Gebruiker" },
                    reportReason = entity.reason,
                    reportedTimestamp = REPORT_TIME_FORMATTER.format(Instant.ofEpochMilli(entity.reportedTimestamp)),
                    status = displayStatus
                )
            }
            val dbTargetIds = mappedDb.map { it.topicId }.toSet()
            mappedDb + memReports.filter { it.topicId !in dbTargetIds }
        }
    } else {
        _reportedTopics
    }

    suspend fun saveVacancy(vacancy: VacancyItem) {
        val entity = SavedItemEntity(
            id = vacancy.id,
            itemType = normalizeFirestoreSavedItemType(ContentType.VACANCY.name),
            title = vacancy.title,
            summary = "${vacancy.organization} • ${vacancy.location} • ${vacancy.employmentType} (${vacancy.hoursPerWeek})",
            content = vacancy.summary,
            sourceName = vacancy.organization,
            sourceUrl = vacancy.applyUrl,
            dateDisplay = vacancy.deadline,
            category = vacancy.employmentType,
            country = "NL",
            rights = "Officieel portaal"
        )
        savedItemDao?.saveItem(entity)
        firestoreRepository?.takeIf { it.currentUser() != null }?.upsertSavedItem(entity)
    }

    suspend fun resolveReportedTopic(topicId: String, removeTopic: Boolean) {
        val nextStatus = if (removeTopic) "Verwijderd" else "Goedgekeurd"
        _reportedTopics.value = _reportedTopics.value.map { rep ->
            if (rep.topicId == topicId) rep.copy(status = nextStatus) else rep
        }
        moderationDao?.updateReportStatus(topicId, nextStatus)
        if (removeTopic) {
            _forumTopics.value = _forumTopics.value.filter { it.id != topicId }
            forumDao?.deleteTopicById(topicId)
        }
    }

    suspend fun resolveReportedTopic(topicId: String, action: String) {
        val remove = action.equals("REMOVED", ignoreCase = true) || action.equals("Verwijderd", ignoreCase = true)
        resolveReportedTopic(topicId, remove)
    }

    fun addVacancy(vacancy: VacancyItem) {
        _vacancies.value = listOf(vacancy) + _vacancies.value
    }

    // Registered Archival Community Members for Beheerderspaneel (Zero dummy users policy)
    val archivalUsers: List<ArchivalUser> = emptyList()

    companion object {
        private val TIME_HH_MM_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        private val REPORT_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter
            .ofPattern("dd-MM HH:mm", Locale.forLanguageTag("nl"))
            .withZone(ZoneId.systemDefault())
    }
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

        fun createHoliday(
            id: String,
            date: LocalDate,
            title: String,
            description: String
        ): SpecialCalendarDay {
            val mStr = LocalizedDateFormatter.getMonthAbbr(date.monthValue, "nl").uppercase()
            val wStr = LocalizedDateFormatter.getWeekdayAbbr(date, "nl")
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


