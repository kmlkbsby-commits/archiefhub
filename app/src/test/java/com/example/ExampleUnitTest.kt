package com.example

import com.example.data.model.Country
import com.example.data.repository.AiAssistantRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiefHubUnitTest {

    @Test
    fun testCountryDefaults() {
        val defaultCountry = Country.ALL.find { it.isDefault }
        assertNotNull(defaultCountry)
        assertEquals("NL", defaultCountry?.code)
        assertEquals("Nederland", defaultCountry?.name)
    }

    @Test
    fun testAiAssistantGroundedResponseForOais() = runBlocking {
        val assistantRepo = AiAssistantRepository()
        val response = assistantRepo.sendMessage("Wat is het OAIS model?")
        
        assertNotNull(response)
        assertFalse(response.isUser)
        assertTrue(response.text.contains("ISO 14721"))
        assertTrue(response.text.contains("Ingest"))
        assertTrue(response.text.contains("Archival Storage"))
        assertTrue(response.citations.isNotEmpty())
        assertEquals("ISO / CCSDS", response.citations.first().institution)
    }

    @Test
    fun testAiAssistantGroundedResponseForArchiefwet() = runBlocking {
        val assistantRepo = AiAssistantRepository()
        val response = assistantRepo.sendMessage("Wat zijn de overbrengingstermijnen in de Archiefwet?")
        
        assertNotNull(response)
        assertTrue(response.text.contains("10 jaar"))
        assertTrue(response.text.contains("Archivering bij de bron"))
        assertTrue(response.citations.any { it.title.contains("Archiefwet") })
    }

    @Test
    fun testAiAssistantClearHistory() = runBlocking {
        val assistantRepo = AiAssistantRepository()
        assistantRepo.sendMessage("Test vraag")
        val messagesAfterSend = assistantRepo.messages.first()
        assertTrue(messagesAfterSend.size >= 2)

        assistantRepo.clearHistory()
        val messagesAfterClear = assistantRepo.messages.first()
        assertEquals(1, messagesAfterClear.size) // Only initial welcome
    }

    @Test
    fun testSignInResultSuccessAndFailure() {
        val successResult = com.example.data.auth.SignInResult.Success(
            email = "archivaris@erfgoedinstelling.nl",
            displayName = "Test Gebruiker"
        )
        assertEquals("archivaris@erfgoedinstelling.nl", successResult.email)
        assertEquals("Test Gebruiker", successResult.displayName)

        val errorResult = com.example.data.auth.SignInResult.Error("Sign-in cancelled")
        assertEquals("Sign-in cancelled", errorResult.message)

        val cancelledResult = com.example.data.auth.SignInResult.Cancelled
        assertTrue(cancelledResult is com.example.data.auth.SignInResult)
    }

    @Test
    fun testVacanciesListContainsNationaalArchiefAndInternship() {
        val repo = com.example.data.repository.ArchiefRepository()
        val vacancies = repo.allVacancies
        assertTrue(vacancies.isNotEmpty())
        assertTrue(vacancies.any { it.organization.contains("Nationaal Archief") })
        assertTrue(vacancies.any { it.isInternship })
    }

    @Test
    fun testHeritageOrganizationsContainsRHCs() {
        val repo = com.example.data.repository.ArchiefRepository()
        val orgs = repo.heritageOrganizations
        assertTrue(orgs.isNotEmpty())
        assertTrue(orgs.any { it.category.contains("Regionaal Historisch Centrum") })
        assertTrue(orgs.any { it.abbreviation == "HCL" || it.abbreviation == "BHIC" || it.abbreviation == "Groninger Archieven" })
    }

    @Test
    fun testAdminResolveReportedTopic() = runBlocking {
        val repo = com.example.data.repository.ArchiefRepository()
        // Reports queue starts empty (zero dummy reports)
        assertTrue(repo.reportedTopics.first().isEmpty())

        // Submit a genuine report and resolve it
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

        // Resolve by approving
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
        val prefsDefault = com.example.data.model.UserPreferences()
        assertEquals("NL", prefsDefault.selectedCountryCode)
        assertEquals("nl", prefsDefault.selectedLanguageCode)
        assertEquals("NL", prefsDefault.location)
        assertEquals("nl", prefsDefault.language)

        val prefsCustom = com.example.data.model.UserPreferences(location = "nl", language = "nl")
        assertEquals("nl", prefsCustom.location)
        assertEquals("nl", prefsCustom.language)
        assertEquals("nl", prefsCustom.selectedCountryCode)
        assertEquals("nl", prefsCustom.selectedLanguageCode)
    }

    @Test
    fun testFetchArchiveNewsByLocation() = runBlocking {
        val repo = com.example.data.repository.ArchiefRepository()
        val nlNews = repo.fetchArchiveNews("NL").first()
        assertTrue(nlNews.isNotEmpty())
        assertTrue(nlNews.any { it.countryCode == "NL" })

        val intNews = repo.fetchArchiveNews("INT").first()
        assertTrue(intNews.isNotEmpty())
        assertTrue(intNews.any { it.countryCode == "INT" })
    }

    @Test
    fun testIsContentNew() {
        val now = java.time.LocalDateTime.now()
        val recentContent = now.minusHours(12)
        val boundaryContent = now.minusHours(47)
        val oldContent = now.minusHours(55)

        assertTrue(com.example.util.isContentNew(recentContent))
        assertTrue(com.example.util.isContentNew(boundaryContent))
        assertFalse(com.example.util.isContentNew(oldContent))

        val recentEpoch = System.currentTimeMillis() - (10 * 3600 * 1000L)
        val oldEpoch = System.currentTimeMillis() - (72 * 3600 * 1000L)
        assertTrue(com.example.util.isContentNew(recentEpoch))
        assertFalse(com.example.util.isContentNew(oldEpoch))
    }

    @Test
    fun testDynamicCalendarEventsMatchCurrentLocalDate() {
        val repo = com.example.data.repository.ArchiefRepository()
        val events = repo.events
        assertTrue(events.isNotEmpty())

        val today = java.time.LocalDate.now()
        val currentYearMonth = java.time.YearMonth.from(today)

        // Verify there is an event on today
        val todayEvent = events.find { it.toLocalDate() == today }
        assertNotNull("Expected an event dynamically scheduled for today", todayEvent)
        assertEquals(today.dayOfMonth, todayEvent?.dayNumber)

        // Verify upcoming events in the current month
        val currentMonthEvents = events.filter {
            val date = it.toLocalDate()
            date.year == currentYearMonth.year && date.month == currentYearMonth.month
        }
        assertTrue(currentMonthEvents.isNotEmpty())
    }

    @Test
    fun testOfficialDutchHolidaysOnly() {
        val repo = com.example.data.repository.ArchiefRepository()
        val specialDays = repo.specialCalendarDays
        assertTrue(specialDays.isNotEmpty())

        val currentYear = java.time.LocalDate.now().year
        val currentYearHolidays = specialDays.filter { it.yearMonth.year == currentYear }

        // Must contain strictly the 11 official Dutch holidays
        assertEquals(11, currentYearHolidays.size)
        assertTrue(currentYearHolidays.all { it.category == com.example.data.model.SpecialDayCategory.PUBLIC_HOLIDAY })
        assertTrue(currentYearHolidays.all { it.officialAuthority == "Rijksoverheid" })

        // Check essential holidays exist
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

        // Check non-official days are absent
        assertFalse(currentYearHolidays.any { it.title.contains("Sint-Maarten") })
        assertFalse(currentYearHolidays.any { it.title.contains("Allerheiligen") })
        assertFalse(currentYearHolidays.any { it.title.contains("Erfgoeddag") })
        assertFalse(currentYearHolidays.any { it.title.contains("Audiovisueel") })
    }

    @Test
    fun testEventDateFormattingAcrossMonthBoundaries() {
        // Test date badge and full formatting at month ends, month beginnings, and middle of month
        fun makeEventAtDate(date: java.time.LocalDate): com.example.data.model.EventItem {
            val zdt = date.atTime(10, 0).atZone(java.time.ZoneId.systemDefault())
            return com.example.data.model.EventItem(
                id = "test_ev_${date}",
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
                monthDisplay = com.example.util.DutchDateFormatter.getMonthAbbr(date.monthValue),
                weekdayDisplay = "MA",
                speakers = "Spreker",
                programSchedule = emptyList(),
                meetingFormat = "Fysiek"
            )
        }

        val eventOct31 = makeEventAtDate(java.time.LocalDate.of(2026, 10, 31))
        assertEquals(31, eventOct31.toLocalDate().dayOfMonth)
        assertEquals(java.time.Month.OCTOBER, eventOct31.toLocalDate().month)
        assertTrue(eventOct31.formatDayMonth().startsWith("31"))
        assertTrue(eventOct31.formatFullDate().contains("31 oktober 2026"))

        val eventNov1 = makeEventAtDate(java.time.LocalDate.of(2026, 11, 1))
        assertEquals(1, eventNov1.toLocalDate().dayOfMonth)
        assertEquals(java.time.Month.NOVEMBER, eventNov1.toLocalDate().month)
        assertTrue(eventNov1.formatDayMonth().startsWith("1"))
        assertTrue(eventNov1.formatFullDate().contains("1 november 2026"))

        val eventNov12 = makeEventAtDate(java.time.LocalDate.of(2026, 11, 12))
        assertEquals(12, eventNov12.toLocalDate().dayOfMonth)
        assertTrue(eventNov12.formatDayMonth().startsWith("12"))
        assertTrue(eventNov12.formatFullDate().contains("12 november 2026"))

        val eventDec31 = makeEventAtDate(java.time.LocalDate.of(2026, 12, 31))
        assertEquals(31, eventDec31.toLocalDate().dayOfMonth)
        assertTrue(eventDec31.formatDayMonth().startsWith("31"))
        assertTrue(eventDec31.formatFullDate().contains("31 december 2026"))
    }

    @Test
    fun testLinkSecurityHttpsEnforcement() {
        val manager = com.example.util.link.LinkSecurityManager

        // Converts HTTP to HTTPS
        assertEquals("https://www.kvan.nl/agenda", manager.enforceHttps("http://www.kvan.nl/agenda"))
        assertEquals("https://www.nationaalarchief.nl/onderzoeken", manager.enforceHttps("http://www.nationaalarchief.nl/onderzoeken"))

        // Preserves existing HTTPS
        assertEquals("https://openarchieven.nl/saa:123", manager.enforceHttps("https://openarchieven.nl/saa:123"))

        // Handles schemeless URLs
        assertEquals("https://www.europeana.eu/item", manager.enforceHttps("www.europeana.eu/item"))

        // Blocks malicious / unsafe schemes
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("javascript:alert(1)"))
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("file:///etc/passwd"))
        assertEquals("https://www.nationaalarchief.nl/", manager.enforceHttps("data:text/html,bad"))
    }

    @Test
    fun testLinkSecurityFallbackResolution() {
        val manager = com.example.util.link.LinkSecurityManager

        // Nationaal Archief
        val (naFallback, naName) = manager.getFallbackUrlFor("https://www.nationaalarchief.nl/onderzoeken/archief/1.01.02/invnr/123")
        assertEquals("https://www.nationaalarchief.nl/", naFallback)
        assertTrue(naName.contains("Nationaal Archief"))

        // Open Archieven
        val (oaFallback, oaName) = manager.getFallbackUrlFor("https://www.openarchieven.nl/saa:9f234c01-7132-498b-9602-0001")
        assertEquals("https://www.openarchieven.nl/", oaFallback)
        assertTrue(oaName.contains("Open Archieven"))

        // Europeana
        val (euFallback, euName) = manager.getFallbackUrlFor("https://www.europeana.eu/item/9200301/BibliographicResource_123")
        assertEquals("https://www.europeana.eu/", euFallback)
        assertTrue(euName.contains("Europeana"))

        // KVAN
        val (kvanFallback, kvanName) = manager.getFallbackUrlFor("https://www.kvan.nl/agenda/vakoverleg")
        assertEquals("https://www.kvan.nl/", kvanFallback)
        assertTrue(kvanName.contains("KVAN"))
    }

    @Test
    fun testRemoteUrlRegistryMapping() {
        val manager = com.example.util.link.LinkSecurityManager

        manager.registerRemoteUrlMapping("custom_heritage_portal", "http://erfgoed.example.org/portal")
        assertEquals("https://erfgoed.example.org/portal", manager.enforceHttps("http://erfgoed.example.org/portal"))
    }

    @Test
    fun testAntiHallucinationPolicyRefusalOnUnknownQuery() = runBlocking {
        val assistantRepo = AiAssistantRepository()
        val response = assistantRepo.sendMessage("Wat is het geheime verdrag van Atlantis met inventarisnummer NA-99999?")

        assertNotNull(response)
        assertFalse(response.isUser)
        // Must decline to hallucinate and state that it is unverified in official records
        assertTrue(response.text.contains("niet met zekerheid geverifieerd") || response.text.contains("geen met 100% zekerheid geverifieerde gegevens"))
        assertTrue(response.text.contains("nultolerantiebeleid") || response.text.contains("Nationaal Archief"))
        assertTrue(response.citations.any { it.url.contains("nationaalarchief.nl") })
    }

    @Test
    fun testZeroMockDataCleanSlate() = runBlocking {
        val repo = com.example.data.repository.ArchiefRepository()
        // Forum starts clean for genuine user-authored topics
        val topics = repo.forumTopics.first()
        assertTrue(topics.isEmpty())

        // Reports queue starts clean
        assertTrue(repo.reportedTopics.first().isEmpty())

        // Registered test users are purged
        assertTrue(repo.archivalUsers.isEmpty())
    }

    @Test
    fun testGeldersArchiefPresenceAndVerifiedLinks() {
        val repo = com.example.data.repository.ArchiefRepository()
        val gelders = repo.heritageOrganizations.find { it.id == "inst_gelders" }
        assertNotNull(gelders)
        assertTrue(gelders!!.name.contains("Gelders Archief"))
        assertTrue(gelders.websiteUrl.startsWith("https://www.geldersarchief.nl"))
        assertTrue(repo.archiveRecords.any { it.institution.contains("Gelders Archief") })
    }

    @Test
    fun testRecentlyViewedLifecycle() = runBlocking {
        val repo = com.example.data.repository.ArchiefRepository()
        assertTrue(repo.recentlyViewed.first().isEmpty())
        repo.recordRecentlyViewed("news_1", "NEWS", "Archiefwet", "KVAN")
        val afterInsert = repo.recentlyViewed.first()
        assertEquals(1, afterInsert.size)
        assertEquals("news_1", afterInsert.first().id)

        repo.clearRecentlyViewed()
        assertTrue(repo.recentlyViewed.first().isEmpty())
    }

    @Test
    fun testExtractiveArticleSummaryIsGroundedInArticleText() {
        val aiRepo = AiAssistantRepository()
        val articleBody = "Het Nationaal Archief publiceert open data via OAIS-normen. Instellingen gebruiken blijvende identifiers voor digitale collecties."
        val summary = aiRepo.generateSummary("Open data Nationaal Archief", articleBody, "Digitaal Bewaren")
        assertTrue(summary.executiveSummary.contains("Nationaal Archief"))
        assertTrue(summary.keyTakeaways.isNotEmpty())
        assertTrue(summary.archivalStandard.contains("OAIS"))
    }
}



