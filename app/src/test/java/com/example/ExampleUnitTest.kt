package com.example

import com.example.data.auth.GoogleSignInResult
import com.example.data.model.Country
import com.example.data.model.EventItem
import com.example.data.model.SpecialCalendarDay
import com.example.data.model.SpecialDayCategory
import com.example.data.model.UserPreferences
import com.example.data.model.normalizeFirestoreSavedItemType
import com.example.data.model.normalizeLocalItemType
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.ArchiefRepository
import com.example.util.AppStrings
import com.example.util.LocalizedDateFormatter
import com.example.util.isContentNew
import com.example.util.link.LinkSecurityManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId

class ArchiefHubUnitTest {

    @Test
    fun testCountryDefaultsAndLocalization() {
        val defaultCountry = Country.ALL.find { it.isDefault }
        assertNotNull(defaultCountry)
        assertEquals("NL", defaultCountry?.code)
        assertEquals("Nederland", defaultCountry?.name)

        assertEquals("Netherlands", Country.localizedName("NL", "en"))
        assertEquals("Niederlande", Country.localizedName("NL", "de"))
        assertEquals("Pays-Bas", Country.localizedName("NL", "fr"))
        assertEquals("Países Bajos", Country.localizedName("NL", "es"))
        assertEquals("Nederland", Country.localizedName("NL", "nl"))
    }

    @Test
    fun testAppStringsSupportsAllFiveLanguages() {
        val nl = AppStrings.get("nl")
        val en = AppStrings.get("en")
        val de = AppStrings.get("de")
        val fr = AppStrings.get("fr")
        val es = AppStrings.get("es")

        assertEquals("Ontdekken", nl.navDiscover)
        assertEquals("Discover", en.navDiscover)
        assertEquals("Entdecken", de.navDiscover)
        assertEquals("Explorer", fr.navDiscover)
        assertEquals("Explorar", es.navDiscover)

        assertEquals("Vandaag", nl.todayLabel)
        assertEquals("Today", en.todayLabel)
        assertEquals("Heute", de.todayLabel)
        assertEquals("Aujourd'hui", fr.todayLabel)
        assertEquals("Hoy", es.todayLabel)

        assertTrue(nl.rulesModalBody.isNotBlank() && nl.signInWithGoogleBtn.isNotBlank())
        assertTrue(en.rulesModalBody.isNotBlank() && en.signInWithGoogleBtn.isNotBlank())
        assertTrue(de.rulesModalBody.isNotBlank() && de.signInWithGoogleBtn.isNotBlank())
        assertTrue(fr.rulesModalBody.isNotBlank() && fr.signInWithGoogleBtn.isNotBlank())
        assertTrue(es.rulesModalBody.isNotBlank() && es.signInWithGoogleBtn.isNotBlank())
    }

    @Test
    fun testAiAssistantCitationsAndHistoryPersistence() = runBlocking {
        val assistantRepo = AiAssistantRepository()
        val oaisCitations = assistantRepo.extractRelevantCitations(
            question = "Wat is het OAIS model (ISO 14721)?",
            answerText = "OAIS specificeert Ingest, Archival Storage, Data Management en SIP/AIP."
        )
        assertTrue(oaisCitations.isNotEmpty())
        assertTrue(oaisCitations.any { it.url.contains("dpconline.org") })

        val archiefwetCitations = assistantRepo.extractRelevantCitations(
            question = "Wat zijn de overbrengingstermijnen in de Archiefwet?",
            answerText = "De Archiefwet en Nationaal Archief regelen overbrenging."
        )
        assertTrue(archiefwetCitations.any { it.url.contains("nationaalarchief.nl") })

        // Unknown topic falls back to authoritative archival portals
        val fallbackCitations = assistantRepo.extractRelevantCitations(
            question = "Onbekende vraag zonder trefwoorden",
            answerText = "Raadpleeg officiële archiefportalen."
        )
        assertTrue(fallbackCitations.any { it.url.contains("nationaalarchief.nl") })

        // History save, rating, and clear
        val userMsg = assistantRepo.saveUserMessage("Test vraag OAIS")
        val assistantMsg = assistantRepo.saveAssistantMessage("Antwoord over OAIS", oaisCitations)
        assertTrue(userMsg.isUser)
        assertFalse(assistantMsg.isUser)
        assertEquals(2, assistantRepo.messagesFlow.first().size)

        assistantRepo.rateMessage(assistantMsg.id, "UP")
        val rated = assistantRepo.messagesFlow.first().find { it.id == assistantMsg.id }
        assertEquals("UP", rated?.rating)

        assistantRepo.clearHistory()
        assertTrue(assistantRepo.messagesFlow.first().isEmpty())
    }

    @Test
    fun testGoogleSignInResultErrorAndCancelled() {
        val errorResult = GoogleSignInResult.Error("Sign-in failed")
        assertEquals("Sign-in failed", errorResult.message)

        val cancelledResult: GoogleSignInResult = GoogleSignInResult.Cancelled
        assertEquals(GoogleSignInResult.Cancelled, cancelledResult)
    }

    @Test
    fun testSavedItemTypeNormalization() {
        assertEquals("RECORD", normalizeFirestoreSavedItemType("ARCHIVE_RECORD"))
        assertEquals("NEWS", normalizeFirestoreSavedItemType("NEWS"))
        assertEquals("ARCHIVE_RECORD", normalizeLocalItemType("RECORD"))
        assertEquals("VACANCY", normalizeLocalItemType("VACANCY"))
    }

    @Test
    fun testVacanciesListContainsNationaalArchiefAndInternship() {
        val repo = ArchiefRepository()
        val vacancies = repo.allVacancies
        assertTrue(vacancies.isNotEmpty())
        assertTrue(vacancies.any { it.organization.contains("Nationaal Archief") })
        assertTrue(vacancies.any { it.isInternship })
    }

    @Test
    fun testHeritageOrganizationsContainsRHCs() {
        val repo = ArchiefRepository()
        val orgs = repo.heritageOrganizations
        assertTrue(orgs.isNotEmpty())
        assertTrue(orgs.any { it.category.contains("Regionaal Historisch Centrum") })
        assertTrue(orgs.any { it.abbreviation == "HCL" || it.abbreviation == "BHIC" || it.abbreviation == "GA" })
    }

    @Test
    fun testAdminResolveReportedTopic() = runBlocking {
        val repo = ArchiefRepository()
        assertTrue(repo.reportedTopics.first().isEmpty())

        repo.reportContent(
            targetId = "bug_test_1",
            contentType = "BUG_REPORT",
            reason = "[Verbroken link] Controle verzoek",
            details = "Unit test"
        )
        val afterReport = repo.reportedTopics.first()
        assertEquals(1, afterReport.size)
        val firstReport = afterReport.first()
        assertEquals("In behandeling", firstReport.status)

        repo.resolveReportedTopic(firstReport.topicId, "APPROVED")
        val updatedReports = repo.reportedTopics.first()
        val resolved = updatedReports.find { it.topicId == firstReport.topicId }
        assertEquals("Goedgekeurd", resolved?.status)
    }

    @Test
    fun testBelgiumExcludedFromCountryList() {
        assertFalse(Country.ALL.any { it.code == "BE" })
        assertTrue(Country.ALL.any { it.code == "NL" })
        assertTrue(Country.ALL.any { it.code == "FR" && it.name == "Frankrijk" })
        assertTrue(Country.ALL.any { it.code == "ES" && it.name == "Spanje" })
    }

    @Test
    fun testUserPreferencesDefaultsAndConstructor() {
        val prefsDefault = UserPreferences()
        assertEquals("NL", prefsDefault.selectedCountryCode)
        assertEquals("nl", prefsDefault.selectedLanguageCode)
        assertEquals("NL", prefsDefault.location)
        assertEquals("nl", prefsDefault.language)

        val prefsCustom = UserPreferences(location = "nl", language = "en")
        assertEquals("nl", prefsCustom.location)
        assertEquals("en", prefsCustom.language)
        assertEquals("nl", prefsCustom.selectedCountryCode)
        assertEquals("en", prefsCustom.selectedLanguageCode)
    }

    @Test
    fun testFetchArchiveNewsByLocation() = runBlocking {
        val repo = ArchiefRepository()
        val nlNews = repo.fetchArchiveNews("NL").first()
        assertTrue(nlNews.isNotEmpty())
        assertTrue(nlNews.any { it.countryCode == "NL" })

        val intNews = repo.fetchArchiveNews("INT").first()
        assertTrue(intNews.isNotEmpty())
        assertTrue(intNews.any { it.countryCode == "INT" })
    }

    @Test
    fun testIsContentNew() {
        val now = LocalDateTime.now()
        assertTrue(isContentNew(now.minusHours(12)))
        assertTrue(isContentNew(now.minusHours(47)))
        assertFalse(isContentNew(now.minusHours(55)))

        val recentEpoch = System.currentTimeMillis() - (10 * 3600 * 1000L)
        val oldEpoch = System.currentTimeMillis() - (72 * 3600 * 1000L)
        assertTrue(isContentNew(recentEpoch))
        assertFalse(isContentNew(oldEpoch))
    }

    @Test
    fun testDynamicCalendarEventsMatchCurrentLocalDate() {
        val repo = ArchiefRepository()
        val events = repo.events
        assertTrue(events.isNotEmpty())

        val today = LocalDate.now()
        val currentYearMonth = YearMonth.from(today)

        val todayEvent = events.find { it.toLocalDate() == today }
        assertNotNull("Expected an event dynamically scheduled for today", todayEvent)
        assertEquals(today.dayOfMonth, todayEvent?.dayNumber)

        val currentMonthEvents = events.filter {
            val date = it.toLocalDate()
            date.year == currentYearMonth.year && date.month == currentYearMonth.month
        }
        assertTrue(currentMonthEvents.isNotEmpty())
    }

    @Test
    fun testOfficialDutchHolidaysOnly() {
        val repo = ArchiefRepository()
        val specialDays = repo.specialCalendarDays
        assertTrue(specialDays.isNotEmpty())

        val currentYear = LocalDate.now().year
        val currentYearHolidays = specialDays.filter { it.yearMonth.year == currentYear }

        assertEquals(11, currentYearHolidays.size)
        assertTrue(currentYearHolidays.all { it.category == SpecialDayCategory.PUBLIC_HOLIDAY })
        assertTrue(currentYearHolidays.all { it.officialAuthority == "Rijksoverheid" })

        assertTrue(currentYearHolidays.any { it.title.contains("Nieuwjaarsdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Goede Vrijdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Eerste Paasdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Tweede Paasdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Koningsdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Bevrijdingsdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Hemelvaartsdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Pinksterdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Eerste Kerstdag") })
        assertTrue(currentYearHolidays.any { it.title.contains("Tweede Kerstdag") })

        assertFalse(currentYearHolidays.any { it.title.contains("Sint-Maarten") })
        assertFalse(currentYearHolidays.any { it.title.contains("Allerheiligen") })
        assertFalse(currentYearHolidays.any { it.title.contains("Erfgoeddag") })
        assertFalse(currentYearHolidays.any { it.title.contains("Audiovisueel") })
    }

    @Test
    fun testEventDateFormattingAcrossMonthBoundariesAndLanguages() {
        fun makeEventAtDate(date: LocalDate): EventItem {
            val zdt = date.atTime(10, 0).atZone(ZoneId.systemDefault())
            return EventItem(
                id = "test_ev_$date",
                title = "Test Event",
                organizer = "KVAN",
                startTimestamp = zdt.toInstant().toEpochMilli(),
                endTimestamp = zdt.plusHours(2).toInstant().toEpochMilli(),
                dateDisplay = "${date.dayOfMonth} ${date.month}",
                timeDisplay = "10:00 - 12:00 CET",
                timeZone = "CET",
                locationOrOnline = "Den Haag",
                isOnline = false,
                language = "NL",
                price = "Gratis",
                registrationDeadline = "1 dag tevoren",
                sourceUrl = "https://example.com",
                lastVerifiedDate = "Vandaag",
                category = "Bijeenkomst",
                dayNumber = date.dayOfMonth,
                monthDisplay = LocalizedDateFormatter.getMonthAbbr(date.monthValue, "nl"),
                weekdayDisplay = "MA",
                speakers = "Spreker",
                programSchedule = emptyList(),
                meetingFormat = "Fysiek"
            )
        }

        val eventOct31 = makeEventAtDate(LocalDate.of(2026, 10, 31))
        assertEquals(31, eventOct31.toLocalDate().dayOfMonth)
        assertEquals(Month.OCTOBER, eventOct31.toLocalDate().month)
        assertTrue(eventOct31.formatDayMonth("nl").startsWith("31"))
        assertTrue(eventOct31.formatFullDate("nl").contains("31 oktober 2026"))
        assertTrue(eventOct31.formatFullDate("en").contains("October"))
        assertTrue(eventOct31.formatFullDate("de").contains("Oktober"))

        val eventNov1 = makeEventAtDate(LocalDate.of(2026, 11, 1))
        assertEquals(1, eventNov1.toLocalDate().dayOfMonth)
        assertTrue(eventNov1.formatFullDate("nl").contains("1 november 2026"))

        val eventDec31 = makeEventAtDate(LocalDate.of(2026, 12, 31))
        assertEquals(31, eventDec31.toLocalDate().dayOfMonth)
        assertTrue(eventDec31.formatFullDate("nl").contains("31 december 2026"))
        assertTrue(eventDec31.formatFullDate("es").contains("diciembre"))
    }

    @Test
    fun testLinkSecurityHttpsEnforcement() {
        val manager = LinkSecurityManager

        assertEquals("https://www.kvan.nl/agenda", manager.enforceHttps("http://www.kvan.nl/agenda"))
        assertEquals("https://www.nationaalarchief.nl/onderzoeken", manager.enforceHttps("http://www.nationaalarchief.nl/onderzoeken"))
        assertEquals("https://openarchieven.nl/saa:123", manager.enforceHttps("https://openarchieven.nl/saa:123"))
        assertEquals("https://www.europeana.eu/item", manager.enforceHttps("www.europeana.eu/item"))

        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("javascript:alert(1)"))
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("file:///etc/passwd"))
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("data:text/html,bad"))
    }

    @Test
    fun testLinkSecurityFallbackResolution() {
        val manager = LinkSecurityManager

        val (naFallback, naName) = manager.getFallbackUrlFor("https://www.nationaalarchief.nl/onderzoeken/archief/1.01.02/invnr/123")
        assertEquals("https://www.nationaalarchief.nl/", naFallback)
        assertTrue(naName.contains("Nationaal Archief"))

        val (oaFallback, oaName) = manager.getFallbackUrlFor("https://www.openarchieven.nl/saa:9f234c01-7132-498b-9602-0001")
        assertEquals("https://www.openarchieven.nl/", oaFallback)
        assertTrue(oaName.contains("Open Archieven"))

        val (euFallback, euName) = manager.getFallbackUrlFor("https://www.europeana.eu/item/9200301/BibliographicResource_123")
        assertEquals("https://www.europeana.eu/", euFallback)
        assertTrue(euName.contains("Europeana"))

        val (kvanFallback, kvanName) = manager.getFallbackUrlFor("https://www.kvan.nl/agenda/vakoverleg")
        assertEquals("https://www.kvan.nl/", kvanFallback)
        assertTrue(kvanName.contains("KVAN"))
    }

    @Test
    fun testRemoteUrlRegistryMapping() {
        val manager = LinkSecurityManager
        manager.registerRemoteUrlMapping("custom_heritage_portal", "http://erfgoed.example.org/portal")
        assertEquals("https://erfgoed.example.org/portal", manager.enforceHttps("http://erfgoed.example.org/portal"))
    }

    @Test
    fun testZeroMockDataCleanSlate() = runBlocking {
        val repo = ArchiefRepository()
        assertTrue(repo.forumTopics.first().isEmpty())
        assertTrue(repo.reportedTopics.first().isEmpty())
    }

    @Test
    fun testGeldersArchiefPresenceAndVerifiedLinks() {
        val repo = ArchiefRepository()
        val gelders = repo.heritageOrganizations.find { it.id == "inst_gelders" }
        assertNotNull(gelders)
        assertTrue(gelders!!.name.contains("Gelders Archief"))
        assertTrue(gelders.websiteUrl.startsWith("https://www.geldersarchief.nl"))
        assertTrue(repo.archiveRecords.any { it.institution.contains("Gelders Archief") })
    }

    @Test
    fun testRecentlyViewedLifecycle() = runBlocking {
        val repo = ArchiefRepository()
        assertTrue(repo.recentlyViewed.first().isEmpty())
        repo.recordRecentlyViewed("news_1", "NEWS", "Archiefwet", "KVAN")
        val afterInsert = repo.recentlyViewed.first()
        assertEquals(1, afterInsert.size)
        assertEquals("news_1", afterInsert.first().id)

        repo.clearRecentlyViewed()
        assertTrue(repo.recentlyViewed.first().isEmpty())
    }

    @Test
    fun testDateSafetyWithExtremeEpochsAndOutOfRangeDays() {
        assertFalse(isContentNew(0L))
        assertFalse(isContentNew(-5000L))
        assertFalse(isContentNew(Long.MAX_VALUE))

        val extremeEvent = EventItem(
            id = "ev_extreme",
            title = "Extreme Timestamp",
            organizer = "KVAN",
            startTimestamp = Long.MAX_VALUE,
            endTimestamp = Long.MAX_VALUE,
            dateDisplay = "",
            timeDisplay = "",
            locationOrOnline = "Den Haag",
            isOnline = true,
            language = "NL",
            price = "Gratis",
            registrationDeadline = "",
            sourceUrl = "https://www.kvan.nl/",
            lastVerifiedDate = "",
            category = "Webinar"
        )
        assertNotNull(extremeEvent.toLocalDate())

        val overflowDay = SpecialCalendarDay(
            id = "sp_overflow",
            dayNumber = 99,
            monthDisplay = "FEB",
            weekdayDisplay = "ZA",
            title = "Overflow Day",
            category = SpecialDayCategory.PUBLIC_HOLIDAY,
            categoryLabel = "Feestdag",
            description = "Test",
            officialAuthority = "Rijksoverheid",
            sourceUrl = "https://www.rijksoverheid.nl/",
            yearMonth = YearMonth.of(2026, 2)
        )
        assertEquals(LocalDate.of(2026, 2, 28), overflowDay.toLocalDate())

        val underflowDay = overflowDay.copy(id = "sp_underflow", dayNumber = -3)
        assertEquals(LocalDate.of(2026, 2, 1), underflowDay.toLocalDate())
    }

    @Test
    fun testLinkSecuritySanitizesControlCharsAndUnsafeSchemes() {
        val manager = LinkSecurityManager
        assertEquals(
            "https://www.nationaalarchief.nl/test",
            manager.enforceHttps("  http://www.nationaalarchief.nl/test\r\n\t ")
        )
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("intent://scan/#Intent;end"))
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("mailto:info@example.nl"))
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("tel:+31703315400"))
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("https://bad host name/path"))

        manager.clearHealthCache()
        assertEquals(0, manager.getCachedHealthSize())
    }

    @Test
    fun testLocationRegionMapping() {
        val nl = com.example.util.LocationRegionHelper.mapAddressToRegion(
            isoCountryCode = "NL",
            adminArea = "Gelderland",
            locality = "Arnhem"
        )
        assertEquals("NL", nl.countryCode)
        assertEquals("Gelderland", nl.provinceName)
        assertEquals("Arnhem", nl.displayLocality)

        val uk = com.example.util.LocationRegionHelper.mapAddressToRegion("gb", "Greater London", "London")
        assertEquals("UK", uk.countryCode)
        assertEquals(null, uk.provinceName)

        val intl = com.example.util.LocationRegionHelper.mapAddressToRegion("US", "California", null)
        assertEquals("INT", intl.countryCode)
    }

    @Test
    fun testPidSchemeParserNormalizesArkHandleDoiAndRejectsUnsafe() {
        val (arkScheme, arkUrl) = com.example.domain.pid.PidSchemeParser.parse("ark:/12345/fk6123")
        assertEquals(com.example.domain.pid.PidScheme.ARK, arkScheme)
        assertEquals("https://n2t.net/ark:/12345/fk6123", arkUrl)

        val (hdlScheme, hdlUrl) = com.example.domain.pid.PidSchemeParser.parse("hdl:21.12102/archive99")
        assertEquals(com.example.domain.pid.PidScheme.HANDLE, hdlScheme)
        assertEquals("https://hdl.handle.net/21.12102/archive99", hdlUrl)

        val (doiScheme1, doiUrl1) = com.example.domain.pid.PidSchemeParser.parse("doi:10.5281/zenodo.12345")
        assertEquals(com.example.domain.pid.PidScheme.DOI, doiScheme1)
        assertEquals("https://doi.org/10.5281/zenodo.12345", doiUrl1)

        val (doiScheme2, doiUrl2) = com.example.domain.pid.PidSchemeParser.parse("10.5281/zenodo.99999")
        assertEquals(com.example.domain.pid.PidScheme.DOI, doiScheme2)
        assertEquals("https://doi.org/10.5281/zenodo.99999", doiUrl2)

        val (embeddedArk, embeddedUrl) = com.example.domain.pid.PidSchemeParser.parse(
            "https://www.nationaalarchief.nl/onderzoeken/ark:/60537/bTest"
        )
        assertEquals(com.example.domain.pid.PidScheme.ARK, embeddedArk)
        assertEquals("https://www.nationaalarchief.nl/onderzoeken/ark:/60537/bTest", embeddedUrl)

        val (badScheme, badUrl) = com.example.domain.pid.PidSchemeParser.parse("javascript:alert(1)")
        assertEquals(com.example.domain.pid.PidScheme.UNKNOWN, badScheme)
        assertEquals(null, badUrl)

        val (emptyScheme, emptyUrl) = com.example.domain.pid.PidSchemeParser.parse("   ")
        assertEquals(com.example.domain.pid.PidScheme.UNKNOWN, emptyScheme)
        assertEquals(null, emptyUrl)
    }

    @Test
    fun testVerifyPidHealthTracksActiveRedirectUnreachableAndCaching() = runBlocking {
        var hitCount = 0
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port

        server.createContext("/active") { exchange ->
            hitCount++
            val bytes = "OK".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/redirect") { exchange ->
            exchange.responseHeaders.add("Location", "http://127.0.0.1:$port/final")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/final") { exchange ->
            val bytes = "Resolved".toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/missing") { exchange ->
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }
        server.start()

        try {
            val useCase = com.example.domain.pid.VerifyPidHealthUseCase(allowLoopbackHttp = true)

            val activeReport = useCase.verify("http://127.0.0.1:$port/active")
            assertEquals(com.example.domain.pid.PidVerificationStatus.ACTIVE, activeReport.status)
            assertEquals(200, activeReport.httpStatusCode)
            assertTrue(activeReport.redirectChain.isEmpty())
            assertEquals(1, hitCount)

            // Cached result should avoid another network hit when forceRefresh = false
            useCase.verify("http://127.0.0.1:$port/active", forceRefresh = false)
            assertEquals(1, hitCount)

            // forceRefresh = true hits the server again
            useCase.verify("http://127.0.0.1:$port/active", forceRefresh = true)
            assertEquals(2, hitCount)

            val redirectReport = useCase.verify("http://127.0.0.1:$port/redirect")
            assertEquals(com.example.domain.pid.PidVerificationStatus.REDIRECTED, redirectReport.status)
            assertEquals(200, redirectReport.httpStatusCode)
            assertEquals(1, redirectReport.redirectChain.size)
            assertEquals("http://127.0.0.1:$port/final", redirectReport.finalResolvedUrl)

            val missingReport = useCase.verify("http://127.0.0.1:$port/missing")
            assertEquals(com.example.domain.pid.PidVerificationStatus.UNREACHABLE, missingReport.status)
            assertEquals(404, missingReport.httpStatusCode)

            val invalidReport = useCase.verify("not a valid pid !!!")
            assertEquals(com.example.domain.pid.PidVerificationStatus.UNKNOWN, invalidReport.status)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun testOaiPmhClientIdentifyFormatsSetsRecordsResumptionAndErrors() = runBlocking {
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        val baseUrl = "http://127.0.0.1:$port/oai"

        server.createContext("/oai") { exchange ->
            val query = exchange.requestURI.rawQuery.orEmpty()
            val xml = when {
                query.contains("verb=Identify") -> """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                      <responseDate>2026-12-01T10:00:00Z</responseDate>
                      <Identify>
                        <repositoryName>Test Nationaal Archief OAI</repositoryName>
                        <baseURL>$baseUrl</baseURL>
                        <protocolVersion>2.0</protocolVersion>
                        <adminEmail>archief@example.nl</adminEmail>
                        <earliestDatestamp>2005-01-01T00:00:00Z</earliestDatestamp>
                        <deletedRecord>transient</deletedRecord>
                        <granularity>YYYY-MM-DDThh:mm:ssZ</granularity>
                      </Identify>
                    </OAI-PMH>
                """.trimIndent()
                query.contains("verb=ListMetadataFormats") -> """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                      <ListMetadataFormats>
                        <metadataFormat>
                          <metadataPrefix>oai_ead</metadataPrefix>
                          <schema>http://www.loc.gov/ead/ead.xsd</schema>
                          <metadataNamespace>urn:isbn:1-931666-22-9</metadataNamespace>
                        </metadataFormat>
                        <metadataFormat>
                          <metadataPrefix>oai_dc</metadataPrefix>
                          <schema>http://www.openarchives.org/OAI/2.0/oai_dc.xsd</schema>
                          <metadataNamespace>http://www.openarchives.org/OAI/2.0/oai_dc/</metadataNamespace>
                        </metadataFormat>
                      </ListMetadataFormats>
                    </OAI-PMH>
                """.trimIndent()
                query.contains("verb=ListSets") -> """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                      <ListSets>
                        <set>
                          <setSpec>voc_archieven</setSpec>
                          <setName>VOC Archieven</setName>
                        </set>
                        <resumptionToken completeListSize="12" cursor="0">sets_page_2</resumptionToken>
                      </ListSets>
                    </OAI-PMH>
                """.trimIndent()
                query.contains("verb=ListRecords") && query.contains("resumptionToken=page2") -> """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                      <ListRecords>
                        <record>
                          <header>
                            <identifier>oai:na:2</identifier>
                            <datestamp>2026-11-20</datestamp>
                          </header>
                          <metadata>
                            <oai_dc:dc xmlns:oai_dc="http://www.openarchives.org/OAI/2.0/oai_dc/" xmlns:dc="http://purl.org/dc/elements/1.1/">
                              <dc:title>Tweede Inventaris Pagina 2</dc:title>
                              <dc:publisher>Nationaal Archief</dc:publisher>
                              <dc:identifier>hdl:21.12102/page2</dc:identifier>
                            </oai_dc:dc>
                          </metadata>
                        </record>
                      </ListRecords>
                    </OAI-PMH>
                """.trimIndent()
                query.contains("verb=ListRecords") && query.contains("set=empty") -> """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                      <error code="noRecordsMatch">Geen archiefbeschrijvingen gevonden.</error>
                    </OAI-PMH>
                """.trimIndent()
                query.contains("verb=ListRecords") -> """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                      <responseDate>2026-12-01T10:05:00Z</responseDate>
                      <ListRecords>
                        <record>
                          <header>
                            <identifier>oai:na:1</identifier>
                            <datestamp>2026-11-18</datestamp>
                            <setSpec>voc_archieven</setSpec>
                          </header>
                          <metadata>
                            <oai_dc:dc xmlns:oai_dc="http://www.openarchives.org/OAI/2.0/oai_dc/" xmlns:dc="http://purl.org/dc/elements/1.1/">
                              <dc:title>Resoluties Staten-Generaal</dc:title>
                              <dc:publisher>Nationaal Archief</dc:publisher>
                              <dc:date>1648-1672</dc:date>
                              <dc:description>Originele resoluties en instructies.</dc:description>
                              <dc:identifier>ark:/60537/bTest1</dc:identifier>
                              <dc:rights>CC0 1.0</dc:rights>
                            </oai_dc:dc>
                          </metadata>
                        </record>
                        <resumptionToken completeListSize="2" cursor="0">page2</resumptionToken>
                      </ListRecords>
                    </OAI-PMH>
                """.trimIndent()
                query.contains("verb=GetRecord") -> """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <OAI-PMH xmlns="http://www.openarchives.org/OAI/2.0/">
                      <GetRecord>
                        <record>
                          <header>
                            <identifier>oai:na:single</identifier>
                            <datestamp>2026-11-25</datestamp>
                          </header>
                          <metadata>
                            <oai_dc:dc xmlns:oai_dc="http://www.openarchives.org/OAI/2.0/oai_dc/" xmlns:dc="http://purl.org/dc/elements/1.1/">
                              <dc:title>Enkel Record Charter</dc:title>
                              <dc:identifier>doi:10.5281/zenodo.777</dc:identifier>
                            </oai_dc:dc>
                          </metadata>
                        </record>
                      </GetRecord>
                    </OAI-PMH>
                """.trimIndent()
                else -> """<OAI-PMH><error code="badVerb">Unknown verb</error></OAI-PMH>"""
            }
            val bytes = xml.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/xml; charset=utf-8")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()

        try {
            val client = com.example.data.remote.oai.OaiPmhClient(allowLoopbackHttp = true)

            val identity = client.identify(baseUrl).getOrThrow()
            assertEquals("Test Nationaal Archief OAI", identity.repositoryName)
            assertEquals("2.0", identity.protocolVersion)
            assertEquals(listOf("archief@example.nl"), identity.adminEmails)

            val formats = client.listMetadataFormats(baseUrl).getOrThrow()
            assertEquals(listOf("oai_ead", "oai_dc"), formats.map { it.metadataPrefix })

            val (sets, setToken) = client.listSets(baseUrl).getOrThrow()
            assertEquals(1, sets.size)
            assertEquals("voc_archieven", sets.first().setSpec)
            assertEquals("sets_page_2", setToken?.token)

            val page1 = client.listRecords(baseUrl, "oai_dc", endpointDisplayName = "NA Test").getOrThrow()
            assertEquals(1, page1.records.size)
            assertEquals("Resoluties Staten-Generaal", page1.records.first().title)
            assertEquals("ark:/60537/bTest1", page1.records.first().pidIdentifier)
            assertEquals("https://n2t.net/ark:/60537/bTest1", page1.records.first().persistentUrl)
            assertEquals("page2", page1.resumptionToken?.token)

            val page2 = client.listRecords(baseUrl, resumptionToken = page1.resumptionToken?.token, endpointDisplayName = "NA Test").getOrThrow()
            assertEquals(1, page2.records.size)
            assertEquals("https://hdl.handle.net/21.12102/page2", page2.records.first().persistentUrl)
            assertEquals(null, page2.resumptionToken)

            val single = client.getRecord(baseUrl, "oai:na:single", "oai_dc", "NA Test").getOrThrow()
            assertEquals("Enkel Record Charter", single.title)
            assertEquals("https://doi.org/10.5281/zenodo.777", single.persistentUrl)

            val errorResult = client.listRecords(baseUrl, setSpec = "empty")
            assertTrue(errorResult.isFailure)
            val err = errorResult.exceptionOrNull()
            assertTrue(err is com.example.domain.oai.OaiPmhException)
            assertEquals("noRecordsMatch", (err as com.example.domain.oai.OaiPmhException).errorCode)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun testRssAtomFeedParserParsesRssAndAtomAndHandlesMalformedXml() {
        val rssSource = com.example.data.remote.rss.ArchivalFeedSource(
            id = "test_rce",
            sourceName = "RCE Test",
            feedUrl = "https://www.cultureelerfgoed.nl/service/rss",
            countryCode = "NL",
            languageCode = "nl",
            category = "Digitaal Erfgoed",
            rights = "CC0",
            requireKeywordFilter = true
        )
        val rssXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <item>
                  <title>Nieuwe richtlijn voor &amp; digitaal erfgoed</title>
                  <link>https://www.cultureelerfgoed.nl/nieuws/richtlijn-erfgoed</link>
                  <description>&lt;p&gt;Belangrijke update voor archiefinstellingen.&lt;/p&gt;</description>
                  <pubDate>Tue, 01 Dec 2026 09:00:00 +0100</pubDate>
                </item>
                <item>
                  <title>Sportuitslagen van dit weekend</title>
                  <link>https://www.example.nl/sport</link>
                  <description>Voetbal en wielrennen in het stadion.</description>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val rssItems = com.example.data.remote.rss.RssAtomFeedParser.parse(rssXml, rssSource)
        assertEquals(1, rssItems.size)
        assertEquals("Nieuwe richtlijn voor & digitaal erfgoed", rssItems.first().title)
        assertFalse(rssItems.first().summary.contains("<p>"))

        val atomSource = rssSource.copy(id = "test_kvan", requireKeywordFilter = false)
        val atomXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <title>KVAN Jaarcongres 2026</title>
                <link rel="alternate" href="https://www.kvan.nl/nieuws/congres-2026"/>
                <summary>Verslag van het jaarlijkse archiefcongres.</summary>
                <published>2026-12-01T08:30:00Z</published>
              </entry>
            </feed>
        """.trimIndent()
        val atomItems = com.example.data.remote.rss.RssAtomFeedParser.parse(atomXml, atomSource)
        assertEquals(1, atomItems.size)
        assertEquals("https://www.kvan.nl/nieuws/congres-2026", atomItems.first().sourceUrl)

        val brokenItems = com.example.data.remote.rss.RssAtomFeedParser.parse("<broken><xml", atomSource)
        assertTrue(brokenItems.isEmpty())
    }

    @Test
    fun testAiAssistantRefuseOrCiteEnforcesEvidenceGrounding() {
        val repo = AiAssistantRepository()
        val standardRefusal = "Deze informatie staat niet in de beschikbare geverifieerde bronnen."

        // 1) Explicit [REFUSE] marker from model
        val explicitRefused = repo.evaluateRefuseOrCite(
            question = "Wat is het geheim dossiernummer 99999?",
            rawAnswer = "[REFUSE] Geen geverifieerde archiefgegevens beschikbaar.",
            standardRefusalMessage = standardRefusal
        )
        assertTrue(explicitRefused.isRefused)
        assertTrue(explicitRefused.citations.isEmpty())
        assertTrue(explicitRefused.redirectInstitutions.isNotEmpty())
        assertFalse(explicitRefused.displayText.contains("[REFUSE]"))

        // 2) Ungrounded answer with zero citations or matching keywords must also refuse
        val ungrounded = repo.evaluateRefuseOrCite(
            question = "Wat is het recept voor appeltaart?",
            rawAnswer = "Meng appels met suiker en kaneel.",
            standardRefusalMessage = standardRefusal
        )
        assertTrue(ungrounded.isRefused)
        assertTrue(ungrounded.citations.isEmpty())
        assertTrue(ungrounded.redirectInstitutions.isNotEmpty())
        assertEquals(standardRefusal, ungrounded.displayText)

        // 3) Grounded answer with [SOURCE: <url>] succeeds cleanly and strips inline source tag
        val grounded = repo.evaluateRefuseOrCite(
            question = "Hoe werkt overbrenging volgens de Archiefwet?",
            rawAnswer = "Overbrenging naar het Nationaal Archief gebeurt na afloop van de wettelijke termijn [SOURCE: https://www.nationaalarchief.nl/].",
            standardRefusalMessage = standardRefusal
        )
        assertFalse(grounded.isRefused)
        assertTrue(grounded.redirectInstitutions.isEmpty())
        assertTrue(grounded.citations.any { it.url.contains("nationaalarchief.nl") })
        assertFalse(grounded.displayText.contains("[SOURCE:"))
    }

    @Test
    fun testEventLogCrudLifecycle() = runBlocking {
        val repo = ArchiefRepository()
        assertTrue(repo.eventLogs.first().isEmpty())

        val entry = com.example.data.model.EventLogEntry(
            eventId = "ev_kvan_1",
            eventTitle = "KVAN Archivarissendag",
            organizer = "KVAN",
            eventDateEpochMillis = 1793000000000L,
            notes = "Sterke presentatie over MDTO en duurzaam e-depot.",
            keyTakeaways = "Gebruik consistente PID-verificatie.",
            actionItems = "OAI-PMH feed testen met team"
        )
        repo.saveEventLog(entry)
        val afterSave = repo.eventLogs.first()
        assertEquals(1, afterSave.size)
        assertEquals("Sterke presentatie over MDTO en duurzaam e-depot.", afterSave.first().notes)

        repo.saveEventLog(entry.copy(notes = "Bijgewerkte notitie"))
        val afterUpdate = repo.eventLogs.first()
        assertEquals(1, afterUpdate.size)
        assertEquals("Bijgewerkte notitie", afterUpdate.first().notes)

        repo.deleteEventLog("ev_kvan_1")
        assertTrue(repo.eventLogs.first().isEmpty())

        repo.saveEventLog(entry)
        assertEquals(1, repo.eventLogs.first().size)
        repo.clearAllEventLogs()
        assertTrue(repo.eventLogs.first().isEmpty())
    }
}

