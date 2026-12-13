package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.example.data.local.ArchiefDatabase
import com.example.data.rag.LocalRagEngine
import com.example.data.remote.oai.OaiPmhClient
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.ArchiefRepository
import com.example.domain.pid.VerifyPidHealthUseCase
import com.google.firebase.FirebaseApp
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi", application = HiltTestApplication::class)
class ArchiefHiltComposeTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Inject
    lateinit var database: ArchiefDatabase

    @Inject
    lateinit var repository: ArchiefRepository

    @Inject
    lateinit var assistantRepository: AiAssistantRepository

    @Inject
    lateinit var oaiPmhClient: OaiPmhClient

    @Inject
    lateinit var pidHealthUseCase: VerifyPidHealthUseCase

    @Inject
    lateinit var localRagEngine: LocalRagEngine

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(context, Configuration.Builder().build())
        }
        hiltRule.inject()
    }

    @Test
    fun hiltGraphProvidesProductionSingletonsAndMainActivityDisplaysCoreFlows() {
        assertNotNull(database)
        assertNotNull(repository)
        assertNotNull(assistantRepository)
        assertNotNull(oaiPmhClient)
        assertNotNull(pidHealthUseCase)
        assertNotNull(localRagEngine)

        // 1) Home screen renders via Hilt-injected MainActivity + ArchiefViewModel
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_search_card").assertIsDisplayed()

        // 2) Navigate to Discover -> Catalogs tab -> OAI Harvester & Record Detail PID Card
        composeTestRule.onNodeWithTag("tab_discover").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("discovery_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("discovery_tab_row").performScrollToIndex(2)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("discovery_tab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("oai_harvester_card").assertIsDisplayed()

        // Scroll catalogs list to Nationaal Archief record card, open modal, verify PID health card
        composeTestRule.onNodeWithTag("discovery_catalogs_list")
            .performScrollToNode(hasTestTag("archive_record_rec_na_1"))
        composeTestRule.onNodeWithTag("archive_record_rec_na_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pid_health_card").assertExists()

        // Close modal via system back / press back on activity
        composeTestRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        // 3) Navigate to Agenda and verify calendar view toggles work
        composeTestRule.onNodeWithTag("tab_agenda").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agenda_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agenda_week_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_toggle_calendar_expand").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertIsDisplayed()

        // 4) Open Assistant via TopBar icon button (no overlapping FAB) and confirm input field accepts text
        composeTestRule.onNodeWithTag("tab_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fab_home_assistant").assertDoesNotExist()
        composeTestRule.onNodeWithTag("top_bar_assistant_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("assistant_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("assistant_welcome_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("assistant_input_text").performTextInput("Wat is OAIS ISO 14721?")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_send_assistant_query").assertIsDisplayed()
    }

    @Test
    fun focusModeAndQuietHoursControlsWorkAcrossHomeAndProfile() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_toggle_focus_mode").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("home_focus_topics_panel").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_focus_topics_panel").assertIsDisplayed()

        composeTestRule.onNodeWithTag("focus_topic_chip_0").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("btn_clear_focus_topics").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("btn_clear_focus_topics").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("btn_clear_focus_topics").fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.onNodeWithTag("btn_clear_focus_topics").assertDoesNotExist()

        composeTestRule.onNodeWithTag("tab_profile").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("switch_quiet_hours"))
        composeTestRule.onNodeWithTag("switch_quiet_hours").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("switch_profile_focus_mode"))
        composeTestRule.onNodeWithTag("switch_profile_focus_mode").assertIsDisplayed()
    }
}
