package com.example

import android.app.Application
import android.content.Context
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ArchivalUser
import com.example.data.model.EventItem
import com.example.data.model.HeritageOrganization
import com.example.data.model.NewsItem
import com.example.data.model.ReportedTopic
import com.example.data.model.VacancyItem
import com.example.ui.ArchiefHubApp
import com.example.ui.admin.AdminDashboardDialog
import com.example.ui.agenda.AgendaScreen
import com.example.ui.agenda.EventProgramModal
import com.example.ui.community.CommunityScreen
import com.example.ui.components.ArchiefBottomBar
import com.example.ui.components.ArchiefLinkErrorDialog
import com.example.ui.components.ArchiefPillTabRow
import com.example.ui.components.ArchiefTopBar
import com.example.ui.detail.NewsDetailDialog
import com.example.ui.discovery.DiscoveryScreen
import com.example.ui.heritage.HeritageDirectoryModal
import com.example.ui.navigation.NavDestination
import com.example.ui.profile.ProfileScreen
import com.example.ui.theme.ArchiefHubTheme
import com.example.ui.vacancies.VacancyDetailModal
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings
import com.example.util.link.LinkErrorState
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun ensureFirebaseInitialized() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ArchiefHub", appName)
    }

    @Test
    fun launchAdIsRemovedAndHomePartnerCardDismissible() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)

        composeTestRule.setContent {
            ArchiefHubTheme {
                ArchiefHubApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Full-screen blocking launch ad must no longer exist; Home appears immediately
        composeTestRule.onNodeWithTag("gelders_archief_launch_ad").assertDoesNotExist()
        composeTestRule.onNodeWithTag("btn_skip_ad_splash").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_search_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_screen_lazy_column")
            .performScrollToNode(hasTestTag("home_gelders_archief_ad_card"))
        composeTestRule.onNodeWithTag("home_gelders_archief_ad_card").assertIsDisplayed()

        // Dismiss partner card on Home
        composeTestRule.onNodeWithTag("home_screen_lazy_column")
            .performScrollToNode(hasTestTag("btn_dismiss_home_partner"))
        composeTestRule.onNodeWithTag("btn_dismiss_home_partner").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_gelders_archief_ad_card").assertDoesNotExist()
    }

    @Test
    fun languageSwitchUpdatesVisibleStrings() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)

        composeTestRule.setContent {
            ArchiefHubTheme {
                ArchiefHubApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        viewModel.setLanguage("en")
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Discover").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Discover").assertIsDisplayed()
        composeTestRule.onNodeWithText("Community").assertIsDisplayed()
        composeTestRule.onNodeWithText("Profile").assertIsDisplayed()
    }

    @Test
    fun profileHidesPrelaunchChecklistAndAdminPanelWhenSignedOut() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)

        composeTestRule.setContent {
            ArchiefHubTheme {
                ProfileScreen(
                    viewModel = viewModel,
                    onOpenCountryPicker = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Pre-launch checklist").assertDoesNotExist()
        composeTestRule.onNodeWithTag("btn_open_admin_dashboard").assertDoesNotExist()
    }

    @Test
    fun communityDisplaysGoogleSignInGateWhenSignedOut() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)

        composeTestRule.setContent {
            ArchiefHubTheme {
                CommunityScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("community_google_signin_gate").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_community_google_signin").assertIsDisplayed()
    }

    @Test
    fun agendaWeeklyAndMonthlyViewsAreMutuallyExclusive() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)

        composeTestRule.setContent {
            ArchiefHubTheme {
                AgendaScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("agenda_week_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertDoesNotExist()

        composeTestRule.onNodeWithTag("btn_toggle_calendar_expand").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agenda_week_row").assertDoesNotExist()

        composeTestRule.onNodeWithTag("btn_toggle_calendar_expand").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agenda_week_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertDoesNotExist()
    }

    @Test
    fun profileBugReportDialogOpensAndSubmitsFeedback() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)

        composeTestRule.setContent {
            ArchiefHubTheme {
                ProfileScreen(
                    viewModel = viewModel,
                    onOpenCountryPicker = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("btn_open_bug_report"))
        composeTestRule.onNodeWithTag("btn_open_bug_report").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bug_report_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("input_bug_description").performTextInput("Test melding controle")
        composeTestRule.onNodeWithTag("btn_submit_bug_report").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bug_report_dialog").assertDoesNotExist()
    }

    @Test
    fun aiAssistantStructuredSummaryJsonParsingWorksWithAndroidJson() {
        val assistantRepo = com.example.data.repository.AiAssistantRepository()
        val jsonPayload = """
            {
              "executiveSummary": "Het Nationaal Archief publiceert open data conform OAIS-normen.",
              "keyTakeaways": [
                "Gebruik blijvende identifiers",
                "Volg MDTO-metadatastandaard"
              ],
              "archivalStandard": "OAIS / ISO 14721 & MDTO",
              "practicalAdvice": "Valideer SIP-pakketten voor e-depot opname."
            }
        """.trimIndent()

        val summary = assistantRepo.parseArticleSummaryJson(jsonPayload)
        org.junit.Assert.assertTrue(summary.executiveSummary.contains("Nationaal Archief"))
        assertEquals(2, summary.keyTakeaways.size)
        assertEquals("OAIS / ISO 14721 & MDTO", summary.archivalStandard)
        org.junit.Assert.assertTrue(summary.practicalAdvice.contains("SIP"))
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
    fun discoveryPillTabsAndStackedFiltersDoNotClipOnCompactScreen() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)
        viewModel.setLanguage("de")

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                ArchiefHubTheme {
                    Box(modifier = Modifier.width(360.dp).height(760.dp)) {
                        DiscoveryScreen(
                            viewModel = viewModel,
                            onOpenNewsDetail = {},
                            onOpenDossierDetail = {}
                        )
                    }
                }
            }
        }
        val deStrings = AppStrings.get("de")
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText(deStrings.tabNews).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Search pill and category filter sit cleanly on the same row with matching 20dp outer margins
        val searchBounds = composeTestRule.onNodeWithTag("discovery_search_input").getUnclippedBoundsInRoot()
        val filterBounds = composeTestRule.onNodeWithTag("btn_news_category_filter").getUnclippedBoundsInRoot()
        assertTrue("Search pill should span substantial width", (searchBounds.right - searchBounds.left) >= 180.dp)
        assertTrue("Search pill must meet 48dp height", (searchBounds.bottom - searchBounds.top) >= 48.dp)
        assertTrue("Filter pill must sit on same row to the right of search", filterBounds.left >= searchBounds.right && filterBounds.right <= 360.dp)
        assertTrue("Filter pill must meet 48dp height", (filterBounds.bottom - filterBounds.top) >= 48.dp)
        assertTrue("Search and filter must align on the same horizontal row", kotlin.math.abs((searchBounds.top.value + searchBounds.bottom.value) - (filterBounds.top.value + filterBounds.bottom.value)) <= 8f)

        // Scroll pill tab strip to last tab ("Stellenangebote") and verify full visibility & click
        composeTestRule.onNodeWithTag("discovery_tab_row").performScrollToIndex(3)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("discovery_tab_3").assertIsDisplayed()
        composeTestRule.onNodeWithText(deStrings.tabVacancies).assertIsDisplayed()
        val tab3Bounds = composeTestRule.onNodeWithTag("discovery_tab_3").getUnclippedBoundsInRoot()
        assertTrue(
            "Stellenangebote tab must fit cleanly inside 360dp viewport (bounds=$tab3Bounds)",
            tab3Bounds.left >= 0.dp && tab3Bounds.right <= 360.dp && (tab3Bounds.right - tab3Bounds.left) > 28.dp
        )
        composeTestRule.onNodeWithTag("discovery_tab_3").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_vacancy_filter").assertIsDisplayed()

        // Switch to Catalogs tab (index 2) and verify Heritage Guide button is visible underneath search
        composeTestRule.onNodeWithTag("discovery_tab_row").performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("discovery_tab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("search_bar_heritage_guide_btn").assertIsDisplayed()
        val guideBounds = composeTestRule.onNodeWithTag("search_bar_heritage_guide_btn").getUnclippedBoundsInRoot()
        assertTrue("Heritage Guide button must be stacked below search", guideBounds.top >= searchBounds.bottom)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
    fun communityPillChannelStripDisplaysAllChannelsAtLargeFontScale() {
        val channels = listOf(
            "algemeen" to "Algemeen",
            "ai_ocr" to "AI & OCR/HTR",
            "wetgeving" to "Wetgeving",
            "metadata" to "Metadata & Linked Data"
        )
        var lastClickedId = ""

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                ArchiefHubTheme {
                    var selectedIdx by remember { mutableIntStateOf(0) }
                    Box(modifier = Modifier.width(360.dp)) {
                        ArchiefPillTabRow(
                            items = channels,
                            selectedIndex = selectedIdx,
                            labelFor = { it.second },
                            tagFor = { _, ch -> "community_channel_${ch.first}" },
                            onSelect = { idx, ch ->
                                selectedIdx = idx
                                lastClickedId = ch.first
                            },
                            rowTag = "community_channel_row"
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("community_channel_row").performScrollToIndex(3)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("community_channel_metadata").assertIsDisplayed()
        composeTestRule.onNodeWithTag("community_channel_metadata").performClick()
        assertEquals("metadata", lastClickedId)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
    fun wideModalsRenderFullBoundsAndClickableActionsOnCompactPhone() {
        val sampleNews = NewsItem(
            id = "n_test",
            title = "Modernisering Archiefwet en duurzame digitale toegankelijkheid voor erfgoedinstellingen",
            summary = "Korte samenvatting van het wetsvoorstel.",
            fullSummary = "Uitgebreide toelichting op de nieuwe wettelijke eisen voor archiefdiensten.",
            sourceName = "Nationaal Archief",
            sourceUrl = "https://www.nationaalarchief.nl/",
            publishedDate = "2026-10-20",
            countryCode = "NL",
            languageCode = "de",
            category = "Wetgeving & Beleid",
            rights = "CC BY 4.0",
            verificationDate = "2026-10-21"
        )
        val sampleVacancy = VacancyItem(
            id = "v_test",
            title = "Senior Informatie- en E-Depot Architect",
            organization = "Gelders Archief & Erfgoedpartners",
            location = "Arnhem",
            employmentType = "Vast",
            hoursPerWeek = "36 uur",
            salaryScale = "Schaal 11",
            deadline = "2026-12-15",
            summary = "Beheer en doorontwikkeling van het regionale e-depot.",
            requirements = listOf("Ervaring met OAIS en MDTO-metadatastandaarden."),
            benefits = listOf("Hybride werken en opleidingsbudget."),
            applyUrl = "https://www.geldersarchief.nl/",
            publishedDate = "2026-10-18",
            isFeatured = true
        )
        val sampleOrgs = listOf(
            HeritageOrganization(
                id = "org_1",
                name = "Nationaal Archief Den Haag",
                abbreviation = "NA",
                province = "Zuid-Holland",
                city = "Den Haag",
                category = "Rijksarchief",
                websiteUrl = "https://www.nationaalarchief.nl/",
                catalogUrl = "https://www.nationaalarchief.nl/onderzoeken",
                apiPidSupport = "OAI-PMH, IIIF",
                description = "Centraal rijksarchief van Nederland.",
                visitorAddress = "Prins Willem-Alexanderhof 20"
            )
        )
        val sampleEvent = EventItem(
            id = "e_test",
            title = "Symposium Digitale Duurzaamheid en Open Linked Data",
            organizer = "KVAN / Nationaal Archief",
            startTimestamp = 1793000000000L,
            endTimestamp = 1793010000000L,
            dateDisplay = "26 okt 2026",
            timeDisplay = "09:30 - 16:30",
            locationOrOnline = "Den Haag & Livestream",
            isOnline = false,
            language = "nl",
            price = "Gratis",
            registrationDeadline = "2026-10-24",
            sourceUrl = "https://www.nationaalarchief.nl/",
            lastVerifiedDate = "2026-10-20",
            category = "Congres",
            programSchedule = listOf("09:30 Opening & Keynote")
        )
        val sampleReports = listOf(
            ReportedTopic(
                topicId = "t1",
                topicTitle = "Testonderwerp moderatie",
                authorName = "Test Auteur",
                reportReason = "Controle verzoek",
                reportedTimestamp = "Vandaag",
                status = "PENDING"
            )
        )
        val sampleUsers = listOf(
            ArchivalUser(
                id = "u1",
                name = "Jan de Vries",
                title = "Archivaris",
                institution = "Gelders Archief",
                email = "jan@example.nl",
                role = "Archivaris"
            )
        )

        var step by mutableIntStateOf(0)
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                ArchiefHubTheme {
                    Box(modifier = Modifier.width(360.dp).height(760.dp)) {
                        when (step) {
                            0 -> NewsDetailDialog(
                                newsItem = sampleNews,
                                isSaved = false,
                                languageCode = "de",
                                onToggleSave = {},
                                onDismiss = {}
                            )
                            1 -> VacancyDetailModal(
                                vacancy = sampleVacancy,
                                isSaved = false,
                                languageCode = "de",
                                onToggleSave = {},
                                onDismiss = {}
                            )
                            2 -> HeritageDirectoryModal(
                                organizations = sampleOrgs,
                                selectedProvince = "ALL",
                                languageCode = "de",
                                onProvinceSelect = {},
                                onDismiss = {}
                            )
                            3 -> AdminDashboardDialog(
                                reportedTopics = sampleReports,
                                archivalUsers = sampleUsers,
                                languageCode = "de",
                                onResolveReport = { _, _ -> },
                                onDismiss = {}
                            )
                            4 -> EventProgramModal(
                                event = sampleEvent,
                                languageCode = "de",
                                onClose = {},
                                onAddToCalendar = {},
                                onShare = {},
                                onOpenSource = {}
                            )
                            5 -> ArchiefLinkErrorDialog(
                                errorState = LinkErrorState(
                                    originalUrl = "https://www.nationaalarchief.nl/onderzoeken/zeer-lange-url-voor-test",
                                    fallbackUrl = "https://www.nationaalarchief.nl/",
                                    domainName = "Nationaal Archief",
                                    statusCode = 404,
                                    errorDescription = "Not Found"
                                ),
                                languageCode = "de",
                                onDismiss = {},
                                onOpenFallback = {},
                                onForceOpen = {},
                                onReportBroken = {}
                            )
                        }
                    }
                }
            }
        }

        // Step 0: NewsDetailDialog
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_detail_open_source").assertIsDisplayed()

        // Step 1: VacancyDetailModal
        step = 1
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_apply_vacancy").assertIsDisplayed()

        // Step 2: HeritageDirectoryModal
        step = 2
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("heritage_directory_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("heritage_search_field").assertIsDisplayed()
        composeTestRule.onNodeWithTag("heritage_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("heritage_modal_close_button").assertIsDisplayed()

        // Step 3: AdminDashboardDialog
        step = 3
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_dashboard_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_metric_meldingen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_metric_gebruikers").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reported_topics_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_dialog_close").assertIsDisplayed()

        // Step 4: EventProgramModal
        step = 4
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_share_event_e_test").assertIsDisplayed()

        // Step 5: ArchiefLinkErrorDialog
        step = 5
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_link_fallback_main").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_link_force_open").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_link_copy").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_link_report").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
    fun topAndBottomBarsRenderWithoutClippingInLongLanguages() {
        var langCode by mutableStateOf("de")

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                ArchiefHubTheme {
                    Box(modifier = Modifier.width(360.dp)) {
                        androidx.compose.foundation.layout.Column {
                            ArchiefTopBar(
                                currentDestination = NavDestination.DISCOVER,
                                countryCode = "NL",
                                languageCode = langCode,
                                isDarkMode = false,
                                onOpenCountryPicker = {},
                                onSelectLanguage = {},
                                onToggleTheme = {},
                                onOpenAssistant = {}
                            )
                            ArchiefBottomBar(
                                currentDestination = NavDestination.DISCOVER,
                                onNavigate = {},
                                languageCode = langCode
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val deStrings = AppStrings.get("de")
        composeTestRule.onNodeWithText(deStrings.navHome).assertIsDisplayed()
        composeTestRule.onNodeWithText(deStrings.navDiscover).assertIsDisplayed()
        composeTestRule.onNodeWithText(deStrings.navAgenda).assertIsDisplayed()
        composeTestRule.onNodeWithText(deStrings.navCommunity).assertIsDisplayed()
        composeTestRule.onNodeWithText(deStrings.navProfile).assertIsDisplayed()

        langCode = "es"
        composeTestRule.waitForIdle()
        val esStrings = AppStrings.get("es")
        composeTestRule.onNodeWithText(esStrings.navHome).assertIsDisplayed()
        composeTestRule.onNodeWithText(esStrings.navDiscover).assertIsDisplayed()
        composeTestRule.onNodeWithText(esStrings.navAgenda).assertIsDisplayed()
        composeTestRule.onNodeWithText(esStrings.navCommunity).assertIsDisplayed()
        composeTestRule.onNodeWithText(esStrings.navProfile).assertIsDisplayed()
    }

    @Test
    fun aiAssistantJsonParserHandlesMarkdownFencesAndRejectsEmptyOrMalformedJson() {
        val assistantRepo = com.example.data.repository.AiAssistantRepository()

        val fenced = """
            ```json
            {
              "executiveSummary": "Korte samenvatting.",
              "keyTakeaways": ["Punt 1"],
              "archivalStandard": "MDTO",
              "practicalAdvice": "Pas MDTO toe."
            }
            ```
        """.trimIndent()
        val parsed = assistantRepo.parseArticleSummaryJson(fenced)
        assertEquals("Korte samenvatting.", parsed.executiveSummary)
        assertEquals("MDTO", parsed.archivalStandard)

        var threwOnEmpty = false
        try {
            assistantRepo.parseArticleSummaryJson("{}")
        } catch (_: IllegalStateException) {
            threwOnEmpty = true
        }
        assertTrue("Empty JSON summary should fail cleanly", threwOnEmpty)

        var threwOnMalformed = false
        try {
            assistantRepo.parseArticleSummaryJson("Geen JSON beschikbaar")
        } catch (_: Exception) {
            threwOnMalformed = true
        }
        assertTrue("Malformed non-JSON response should throw cleanly", threwOnMalformed)
    }

    @Test
    fun stepByStepBackNavigationDismissesSubTabAndCalendarViewBeforeReturningHome() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)
        var backDispatcher: OnBackPressedDispatcher? = null

        composeTestRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            ArchiefHubTheme {
                ArchiefHubApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Go to Discover -> Catalogs tab (index 2)
        composeTestRule.onNodeWithTag("tab_discover").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("discovery_tab_row").performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("discovery_tab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("search_bar_heritage_guide_btn").assertIsDisplayed()

        // First back: returns to Discover default tab (0), stays in Discover
        composeTestRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_news_category_filter").assertIsDisplayed()
        composeTestRule.onNodeWithTag("discovery_screen").assertIsDisplayed()

        // Second back: returns to Home
        composeTestRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_search_card").assertIsDisplayed()

        // Go to Agenda -> toggle Monthly Grid
        composeTestRule.onNodeWithTag("tab_agenda").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_toggle_calendar_expand").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertIsDisplayed()

        // First back: collapses Monthly Grid to Weekly strip
        composeTestRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agenda_week_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertDoesNotExist()

        // Second back: returns to Home
        composeTestRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_search_card").assertIsDisplayed()
    }

    @Test
    fun linkErrorCopyCallbackAndLocalizedErrorNoticesWorkSafely() {
        var copied = false
        composeTestRule.setContent {
            ArchiefHubTheme {
                ArchiefLinkErrorDialog(
                    errorState = LinkErrorState(
                        originalUrl = "https://www.nationaalarchief.nl/404",
                        fallbackUrl = "https://www.nationaalarchief.nl/",
                        domainName = "Nationaal Archief",
                        statusCode = 404,
                        errorDescription = "Not Found"
                    ),
                    languageCode = "nl",
                    onDismiss = {},
                    onOpenFallback = {},
                    onForceOpen = {},
                    onReportBroken = {},
                    onCopySuccess = { copied = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_link_copy").performClick()
        composeTestRule.waitForIdle()
        assertTrue(copied)

        listOf("nl", "en", "de", "fr", "es").forEach { code ->
            val s = AppStrings.get(code)
            assertFalse(s.syncFailedNotice.isBlank())
            assertFalse(s.cloudSyncErrorNotice.isBlank())
            assertFalse(s.noBrowserErrorNotice.isBlank())
            assertFalse(s.linkCopiedNotice.isBlank())
            assertFalse(s.shareUnavailableNotice.isBlank())
            assertFalse(s.locationPermissionDeniedTitle.isBlank())
            assertFalse(s.locationPermissionDeniedBody.isBlank())
            assertFalse(s.allowLocationPermissionBtn.isBlank())
            assertFalse(s.openAppSettingsBtn.isBlank())
            assertFalse(s.openLocationSettingsBtn.isBlank())
        }
    }

    @Test
    fun locationPermissionCallToActionAndNonBlockingManualSelection() {
        var retryTapped = false
        var appSettingsTapped = false
        var locationSettingsTapped = false
        var selectedCountry = ""
        var permissionState by mutableStateOf(com.example.util.LocationPermissionState.DENIED_CAN_RETRY)

        composeTestRule.setContent {
            ArchiefHubTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.LocationPermissionActionCard(
                        languageCode = "nl",
                        hasPreviouslyRequested = true,
                        isDetecting = false,
                        onMarkPermissionRequested = {},
                        onDetectRegion = {},
                        onSettingsLaunchFailed = {},
                        testStateOverride = permissionState,
                        onRequestPermissionOverride = { retryTapped = true },
                        onOpenAppSettingsOverride = { appSettingsTapped = true },
                        onOpenDeviceLocationSettingsOverride = { locationSettingsTapped = true }
                    )
                    com.example.ui.components.CountryPickerDialog(
                        currentCountryCode = "NL",
                        languageCode = "nl",
                        onSelectCountry = { selectedCountry = it },
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1) Denied (can retry): explicit "Toegang verlenen" & "Instellingen openen" CTAs appear
        val nlStrings = AppStrings.get("nl")
        composeTestRule.onNodeWithTag("btn_request_location_permission").assertIsDisplayed().performClick()
        assertTrue(retryTapped)
        composeTestRule.onNodeWithTag("btn_open_location_settings").assertIsDisplayed().performClick()
        assertTrue(appSettingsTapped)

        // 2) Permanently denied: App Settings CTA + re-check CTA appear
        appSettingsTapped = false
        permissionState = com.example.util.LocationPermissionState.DENIED_PERMANENTLY
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_open_location_settings").assertIsDisplayed().performClick()
        assertTrue(appSettingsTapped)
        composeTestRule.onNodeWithTag("btn_recheck_location_permission").assertIsDisplayed()

        // 3) Device location services disabled: Location Settings CTA appears
        permissionState = com.example.util.LocationPermissionState.SERVICES_DISABLED
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_open_device_location_settings").assertIsDisplayed().performClick()
        assertTrue(locationSettingsTapped)

        // 4) Non-blocking guarantee: manual country selection in CountryPickerDialog still works
        composeTestRule.onNodeWithText("🇫🇷  Frankrijk").performScrollTo().performClick()
        assertEquals("FR", selectedCountry)
        assertFalse(nlStrings.locationPermissionDeniedBody.isBlank())
    }

    @Test
    fun archiveRecordModalDisplaysPidUnreachableWarningRedirectAndRefresh() {
        val sampleRecord = com.example.data.model.ArchiveRecord(
            id = "rec_pid_test",
            title = "Resolutiën van de Staten-Generaal",
            institution = "Nationaal Archief",
            persistentUrl = "https://n2t.net/ark:/60537/bTest1",
            datePeriod = "1648-1672",
            collectionName = "1.01.02",
            description = "Testbeschrijving van een archiefstuk met een persistente identifier.",
            rightsStatement = "CC0 1.0",
            rightsUrl = "https://creativecommons.org/publicdomain/zero/1.0/",
            catalogType = "Nationaal Archief",
            pidIdentifier = "ark:/60537/bTest1"
        )
        var refreshCount = 0
        var reportState by mutableStateOf(
            com.example.domain.pid.PidHealthReport(
                rawIdentifier = "ark:/60537/bTest1",
                normalizedUrl = "https://n2t.net/ark:/60537/bTest1",
                scheme = com.example.domain.pid.PidScheme.ARK,
                status = com.example.domain.pid.PidVerificationStatus.UNREACHABLE,
                httpStatusCode = 404,
                failureReason = "HTTP 404"
            )
        )

        composeTestRule.setContent {
            ArchiefHubTheme {
                com.example.ui.detail.ArchiveRecordDetailModal(
                    record = sampleRecord,
                    isSaved = false,
                    languageCode = "nl",
                    pidHealthReport = reportState,
                    onRefreshPid = { refreshCount++ },
                    onToggleSave = {},
                    onOpenLink = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pid_health_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pid_status_row_UNREACHABLE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pid_unreachable_warning_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_refresh_pid_health").performClick()
        assertEquals(1, refreshCount)

        reportState = reportState.copy(
            status = com.example.domain.pid.PidVerificationStatus.REDIRECTED,
            httpStatusCode = 200,
            finalResolvedUrl = "https://www.nationaalarchief.nl/onderzoeken/archief/1.01.02",
            failureReason = null
        )
        composeTestRule.waitForIdle()
        val nlStrings = AppStrings.get("nl")
        composeTestRule.onNodeWithTag("pid_status_row_REDIRECTED").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pid_unreachable_warning_text").assertDoesNotExist()
        composeTestRule.onNodeWithText("${nlStrings.quality.pidRedirectTargetPrefix} https://www.nationaalarchief.nl/onderzoeken/archief/1.01.02", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun assistantBubbleDisplaysRefuseOrCiteWarningAndPortalRedirects() {
        val nlStrings = AppStrings.get("nl")
        val refusedMsg = com.example.data.model.AssistantMessage(
            id = "msg_refused",
            isUser = false,
            text = nlStrings.quality.assistantRefusalMessage,
            citations = emptyList(),
            isUncertain = true,
            redirectInstitutions = listOf(
                com.example.data.model.Citation(
                    title = "Nationaal Archief Kennisbank",
                    institution = "Nationaal Archief",
                    date = "Officieel portaal",
                    url = "https://www.nationaalarchief.nl/"
                )
            )
        )
        var openedUrl = ""

        composeTestRule.setContent {
            ArchiefHubTheme {
                com.example.ui.assistant.MessageBubble(
                    message = refusedMsg,
                    strings = nlStrings,
                    showRatingControls = false,
                    onRate = {},
                    onOpenUrl = { openedUrl = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("assistant_refusal_badge_msg_refused").assertIsDisplayed()
        composeTestRule.onNodeWithTag("assistant_redirect_header_msg_refused").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nationaal Archief Kennisbank").performClick()
        assertEquals("https://www.nationaalarchief.nl/", openedUrl)
    }

    @Test
    fun eventProgramModalProfessionalLogSavesAndDeletesNotesAlongsideCalendarAction() {
        val sampleEvent = EventItem(
            id = "ev_log_ui",
            title = "Symposium Informatiehuishouding",
            organizer = "KVAN",
            startTimestamp = 1793000000000L,
            endTimestamp = 1793010000000L,
            dateDisplay = "26 okt 2026",
            timeDisplay = "10:00 - 16:00",
            locationOrOnline = "Den Haag",
            isOnline = false,
            language = "nl",
            price = "Gratis",
            registrationDeadline = "2026-10-20",
            sourceUrl = "https://www.kvan.nl/",
            lastVerifiedDate = "Vandaag",
            category = "Congres"
        )
        var savedNotes = ""
        var savedTakeaways = ""
        var savedActions = ""

        composeTestRule.setContent {
            ArchiefHubTheme {
                EventProgramModal(
                    event = sampleEvent,
                    languageCode = "nl",
                    existingLog = null,
                    isCloudSynced = false,
                    onSaveLog = { n, t, a ->
                        savedNotes = n
                        savedTakeaways = t
                        savedActions = a
                    },
                    onClose = {},
                    onAddToCalendar = {},
                    onShare = {},
                    onOpenSource = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        val nlStrings = AppStrings.get("nl")
        composeTestRule.onNodeWithText(nlStrings.inAgendaAction).assertIsDisplayed()
        composeTestRule.onNodeWithTag("event_professional_log_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("event_log_notes_input").performScrollTo().performTextInput("Notitie over OAIS")
        composeTestRule.onNodeWithTag("event_log_takeaways_input").performScrollTo().performTextInput("MDTO toepassen")
        composeTestRule.onNodeWithTag("event_log_actions_input").performScrollTo().performTextInput("Team bijpraten")
        composeTestRule.onNodeWithTag("btn_save_event_log").performScrollTo().performClick()

        assertEquals("Notitie over OAIS", savedNotes)
        assertEquals("MDTO toepassen", savedTakeaways)
        assertEquals("Team bijpraten", savedActions)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h860dp-xhdpi")
    fun discoveryTabsAndEdgesAlignCleanlyOnStandardPhone() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel.createForTest(app)
        viewModel.setLanguage("nl")

        composeTestRule.setContent {
            ArchiefHubTheme {
                Box(modifier = Modifier.width(412.dp).height(860.dp)) {
                    DiscoveryScreen(
                        viewModel = viewModel,
                        onOpenNewsDetail = {},
                        onOpenDossierDetail = {}
                    )
                }
            }
        }
        val nlStrings = AppStrings.get("nl")
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText(nlStrings.tabNews).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // All 4 tabs (including Vacatures) must be completely visible inside 412dp without scrolling
        val tab0Bounds = composeTestRule.onNodeWithTag("discovery_tab_0").getUnclippedBoundsInRoot()
        val tab3Bounds = composeTestRule.onNodeWithTag("discovery_tab_3").getUnclippedBoundsInRoot()
        composeTestRule.onNodeWithTag("discovery_tab_3").assertIsDisplayed()
        assertTrue(
            "Fourth tab (Vacatures) must fit cleanly inside 412dp viewport without cutoff (t0=$tab0Bounds, t3=$tab3Bounds)",
            tab3Bounds.right <= 412.dp && (tab3Bounds.right - tab3Bounds.left) > 20.dp
        )

        // Search pill, filter pill, and news cards must align on the exact 20dp horizontal grid
        val searchBounds = composeTestRule.onNodeWithTag("discovery_search_input").getUnclippedBoundsInRoot()
        val filterBounds = composeTestRule.onNodeWithTag("btn_news_category_filter").getUnclippedBoundsInRoot()
        assertTrue("Left edge of tab row and search pill must align (tab0=${tab0Bounds.left}, search=${searchBounds.left})", kotlin.math.abs(tab0Bounds.left.value - searchBounds.left.value) <= 2f)
        assertTrue("Right edge of filter pill must align cleanly at 20dp margin (filter=${filterBounds.right})", filterBounds.right <= 394.dp && filterBounds.right >= 388.dp)

        val firstNews = viewModel.newsItems.value.firstOrNull()
        if (firstNews != null) {
            val cardBounds = composeTestRule.onNodeWithTag("news_card_${firstNews.id}").getUnclippedBoundsInRoot()
            assertTrue("News card left edge must match search pill left edge", kotlin.math.abs(cardBounds.left.value - searchBounds.left.value) <= 2f)
            assertTrue("News card right edge must match filter pill right edge", kotlin.math.abs(cardBounds.right.value - filterBounds.right.value) <= 2f)
        }
    }
}

