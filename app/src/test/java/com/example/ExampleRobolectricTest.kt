package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ui.ArchiefHubApp
import com.example.ui.agenda.AgendaScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.theme.ArchiefHubTheme
import com.example.ui.viewmodel.ArchiefViewModel
import org.junit.Assert.assertEquals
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

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ArchiefHub", appName)
    }

    @Test
    fun launchSpotlightIsShownSkippableAndHomePartnerDismissible() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel(app)

        composeTestRule.setContent {
            ArchiefHubTheme {
                ArchiefHubApp(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Launch spotlight should appear initially with skip button
        composeTestRule.onNodeWithTag("gelders_archief_launch_ad").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_skip_ad_splash").performClick()
        composeTestRule.waitForIdle()

        // Spotlight dismissed, Home screen and Gelders Archief partner card visible
        composeTestRule.onNodeWithTag("gelders_archief_launch_ad").assertDoesNotExist()
        composeTestRule.onNodeWithTag("home_search_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_gelders_archief_ad_card").assertIsDisplayed()

        // Dismiss partner card on Home
        composeTestRule.onNodeWithTag("home_screen_lazy_column")
            .performScrollToNode(hasTestTag("btn_dismiss_home_partner"))
        composeTestRule.onNodeWithTag("btn_dismiss_home_partner").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_gelders_archief_ad_card").assertDoesNotExist()
    }

    @Test
    fun agendaWeeklyAndMonthlyViewsAreMutuallyExclusive() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel(app)

        composeTestRule.setContent {
            ArchiefHubTheme {
                AgendaScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        // Weekly mode active initially: weekly ribbon shown, month grid absent
        composeTestRule.onNodeWithTag("agenda_week_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertDoesNotExist()

        // Toggle to Monthly mode: month grid shown, weekly ribbon completely removed
        composeTestRule.onNodeWithTag("btn_toggle_calendar_expand").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agenda_week_row").assertDoesNotExist()

        // Toggle back to Weekly mode
        composeTestRule.onNodeWithTag("btn_toggle_calendar_expand").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("agenda_week_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("agenda_month_grid").assertDoesNotExist()
    }

    @Test
    fun profileBugReportDialogOpensAndSubmitsFeedback() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = ArchiefViewModel(app)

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
}
