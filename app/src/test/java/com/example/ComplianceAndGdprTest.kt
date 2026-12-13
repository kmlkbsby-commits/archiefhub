package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ArchiefDatabase
import com.example.data.local.BlockedUserEntity
import com.example.data.local.ContentReportEntity
import com.example.data.local.CustomOaiEndpointEntity
import com.example.data.local.EventLogEntity
import com.example.data.local.ForumReplyEntity
import com.example.data.local.ForumTopicEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RecentlyViewedEntity
import com.example.data.local.SavedItemEntity
import com.example.data.model.ForumTopic
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.ArchiefRepository
import com.example.data.repository.FirestoreRepository
import com.example.domain.compliance.AccountDeletionUiState
import com.example.domain.compliance.DeleteUserAccountUseCase
import com.example.domain.compliance.ExportAssistantInteraction
import com.example.domain.compliance.ExportBlockedUser
import com.example.domain.compliance.ExportEventLog
import com.example.domain.compliance.ExportFormat
import com.example.domain.compliance.ExportForumReply
import com.example.domain.compliance.ExportForumTopic
import com.example.domain.compliance.ExportProfileMetadata
import com.example.domain.compliance.ExportRecentlyViewedItem
import com.example.domain.compliance.ExportSavedItem
import com.example.domain.compliance.ExportSubmittedReport
import com.example.domain.compliance.ExportUserDataUseCase
import com.example.domain.compliance.GdprExportUiState
import com.example.domain.compliance.TermsAcceptanceRecord
import com.example.domain.compliance.TermsOfServicePolicy
import com.example.domain.compliance.UserDataExportBundle
import com.example.domain.compliance.UserDataExportSerializer
import com.example.ui.community.TopicDetailModal
import com.example.ui.components.BlockedUsersDialog
import com.example.ui.components.GdprExportDialog
import com.example.ui.components.PermanentDeleteAccountDialog
import com.example.ui.components.UgcTermsAcceptanceDialog
import com.example.ui.profile.ProfileScreen
import com.example.ui.theme.ArchiefHubTheme
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComplianceAndGdprTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        app = context as Application
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun serializerProducesValidJsonAndFormulaSafeCsvWithoutLeakingSecrets() {
        val bundle = UserDataExportBundle(
            exportedAtEpochMillis = 1775000000000L,
            profile = ExportProfileMetadata(
                uid = "uid_user_1",
                displayName = "M. van Dijk",
                email = "m.vandijk@archief.nl",
                institution = "Nationaal Archief",
                role = "MEMBER",
                isSignedIn = true,
                selectedCountryCode = "NL",
                selectedLanguageCode = "nl",
                themeMode = "SYSTEM",
                quietHoursEnabled = true,
                termsAccepted = true,
                acceptedTermsVersion = TermsOfServicePolicy.CURRENT_VERSION,
                acceptedTermsAtIso = "2026-04-01T10:00:00Z"
            ),
            savedItems = listOf(
                ExportSavedItem(
                    id = "saved_1",
                    itemType = "NEWS",
                    title = "Archiefwet \"Nieuw\"",
                    summary = "Samenvatting",
                    sourceName = "KVAN",
                    sourceUrl = "https://www.kvan.nl/",
                    dateDisplay = "2026-04-01",
                    category = "Wetgeving & Beleid",
                    country = "NL",
                    rights = "CC BY 4.0",
                    savedAtIso = "2026-04-01T10:05:00Z"
                )
            ),
            eventLogs = listOf(
                ExportEventLog(
                    eventId = "ev_1",
                    eventTitle = "OAIS Congres",
                    organizer = "KVAN",
                    eventDateIso = "2026-04-10T09:00:00Z",
                    notes = "=SUM(A1:A5) gevaarlijke formule",
                    keyTakeaways = "+cmd|' /C calc'!A0",
                    actionItems = "-1+1",
                    updatedAtIso = "2026-04-01T12:00:00Z"
                )
            ),
            forumTopics = listOf(
                ExportForumTopic(
                    id = "topic_1",
                    channelId = "nl",
                    title = "MDTO implementatie",
                    content = "Hoe valideren jullie SIPs?",
                    status = "ACTIVE",
                    repliesCount = 1,
                    likesCount = 2,
                    createdAtIso = "2026-04-01T11:00:00Z"
                )
            ),
            forumReplies = listOf(
                ExportForumReply(
                    id = "reply_1",
                    topicId = "topic_1",
                    content = "@SUM(1,2) reactie",
                    status = "ACTIVE",
                    createdAtIso = "2026-04-01T11:15:00Z"
                )
            ),
            recentlyViewed = listOf(
                ExportRecentlyViewedItem(
                    id = "rec_1",
                    itemType = "RECORD",
                    title = "Inventaris 1.01",
                    sourceName = "Nationaal Archief",
                    viewedAtIso = "2026-04-01T09:00:00Z"
                )
            ),
            assistantHistory = listOf(
                ExportAssistantInteraction(
                    id = "msg_1",
                    isUser = true,
                    text = "Wat is ISO 14721?",
                    rating = "POSITIVE",
                    createdAtIso = "2026-04-01T08:00:00Z"
                )
            ),
            blockedUsers = listOf(
                ExportBlockedUser(
                    userId = "blocked_u2",
                    userName = "Spam Account",
                    blockedAtIso = "2026-04-01T07:00:00Z"
                )
            ),
            submittedReports = listOf(
                ExportSubmittedReport(
                    id = "rep_1",
                    targetId = "bad_post",
                    contentType = "FORUM_REPLY",
                    reason = "Spam",
                    status = "PENDING",
                    createdAtIso = "2026-04-01T07:30:00Z"
                )
            )
        )

        val jsonText = UserDataExportSerializer.serializeToJson(bundle)
        val parsed = JSONObject(jsonText)
        assertEquals("1.0", parsed.getString("schemaVersion"))
        assertEquals("GDPR / AVG Art. 20 Data Portability", parsed.getString("legalBasis"))
        val profileJson = parsed.getJSONObject("profile")
        assertEquals("uid_user_1", profileJson.getString("uid"))
        assertEquals(TermsOfServicePolicy.CURRENT_VERSION, profileJson.getString("acceptedTermsVersion"))
        assertEquals(1, parsed.getJSONArray("savedItems").length())
        assertEquals(1, parsed.getJSONArray("professionalEventLogs").length())
        assertEquals(1, parsed.getJSONArray("forumTopics").length())
        assertEquals(1, parsed.getJSONArray("forumReplies").length())
        assertFalse(jsonText.contains("apiKey", ignoreCase = true))
        assertFalse(jsonText.contains("keystore", ignoreCase = true))

        val csvText = UserDataExportSerializer.serializeToCsv(bundle)
        assertTrue(csvText.startsWith("\uFEFFsection,record_id,title_or_key,category_or_channel"))
        assertTrue("Formula starting with = must be neutralized", csvText.contains("'=SUM(A1:A5)"))
        assertTrue("Formula starting with + must be neutralized", csvText.contains("'+cmd"))
        assertTrue("Formula starting with - must be neutralized", csvText.contains("'-1+1"))
        assertTrue("Formula starting with @ must be neutralized", csvText.contains("'@SUM(1,2)"))
        assertTrue("Embedded double quotes must be escaped per RFC-4180", csvText.contains("\"Archiefwet \"\"Nieuw\"\"\""))
    }

    @Test
    fun termsAcceptanceRecordEnforcesCurrentVersionAndNonZeroTimestamp() {
        val valid = TermsAcceptanceRecord(
            accepted = true,
            acceptedVersion = TermsOfServicePolicy.CURRENT_VERSION,
            acceptedAtEpochMillis = 1775000000000L
        )
        assertTrue(valid.isCurrentVersionAccepted)

        val legacyWithoutVersion = TermsAcceptanceRecord(
            accepted = true,
            acceptedVersion = null,
            acceptedAtEpochMillis = 1775000000000L
        )
        assertFalse(legacyWithoutVersion.isCurrentVersionAccepted)

        val staleVersion = TermsAcceptanceRecord(
            accepted = true,
            acceptedVersion = "2025.0",
            acceptedAtEpochMillis = 1775000000000L
        )
        assertFalse(staleVersion.isCurrentVersionAccepted)

        val missingTimestamp = TermsAcceptanceRecord(
            accepted = true,
            acceptedVersion = TermsOfServicePolicy.CURRENT_VERSION,
            acceptedAtEpochMillis = null
        )
        assertFalse(missingTimestamp.isCurrentVersionAccepted)
    }

    @Test
    fun exportAndDeleteUseCasesCollectRealLocalDataAndPerformFullWipe() = runBlocking {
        val db = ArchiefDatabase.getDatabase(app)
        val firestore = FirestoreRepository(app)
        val repo = ArchiefRepository(db, firestore)
        val assistantRepo = AiAssistantRepository(db)
        val prefs = PreferencesManager(app)

        // Start clean
        prefs.clearAllData()
        repo.clearAllLocalUserAndCachedData(null)
        assistantRepo.clearHistory()

        val exportUseCase = ExportUserDataUseCase(repo, assistantRepo, firestore, prefs)
        val deleteUseCase = DeleteUserAccountUseCase(
            repository = repo,
            assistantRepository = assistantRepo,
            firestoreRepository = firestore,
            preferencesManager = prefs,
            googleAuthUiClient = com.example.data.auth.GoogleAuthUiClient(app)
        )

        // 1) Empty before any personal data or terms consent
        val initialEmpty = exportUseCase.execute(ExportFormat.JSON, "Geen gegevens")
        assertTrue(initialEmpty is GdprExportUiState.Empty)

        // 2) Seed local user data across PreferencesManager & Room DAOs
        prefs.setCommunityRulesAccepted(
            accepted = true,
            version = TermsOfServicePolicy.CURRENT_VERSION,
            acceptedAtEpochMillis = 1775000000000L
        )
        db.savedItemDao().saveItem(
            SavedItemEntity(
                id = "gdpr_saved_1",
                itemType = "NEWS",
                title = "Archiefbeleid 2026",
                summary = "Samenvatting",
                content = "Inhoud",
                sourceName = "Nationaal Archief",
                sourceUrl = "https://www.nationaalarchief.nl/",
                dateDisplay = "2026-04-01",
                category = "Wetgeving & Beleid",
                country = "NL",
                rights = "CC0",
                savedTimestamp = 1775000000000L
            )
        )
        db.recentlyViewedDao().insertOrUpdate(
            RecentlyViewedEntity(
                id = "gdpr_recent_1",
                itemType = "DOSSIER",
                title = "OAIS Dossier",
                sourceName = "DPC",
                viewedTimestamp = 1775000000000L
            )
        )
        db.eventLogDao().upsertLog(
            EventLogEntity(
                eventId = "gdpr_ev_1",
                eventTitle = "Archiefdag",
                organizer = "KVAN",
                eventDateEpochMillis = 1775100000000L,
                notes = "Belangrijke presentatie",
                keyTakeaways = "MDTO verplicht",
                actionItems = "Collega informeren",
                updatedAtEpochMillis = 1775000100000L
            )
        )
        assistantRepo.saveUserMessage("Leg MDTO uit")
        db.moderationDao().blockUser(BlockedUserEntity(userId = "bad_actor_1", userName = "Troll", blockedTimestamp = 1775000000000L))
        db.moderationDao().insertReport(
            ContentReportEntity(
                id = "local_rep_1",
                targetContentId = "topic_x",
                targetContentType = "FORUM_REPLY",
                reason = "Spam",
                details = "Ongewenste reclame",
                reportedTimestamp = 1775000000000L
            )
        )
        db.oaiEndpointDao().insertEndpoint(
            CustomOaiEndpointEntity(
                id = "custom_oai_1",
                name = "Eigen OAI",
                baseUrl = "https://example.org/oai",
                defaultMetadataPrefix = "oai_dc"
            )
        )
        db.forumDao().insertTopic(
            ForumTopicEntity(
                id = "local_topic_1",
                channelId = "nl",
                title = "Lokale vraag",
                content = "Vraagtekst",
                authorId = "local_author",
                authorName = "Tester",
                authorInstitution = "Archief",
                timestamp = "2026-04-01",
                createdAtEpoch = 1775000000000L
            )
        )
        db.forumDao().insertReply(
            ForumReplyEntity(
                id = "local_reply_1",
                topicId = "local_topic_1",
                content = "Antwoordtekst",
                authorId = "local_author",
                authorName = "Tester",
                authorInstitution = "Archief",
                timestamp = "2026-04-01",
                createdAtEpoch = 1775000050000L
            )
        )

        // 3) Export JSON & CSV
        val jsonResult = exportUseCase.execute(ExportFormat.JSON, "Geen gegevens")
        assertTrue(jsonResult is GdprExportUiState.Success)
        val jsonSuccess = jsonResult as GdprExportUiState.Success
        assertTrue(jsonSuccess.fileName.endsWith(".json"))
        assertEquals(1, jsonSuccess.bundle.savedItems.size)
        assertEquals(1, jsonSuccess.bundle.eventLogs.size)
        assertEquals(1, jsonSuccess.bundle.recentlyViewed.size)
        assertEquals(1, jsonSuccess.bundle.assistantHistory.size)
        assertEquals(1, jsonSuccess.bundle.blockedUsers.size)
        assertEquals(1, jsonSuccess.bundle.submittedReports.size)
        assertTrue(jsonSuccess.serializedContent.contains("Archiefbeleid 2026"))

        val csvResult = exportUseCase.execute(ExportFormat.CSV, "Geen gegevens")
        assertTrue(csvResult is GdprExportUiState.Success)
        val csvSuccess = csvResult as GdprExportUiState.Success
        assertTrue(csvSuccess.fileName.endsWith(".csv"))
        assertTrue(csvSuccess.serializedContent.contains("Archiefbeleid 2026"))

        // 4) Execute Art. 17 permanent deletion and confirm ALL Room tables & DataStore are wiped
        val deleteOutcome = deleteUseCase.execute("Reauth", "Error")
        assertEquals(AccountDeletionUiState.Success, deleteOutcome)

        val prefsAfter = prefs.userPreferencesFlow.first()
        assertFalse(prefsAfter.communityRulesAccepted)
        assertFalse(prefsAfter.hasAcceptedCurrentTerms)
        assertNull(prefsAfter.acceptedTermsVersion)
        assertNull(prefsAfter.acceptedTermsAtEpochMillis)

        assertTrue(db.savedItemDao().getAllSavedItemsOnce().isEmpty())
        assertTrue(db.recentlyViewedDao().getAllRecentItemsOnce().isEmpty())
        assertTrue(db.eventLogDao().getAllLogsOnce().isEmpty())
        assertTrue(db.assistantDao().getAllMessagesOnce().isEmpty())
        assertTrue(db.moderationDao().getAllBlockedUsersOnce().isEmpty())
        assertTrue(db.moderationDao().getAllReportsOnce().isEmpty())
        assertTrue(db.oaiEndpointDao().getAllEndpoints().first().isEmpty())
        assertTrue(db.forumDao().getTopicsByAuthorOnce("local_author").isEmpty())
        assertTrue(db.forumDao().getRepliesByAuthorOnce("local_author").isEmpty())

        val postDeleteExport = exportUseCase.execute(ExportFormat.JSON, "Geen gegevens")
        assertTrue(postDeleteExport is GdprExportUiState.Empty)
    }

    @Test
    fun complianceDialogsVerifyUgcTermsGdprExportDeletionGuardAndUnblockFlow() {
        val nlStrings = AppStrings.get("nl")
        var termsConfirmed = false
        var unblockedId = ""
        var generatedFormat: ExportFormat? = null
        var saveClicked = false
        var shareClicked = false
        var deleteConfirmed = false
        var reauthClicked = false

        val exportBundle = UserDataExportBundle(
            profile = ExportProfileMetadata(
                uid = null,
                displayName = null,
                email = null,
                institution = null,
                role = null,
                isSignedIn = false,
                selectedCountryCode = "NL",
                selectedLanguageCode = "nl",
                themeMode = "SYSTEM",
                quietHoursEnabled = false,
                termsAccepted = true,
                acceptedTermsVersion = TermsOfServicePolicy.CURRENT_VERSION,
                acceptedTermsAtIso = "2026-04-01T10:00:00Z"
            )
        )
        val stepState = androidx.compose.runtime.mutableIntStateOf(0)
        val exportState = androidx.compose.runtime.mutableStateOf<GdprExportUiState>(GdprExportUiState.Idle)
        val deleteState = androidx.compose.runtime.mutableStateOf<AccountDeletionUiState>(AccountDeletionUiState.Idle)

        composeTestRule.setContent {
            ArchiefHubTheme {
                when (stepState.intValue) {
                    0 -> UgcTermsAcceptanceDialog(
                        strings = nlStrings,
                        isCurrentVersionAccepted = false,
                        acceptedAtEpochMillis = null,
                        onConfirm = { termsConfirmed = true },
                        onDismiss = {}
                    )
                    1 -> BlockedUsersDialog(
                        strings = nlStrings,
                        blockedUsers = listOf(
                            BlockedUserEntity(userId = "u_block_9", userName = "Overlast Gebruiker", blockedTimestamp = 1775000000000L)
                        ),
                        onUnblock = { unblockedId = it },
                        onDismiss = {}
                    )
                    2 -> GdprExportDialog(
                        strings = nlStrings,
                        exportState = exportState.value,
                        onGenerate = { generatedFormat = it },
                        onSaveToDevice = { saveClicked = true },
                        onShareFile = { shareClicked = true },
                        onDismiss = {}
                    )
                    3 -> PermanentDeleteAccountDialog(
                        strings = nlStrings,
                        deletionState = deleteState.value,
                        onConfirmDelete = { deleteConfirmed = true },
                        onReauthenticate = { reauthClicked = true },
                        onDeletionCompleted = {},
                        onDismiss = {}
                    )
                }
            }
        }

        // Step 0: UgcTermsAcceptanceDialog
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ugc_terms_dialog").assertIsDisplayed()
        composeTestRule.onAllNodesWithText(TermsOfServicePolicy.CURRENT_VERSION, substring = true)
            .onFirst()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_accept_rules").performClick()
        assertTrue(termsConfirmed)

        // Step 1: BlockedUsersDialog unblock
        stepState.intValue = 1
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("blocked_users_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_unblock_user_u_block_9").performClick()
        assertEquals("u_block_9", unblockedId)

        // Step 2: GdprExportDialog (CSV selection + Ready Save/Share)
        stepState.intValue = 2
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gdpr_export_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("radio_export_format_csv").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_generate_gdpr_export").performScrollTo().performClick()
        assertEquals(ExportFormat.CSV, generatedFormat)

        exportState.value = GdprExportUiState.Success(
            format = ExportFormat.CSV,
            fileName = "archiefhub_gdpr_export_test.csv",
            serializedContent = "record_type,id\nprofile,test",
            bundle = exportBundle
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gdpr_export_ready_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_gdpr_save_device").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_gdpr_share_file").performScrollTo().performClick()
        assertTrue(saveClicked)
        assertTrue(shareClicked)

        // Step 3: PermanentDeleteAccountDialog checkbox guard + re-auth UI
        stepState.intValue = 3
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("delete_account_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_confirm_permanent_delete").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("cb_confirm_permanent_delete").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_confirm_permanent_delete").assertIsEnabled().performClick()
        assertTrue(deleteConfirmed)

        deleteState.value = AccountDeletionUiState.RequiresReauth(nlStrings.compliance.deleteReauthBody)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("delete_reauth_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_reauth_delete_google").performScrollTo().performClick()
        assertTrue(reauthClicked)
    }

    @Test
    fun profileScreenShowsComplianceControlsAndTopicModalShowsReportMenu() {
        val viewModel = ArchiefViewModel.createForTest(app)
        val nlStrings = AppStrings.get("nl")
        val showTopicModal = androidx.compose.runtime.mutableStateOf(false)

        composeTestRule.setContent {
            ArchiefHubTheme {
                if (!showTopicModal.value) {
                    ProfileScreen(
                        viewModel = viewModel,
                        onOpenCountryPicker = {}
                    )
                } else {
                    TopicDetailModal(
                        topic = ForumTopic(
                            id = "t_modal_test",
                            channelId = "nl",
                            title = "Testonderwerp",
                            content = "Inhoud voor moderatietest",
                            authorId = "author_99",
                            authorName = "Auteur",
                            authorInstitution = "KVAN",
                            timestamp = "2026-04-01"
                        ),
                        viewModel = viewModel,
                        strings = nlStrings,
                        onClose = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("btn_profile_terms_status"))
        composeTestRule.onNodeWithTag("btn_profile_terms_status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("btn_manage_blocked_users"))
        composeTestRule.onNodeWithTag("btn_manage_blocked_users").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("btn_avg_export"))
        composeTestRule.onNodeWithTag("btn_avg_export").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("btn_profile_delete_account"))
        composeTestRule.onNodeWithTag("btn_profile_delete_account").assertIsDisplayed()

        // Verify TopicDetailModal exposes topic report/block menu
        showTopicModal.value = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_topic_modal_options").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_modal_report_topic").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("modal_report_dialog").assertIsDisplayed()
    }
}
