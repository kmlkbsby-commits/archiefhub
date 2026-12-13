package com.example.data.repository

import com.example.data.local.ArchiefDatabase
import com.example.data.local.BlockedUserEntity
import com.example.data.local.CachedOaiRecordEntity
import com.example.data.local.ContentReportEntity
import com.example.data.local.CustomOaiEndpointEntity
import com.example.data.local.EventLogEntity
import com.example.data.local.ForumReplyEntity
import com.example.data.local.ForumTopicEntity
import com.example.data.local.NewsItemEntity
import com.example.data.local.RecentlyViewedEntity
import com.example.data.local.SavedItemEntity
import com.example.data.local.SyncMetadataEntity
import com.example.data.model.ArchiveRecord
import com.example.data.model.ContentType
import com.example.data.model.Country
import com.example.data.model.DossierItem
import com.example.data.model.EventItem
import com.example.data.model.EventLogEntry
import com.example.data.model.ForumReply
import com.example.data.model.ForumTopic
import com.example.data.model.HeritageOrganization
import com.example.data.model.NewsItem
import com.example.data.model.ReportedTopic
import com.example.data.model.SpecialCalendarDay
import com.example.data.model.SpecialDayCategory
import com.example.data.model.VacancyItem
import com.example.data.model.normalizeFirestoreSavedItemType
import com.example.data.rag.LocalRagEngine
import com.example.data.remote.api.ArchiefRetrofitFactory
import com.example.data.remote.api.RssFeedApiService
import com.example.data.remote.oai.OaiPmhClient
import com.example.data.remote.rss.ArchivalFeedSource
import com.example.data.remote.rss.RssAtomFeedParser
import com.example.domain.community.ForumFaqFormatter
import com.example.domain.community.LinkedFaqRef
import com.example.domain.oai.OaiEndpointConfig
import com.example.domain.oai.OaiMetadataFormat
import com.example.domain.oai.OaiPmhPageResult
import com.example.domain.oai.OaiRepositoryIdentity
import com.example.domain.oai.OaiSet
import com.example.domain.pid.PidHealthReport
import com.example.domain.pid.VerifyPidHealthUseCase
import com.example.util.LocalizedDateFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class SwrOaiHarvestOutcome(
    val records: List<ArchiveRecord>,
    val resumptionToken: com.example.domain.oai.OaiResumptionToken? = null,
    val isFromCache: Boolean = false,
    val isStale: Boolean = false,
    val error: Throwable? = null
)

@Singleton
class ArchiefRepository @Inject constructor(
    private val database: ArchiefDatabase?,
    private val firestoreRepository: FirestoreRepository?,
    val oaiPmhClient: OaiPmhClient,
    val pidVerifier: VerifyPidHealthUseCase,
    private val rssFeedApi: RssFeedApiService,
    private val localRagEngine: LocalRagEngine?
) {

    constructor(
        database: ArchiefDatabase? = null,
        firestoreRepository: FirestoreRepository? = null
    ) : this(
        database = database,
        firestoreRepository = firestoreRepository,
        oaiPmhClient = OaiPmhClient(),
        pidVerifier = VerifyPidHealthUseCase(),
        rssFeedApi = ArchiefRetrofitFactory.createRssFeedApi(),
        localRagEngine = database?.let { LocalRagEngine(it.ragChunkDao()) }
    )

    private val savedItemDao = database?.savedItemDao()
    private val newsDao = database?.newsDao()
    private val cachedOaiRecordDao = database?.cachedOaiRecordDao()
    private val syncMetadataDao = database?.syncMetadataDao()
    private val moderationDao = database?.moderationDao()
    private val forumDao = database?.forumDao()
    private val recentlyViewedDao = database?.recentlyViewedDao()
    private val oaiEndpointDao = database?.oaiEndpointDao()
    private val eventLogDao = database?.eventLogDao()

    private val _inMemoryCustomEndpoints = MutableStateFlow<List<OaiEndpointConfig>>(emptyList())
    private val _inMemoryEventLogs = MutableStateFlow<List<EventLogEntry>>(emptyList())
    private val _inMemoryNewsSyncMeta = MutableStateFlow<SyncMetadataEntity?>(null)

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

    val newsSyncMetadata: Flow<SyncMetadataEntity?> =
        syncMetadataDao?.observeByKey(NEWS_SYNC_KEY) ?: _inMemoryNewsSyncMeta

    fun observeSyncMetadata(syncKey: String): Flow<SyncMetadataEntity?> =
        syncMetadataDao?.observeByKey(syncKey) ?: MutableStateFlow(null)

    private fun NewsItem.toEntity(): NewsItemEntity = NewsItemEntity(
        id = id,
        title = title,
        summary = summary,
        fullSummary = fullSummary,
        sourceName = sourceName,
        sourceUrl = sourceUrl,
        publishedDate = publishedDate,
        countryCode = countryCode,
        languageCode = languageCode,
        category = category,
        rights = rights,
        verificationDate = verificationDate,
        readTimeMinutes = readTimeMinutes,
        publishedEpochMillis = publishedEpochMillis
    )

    private fun NewsItemEntity.toDomain(): NewsItem = NewsItem(
        id = id,
        title = title,
        summary = summary,
        fullSummary = fullSummary,
        sourceName = sourceName,
        sourceUrl = sourceUrl,
        publishedDate = publishedDate,
        countryCode = countryCode,
        languageCode = languageCode,
        category = category,
        rights = rights,
        verificationDate = verificationDate,
        readTimeMinutes = readTimeMinutes,
        publishedEpochMillis = publishedEpochMillis
    )

    suspend fun ensureCuratedNewsSeeded() {
        val dao = newsDao ?: return
        if (dao.getCachedCount() == 0) {
            dao.insertSeedIfAbsent(_newsItems.value.map { it.toEntity() })
        }
    }

    /**
     * Single Source of Truth (Room Flow) for News items.
     * Emits immediately from Room cache (seeding baseline institutional articles once if empty).
     */
    val newsItems: Flow<List<NewsItem>> = if (newsDao != null) {
        flow {
            ensureCuratedNewsSeeded()
            emitAll(
                newsDao.getAllCachedNews().map { entities ->
                    if (entities.isEmpty()) _newsItems.value else entities.map { it.toDomain() }
                }
            )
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
     * Stale-While-Revalidate (SWR) RSS/Atom sync into Room cache ([cached_news] + [sync_metadata]).
     * On network errors, preserves all cached Room rows and records error state in [sync_metadata].
     */
    suspend fun syncLatestArchiveData(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            ensureCuratedNewsSeeded()
            val nowMs = System.currentTimeMillis()
            val existingMeta = syncMetadataDao?.getByKey(NEWS_SYNC_KEY)
            val isMetaFresh = existingMeta != null &&
                existingMeta.status == "FRESH" &&
                (nowMs - existingMeta.lastSyncedAtEpochMillis) < existingMeta.ttlMillis
            if (!force && (isMetaFresh || (lastSuccessfulSyncEpochMs > 0L && (nowMs - lastSuccessfulSyncEpochMs) < syncCooldownMs))) {
                return@withLock true
            }

            syncMetadataDao?.upsert(
                SyncMetadataEntity(
                    syncKey = NEWS_SYNC_KEY,
                    lastSyncedAtEpochMillis = existingMeta?.lastSyncedAtEpochMillis ?: 0L,
                    ttlMillis = NEWS_TTL_MS,
                    status = "SYNCING",
                    lastError = null,
                    itemCount = newsDao?.getCachedCount() ?: _newsItems.value.size
                )
            )

            var anyFeedSucceeded = false
            val aggregated = mutableListOf<NewsItem>()
            var lastErrorMsg: String? = null
            for (feed in ArchivalFeedSource.OFFICIAL_FEEDS) {
                try {
                    val xml = fetchFeedXml(feed.feedUrl)
                    if (xml != null) {
                        anyFeedSucceeded = true
                        aggregated.addAll(RssAtomFeedParser.parse(xml, feed, maxItems = 5))
                    }
                } catch (e: Exception) {
                    lastErrorMsg = e.localizedMessage
                }
            }

            if (!anyFeedSucceeded) {
                val errMeta = SyncMetadataEntity(
                    syncKey = NEWS_SYNC_KEY,
                    lastSyncedAtEpochMillis = existingMeta?.lastSyncedAtEpochMillis ?: 0L,
                    ttlMillis = NEWS_TTL_MS,
                    status = "ERROR",
                    lastError = lastErrorMsg ?: "RSS feeds unreachable",
                    itemCount = newsDao?.getCachedCount() ?: _newsItems.value.size
                )
                syncMetadataDao?.upsert(errMeta)
                _inMemoryNewsSyncMeta.value = errMeta
                return@withLock false
            }

            val completedAt = System.currentTimeMillis()
            _lastUpdatedTime.value = LocalTime.now().format(TIME_HH_MM_FORMATTER)
            lastSuccessfulSyncEpochMs = completedAt

            val uniqueFetched = aggregated.distinctBy { it.sourceUrl }
            if (uniqueFetched.isNotEmpty()) {
                val existingUrls = _newsItems.value.map { it.sourceUrl }.toSet()
                val newUnique = uniqueFetched.filter { it.sourceUrl !in existingUrls }
                if (newUnique.isNotEmpty()) {
                    _newsItems.value = (newUnique + _newsItems.value).distinctBy { it.id }
                    newsDao?.insertAll(newUnique.map { it.toEntity() })
                    localRagEngine?.indexNewsItems(newUnique)
                }
            }

            val freshMeta = SyncMetadataEntity(
                syncKey = NEWS_SYNC_KEY,
                lastSyncedAtEpochMillis = completedAt,
                ttlMillis = NEWS_TTL_MS,
                status = "FRESH",
                lastError = null,
                itemCount = newsDao?.getCachedCount() ?: _newsItems.value.size
            )
            syncMetadataDao?.upsert(freshMeta)
            _inMemoryNewsSyncMeta.value = freshMeta
            true
        }
    }

    private suspend fun fetchFeedXml(feedUrl: String): String? {
        return try {
            val response = rssFeedApi.fetchFeedXml(feedUrl)
            if (!response.isSuccessful) {
                response.errorBody()?.close()
                return null
            }
            response.body()?.use { it.string() }?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    // PID Verification
    suspend fun verifyRecordPid(rawPidOrUrl: String, forceRefresh: Boolean = false): PidHealthReport {
        return pidVerifier.verify(rawPidOrUrl, forceRefresh = forceRefresh)
    }

    // OAI-PMH Endpoints & Harvesting
    val oaiEndpoints: Flow<List<OaiEndpointConfig>> = if (oaiEndpointDao != null) {
        oaiEndpointDao.getAllEndpoints().map { customEntities ->
            val customConfigs = customEntities.map { entity ->
                OaiEndpointConfig(
                    id = entity.id,
                    name = entity.name,
                    baseUrl = entity.baseUrl,
                    defaultMetadataPrefix = entity.defaultMetadataPrefix,
                    isBuiltIn = false,
                    repositoryName = entity.repositoryName,
                    earliestDatestamp = entity.earliestDatestamp,
                    adminEmail = entity.adminEmail
                )
            }
            OaiEndpointConfig.OFFICIAL_ENDPOINTS + customConfigs
        }
    } else {
        _inMemoryCustomEndpoints.map { custom ->
            OaiEndpointConfig.OFFICIAL_ENDPOINTS + custom
        }
    }

    suspend fun addAndVerifyCustomOaiEndpoint(displayName: String, rawBaseUrl: String): Result<OaiEndpointConfig> {
        val cleanUrl = try {
            oaiPmhClient.validateEndpointBaseUrl(rawBaseUrl)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val identity = oaiPmhClient.identify(cleanUrl).getOrElse { return Result.failure(it) }
        val formats = oaiPmhClient.listMetadataFormats(cleanUrl).getOrDefault(emptyList())
        val preferredPrefix = formats.firstOrNull { it.metadataPrefix.equals("oai_ead", ignoreCase = true) }?.metadataPrefix
            ?: formats.firstOrNull { it.metadataPrefix.equals("oai_dc", ignoreCase = true) }?.metadataPrefix
            ?: formats.firstOrNull()?.metadataPrefix
            ?: "oai_dc"

        val finalName = displayName.trim().ifBlank { identity.repositoryName.ifBlank { cleanUrl } }
        val config = OaiEndpointConfig(
            id = "oai_custom_${cleanUrl.hashCode()}",
            name = finalName,
            baseUrl = cleanUrl,
            defaultMetadataPrefix = preferredPrefix,
            isBuiltIn = false,
            repositoryName = identity.repositoryName,
            earliestDatestamp = identity.earliestDatestamp,
            adminEmail = identity.adminEmails.firstOrNull()
        )
        if (oaiEndpointDao != null) {
            oaiEndpointDao.insertEndpoint(
                CustomOaiEndpointEntity(
                    id = config.id,
                    name = config.name,
                    baseUrl = config.baseUrl,
                    defaultMetadataPrefix = config.defaultMetadataPrefix,
                    repositoryName = config.repositoryName,
                    earliestDatestamp = config.earliestDatestamp,
                    adminEmail = config.adminEmail
                )
            )
        } else {
            _inMemoryCustomEndpoints.value = (_inMemoryCustomEndpoints.value.filter { it.id != config.id } + config)
        }
        return Result.success(config)
    }

    suspend fun removeCustomOaiEndpoint(id: String) {
        oaiEndpointDao?.deleteById(id)
        _inMemoryCustomEndpoints.value = _inMemoryCustomEndpoints.value.filter { it.id != id }
    }

    suspend fun identifyOaiEndpoint(baseUrl: String): Result<OaiRepositoryIdentity> =
        oaiPmhClient.identify(baseUrl)

    suspend fun listOaiFormats(baseUrl: String): Result<List<OaiMetadataFormat>> =
        oaiPmhClient.listMetadataFormats(baseUrl)

    suspend fun listOaiSets(baseUrl: String): Result<List<OaiSet>> =
        oaiPmhClient.listSets(baseUrl).map { it.first }

    fun oaiSyncKey(endpointId: String, metadataPrefix: String, setSpec: String?): String =
        "oai:${endpointId}:${metadataPrefix}:${setSpec.orEmpty()}"

    fun observeCachedOaiRecords(
        endpointId: String,
        metadataPrefix: String,
        setSpec: String? = null
    ): Flow<List<ArchiveRecord>> {
        val dao = cachedOaiRecordDao ?: return MutableStateFlow(emptyList())
        return dao.observeRecords(endpointId, metadataPrefix, setSpec.orEmpty()).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun getCachedOaiRecordsOnce(
        endpointId: String,
        metadataPrefix: String,
        setSpec: String? = null
    ): List<ArchiveRecord> {
        return cachedOaiRecordDao
            ?.getRecordsOnce(endpointId, metadataPrefix, setSpec.orEmpty())
            ?.map { it.toDomain() }
            ?: emptyList()
    }

    suspend fun isOaiCacheFresh(
        endpointId: String,
        metadataPrefix: String,
        setSpec: String? = null
    ): Boolean {
        val key = oaiSyncKey(endpointId, metadataPrefix, setSpec)
        val meta = syncMetadataDao?.getByKey(key) ?: return false
        return meta.status == "FRESH" && (System.currentTimeMillis() - meta.lastSyncedAtEpochMillis) < meta.ttlMillis
    }

    suspend fun harvestOaiRecords(
        endpoint: OaiEndpointConfig,
        metadataPrefix: String = endpoint.defaultMetadataPrefix,
        setSpec: String? = null,
        resumptionToken: String? = null
    ): Result<OaiPmhPageResult> {
        val key = oaiSyncKey(endpoint.id, metadataPrefix, setSpec)
        val result = oaiPmhClient.listRecords(
            baseUrl = endpoint.baseUrl,
            metadataPrefix = metadataPrefix,
            setSpec = setSpec,
            resumptionToken = resumptionToken,
            endpointDisplayName = endpoint.name
        )
        result.onSuccess { page ->
            val now = System.currentTimeMillis()
            val dao = cachedOaiRecordDao
            if (dao != null) {
                val existingCount = if (resumptionToken.isNullOrBlank()) {
                    0
                } else {
                    dao.getRecordsOnce(endpoint.id, metadataPrefix, setSpec.orEmpty()).size
                }
                val entities = page.records.mapIndexed { idx, rec ->
                    rec.toCachedOaiEntity(
                        endpointId = endpoint.id,
                        metadataPrefix = metadataPrefix,
                        setSpec = setSpec.orEmpty(),
                        orderIndex = existingCount + idx,
                        cachedAtEpochMillis = now
                    )
                }
                if (resumptionToken.isNullOrBlank()) {
                    dao.replaceForQuery(endpoint.id, metadataPrefix, setSpec.orEmpty(), entities)
                } else {
                    dao.upsertAll(entities)
                }
                syncMetadataDao?.upsert(
                    SyncMetadataEntity(
                        syncKey = key,
                        lastSyncedAtEpochMillis = now,
                        ttlMillis = OAI_TTL_MS,
                        status = "FRESH",
                        lastError = null,
                        itemCount = existingCount + entities.size
                    )
                )
            }
            if (page.records.isNotEmpty()) {
                localRagEngine?.indexArchiveRecords(page.records)
            }
        }.onFailure { err ->
            val existingMeta = syncMetadataDao?.getByKey(key)
            syncMetadataDao?.upsert(
                SyncMetadataEntity(
                    syncKey = key,
                    lastSyncedAtEpochMillis = existingMeta?.lastSyncedAtEpochMillis ?: 0L,
                    ttlMillis = OAI_TTL_MS,
                    status = "ERROR",
                    lastError = err.localizedMessage ?: "OAI-PMH sync failed",
                    itemCount = cachedOaiRecordDao?.getRecordsOnce(endpoint.id, metadataPrefix, setSpec.orEmpty())?.size ?: 0
                )
            )
        }
        return result
    }

    private fun ArchiveRecord.toCachedOaiEntity(
        endpointId: String,
        metadataPrefix: String,
        setSpec: String,
        orderIndex: Int,
        cachedAtEpochMillis: Long
    ): CachedOaiRecordEntity = CachedOaiRecordEntity(
        id = id,
        endpointId = endpointId,
        metadataPrefix = metadataPrefix,
        setSpec = setSpec,
        title = title,
        institution = institution,
        persistentUrl = persistentUrl,
        datePeriod = datePeriod,
        collectionName = collectionName,
        description = description,
        rightsStatement = rightsStatement,
        rightsUrl = rightsUrl,
        catalogType = catalogType,
        pidIdentifier = pidIdentifier,
        oaiIdentifier = oaiIdentifier,
        sourceEndpointName = sourceEndpointName,
        orderIndex = orderIndex,
        cachedAtEpochMillis = cachedAtEpochMillis
    )

    private fun CachedOaiRecordEntity.toDomain(): ArchiveRecord = ArchiveRecord(
        id = id,
        title = title,
        institution = institution,
        persistentUrl = persistentUrl,
        datePeriod = datePeriod,
        collectionName = collectionName,
        description = description,
        rightsStatement = rightsStatement,
        rightsUrl = rightsUrl,
        catalogType = catalogType,
        pidIdentifier = pidIdentifier,
        oaiIdentifier = oaiIdentifier,
        sourceEndpointName = sourceEndpointName
    )

    // Professional Event Log (Mesleki Günlük)
    val eventLogs: Flow<List<EventLogEntry>> = if (eventLogDao != null) {
        eventLogDao.getAllLogs().map { list ->
            list.map { e ->
                EventLogEntry(
                    eventId = e.eventId,
                    eventTitle = e.eventTitle,
                    organizer = e.organizer,
                    eventDateEpochMillis = e.eventDateEpochMillis,
                    notes = e.notes,
                    keyTakeaways = e.keyTakeaways,
                    actionItems = e.actionItems,
                    updatedAtEpochMillis = e.updatedAtEpochMillis
                )
            }
        }
    } else {
        _inMemoryEventLogs
    }

    suspend fun syncEventLogsFromCloud(cloudLogs: List<EventLogEntity>) {
        if (eventLogDao != null && cloudLogs.isNotEmpty()) {
            eventLogDao.upsertAll(cloudLogs)
        }
    }

    suspend fun saveEventLog(entry: EventLogEntry) {
        val entity = EventLogEntity(
            eventId = entry.eventId,
            eventTitle = entry.eventTitle,
            organizer = entry.organizer,
            eventDateEpochMillis = entry.eventDateEpochMillis,
            notes = entry.notes,
            keyTakeaways = entry.keyTakeaways,
            actionItems = entry.actionItems,
            updatedAtEpochMillis = entry.updatedAtEpochMillis
        )
        if (eventLogDao != null) {
            eventLogDao.upsertLog(entity)
        } else {
            _inMemoryEventLogs.value = (listOf(entry) + _inMemoryEventLogs.value.filter { it.eventId != entry.eventId })
        }
        firestoreRepository?.takeIf { it.currentUser() != null }?.upsertEventLog(entity)
    }

    suspend fun deleteEventLog(eventId: String) {
        eventLogDao?.deleteByEventId(eventId)
        _inMemoryEventLogs.value = _inMemoryEventLogs.value.filter { it.eventId != eventId }
        firestoreRepository?.takeIf { it.currentUser() != null }?.deleteEventLog(eventId)
    }

    suspend fun clearAllEventLogs() {
        eventLogDao?.clearAll()
        _inMemoryEventLogs.value = emptyList()
    }

    // Flow of forum topics filtered by blocked users and persisted in Room
    val forumTopics: Flow<List<ForumTopic>> = if (forumDao != null) {
        val blockedFlow = moderationDao?.getBlockedUserIds() ?: MutableStateFlow(emptyList())
        combine(forumDao.getAllTopics(), blockedFlow, _forumTopics) { dbEntities, blockedIds, memoryTopics ->
            val blockedSet = blockedIds.toSet()
            if (dbEntities.isNotEmpty()) {
                val dbTopics = dbEntities.filter { it.authorId !in blockedSet }.map { entity ->
                    val parsed = ForumFaqFormatter.parseContentAndRefs(entity.content)
                    val storedRefs = ForumFaqFormatter.deserializeRefsFromStorage(entity.linkedFaqRefsRaw)
                    ForumTopic(
                        id = entity.id,
                        channelId = entity.channelId,
                        title = entity.title,
                        content = parsed.cleanContent,
                        authorName = entity.authorName,
                        authorInstitution = entity.authorInstitution,
                        timestamp = entity.timestamp,
                        repliesCount = entity.repliesCount,
                        isPinned = entity.isPinned,
                        authorId = entity.authorId,
                        linkedFaqRefs = (storedRefs + parsed.refs).distinctBy { it.documentId }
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
    suspend fun addTopic(
        channelId: String,
        title: String,
        content: String,
        authorName: String,
        authorInstitution: String,
        linkedFaqRefs: List<LinkedFaqRef> = emptyList()
    ) {
        val parsed = ForumFaqFormatter.parseContentAndRefs(content)
        val mergedRefs = (linkedFaqRefs + parsed.refs).distinctBy { it.documentId }
        val newTopic = ForumTopic(
            id = "topic_${UUID.randomUUID()}",
            channelId = channelId,
            title = title,
            content = parsed.cleanContent,
            authorName = authorName.ifBlank { "Vakgenoot" },
            authorInstitution = authorInstitution.ifBlank { "Archiefprofessional" },
            timestamp = "Zojuist",
            repliesCount = 0,
            authorId = "current_user",
            linkedFaqRefs = mergedRefs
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
                    linkedFaqRefsRaw = ForumFaqFormatter.serializeRefsForStorage(mergedRefs),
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

    val blockedUsers: Flow<List<BlockedUserEntity>> =
        moderationDao?.getAllBlockedUsers() ?: MutableStateFlow(emptyList())

    suspend fun blockUser(userId: String, userName: String) {
        moderationDao?.blockUser(BlockedUserEntity(userId = userId, userName = userName))
    }

    suspend fun unblockUser(userId: String) {
        moderationDao?.unblockUser(userId)
    }

    data class LocalExportSnapshot(
        val savedItems: List<SavedItemEntity> = emptyList(),
        val eventLogs: List<EventLogEntity> = emptyList(),
        val recentlyViewed: List<RecentlyViewedEntity> = emptyList(),
        val blockedUsers: List<BlockedUserEntity> = emptyList(),
        val reports: List<ContentReportEntity> = emptyList(),
        val localTopics: List<ForumTopicEntity> = emptyList(),
        val localReplies: List<ForumReplyEntity> = emptyList()
    )

    suspend fun getLocalExportSnapshot(authorId: String?): LocalExportSnapshot = withContext(Dispatchers.IO) {
        val uid = authorId?.takeIf { it.isNotBlank() }
        val localTopics = if (uid != null && forumDao != null) {
            forumDao.getTopicsByAuthorOnce(uid)
        } else {
            emptyList()
        }
        val localReplies = if (uid != null && forumDao != null) {
            forumDao.getRepliesByAuthorOnce(uid)
        } else {
            emptyList()
        }
        LocalExportSnapshot(
            savedItems = savedItemDao?.getAllSavedItemsOnce() ?: emptyList(),
            eventLogs = eventLogDao?.getAllLogsOnce() ?: emptyList(),
            recentlyViewed = recentlyViewedDao?.getAllRecentItemsOnce() ?: _inMemoryRecentlyViewed.value,
            blockedUsers = moderationDao?.getAllBlockedUsersOnce() ?: emptyList(),
            reports = moderationDao?.getAllReportsOnce() ?: emptyList(),
            localTopics = localTopics,
            localReplies = localReplies
        )
    }

    suspend fun clearAllLocalUserAndCachedData(authorId: String? = null) = withContext(Dispatchers.IO) {
        savedItemDao?.clearAll()
        recentlyViewedDao?.clearAll()
        eventLogDao?.clearAll()
        moderationDao?.clearBlockedUsers()
        moderationDao?.clearReports()
        oaiEndpointDao?.clearAll()
        database?.pidHealthCacheDao()?.clearAll()
        cachedOaiRecordDao?.clearAll()
        syncMetadataDao?.clearAll()
        if (!authorId.isNullOrBlank()) {
            forumDao?.deleteRepliesByAuthor(authorId)
            forumDao?.deleteTopicsByAuthor(authorId)
        } else {
            forumDao?.clearAllReplies()
            forumDao?.clearAllTopics()
        }
        _inMemoryRecentlyViewed.value = emptyList()
        _inMemoryEventLogs.value = emptyList()
        _inMemoryCustomEndpoints.value = emptyList()
        _forumTopics.value = emptyList()
        _forumReplies.value = emptyMap()
        _reportedTopics.value = emptyList()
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

    companion object {
        const val NEWS_SYNC_KEY = "news_rss_feed"
        const val NEWS_TTL_MS = 15 * 60 * 1000L
        const val OAI_TTL_MS = 10 * 60 * 1000L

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


