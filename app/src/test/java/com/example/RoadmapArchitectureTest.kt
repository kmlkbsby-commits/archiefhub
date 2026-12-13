package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.education.DefaultEducationRepository
import com.example.data.education.DefaultInstitutionalAccountRepository
import com.example.data.local.ArchiefDatabase
import com.example.data.local.PreferencesManager
import com.example.data.map.DefaultArchiveMapRepository
import com.example.data.media.DefaultMediaArchiveRepository
import com.example.data.media.UnconfiguredAsrTranscriptionService
import com.example.data.media.UnconfiguredHtrTranscriptionService
import com.example.data.repository.ArchiefRepository
import com.example.data.repository.FirestoreRepository
import com.example.domain.education.ArchivalTopicDomain
import com.example.domain.education.CaseStudy
import com.example.domain.education.DifficultyLevel
import com.example.domain.education.EducationUiState
import com.example.domain.education.EvaluateInstitutionalPermissionUseCase
import com.example.domain.education.InstitutionalAccessQuota
import com.example.domain.education.InstitutionalAction
import com.example.domain.education.InstitutionalContext
import com.example.domain.education.InstitutionalContextUiState
import com.example.domain.education.InstitutionalProfile
import com.example.domain.education.InstitutionalRole
import com.example.domain.education.InstitutionalTier
import com.example.domain.education.QuizOption
import com.example.domain.education.QuizQuestion
import com.example.domain.map.ArchiveMapFilter
import com.example.domain.map.ArchiveMapUiState
import com.example.domain.map.GeoCoordinate
import com.example.domain.map.ObserveArchiveMapUseCase
import com.example.domain.media.ArchivalMediaAsset
import com.example.domain.media.ArchivalMediaType
import com.example.domain.media.MediaArchiveUiState
import com.example.domain.media.MediaPlaybackState
import com.example.domain.media.MediaPlaybackStatus
import com.example.domain.media.ObserveMediaArchiveUseCase
import com.example.domain.media.RequestTranscriptionUseCase
import com.example.domain.media.TranscriptSegment
import com.example.domain.media.TranscriptionJob
import com.example.domain.media.TranscriptionJobStatus
import com.example.domain.media.TranscriptionModality
import com.example.ui.roadmap.education.EducationAndInstitutionDialog
import com.example.ui.roadmap.map.ArchiveMapDialog
import com.example.ui.roadmap.media.ArchivalMediaWorkspaceDialog
import com.example.ui.theme.ArchiefHubTheme
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class RoadmapArchitectureTest {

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
    fun mediaTranscriptionUseCaseValidatesUriAndHandlesUnconfiguredEngineHonestly() = runBlocking {
        val repo = DefaultMediaArchiveRepository(
            asrService = UnconfiguredAsrTranscriptionService(),
            htrService = UnconfiguredHtrTranscriptionService()
        )
        val requestUseCase = RequestTranscriptionUseCase(repo)
        val observeUseCase = ObserveMediaArchiveUseCase(repo)

        // Initially empty
        val emptyState = observeUseCase().first()
        assertTrue(emptyState is MediaArchiveUiState.Empty)

        // Unsafe URI rejected
        val unsafeAsset = ArchivalMediaAsset(
            id = "a_bad",
            recordId = "rec_1",
            title = "Unsafe",
            institution = "Test",
            mediaType = ArchivalMediaType.AUDIO,
            sourceUri = "http://insecure.example/audio.mp3",
            mimeType = "audio/mpeg",
            rightsStatement = "CC0"
        )
        assertTrue(requestUseCase(unsafeAsset, "nl").isFailure)

        // Valid HTTPS audio asset routes to ASR and reports PROVIDER_NOT_CONFIGURED instead of fabricating text
        val validAudio = ArchivalMediaAsset(
            id = "a_1",
            recordId = "rec_na_1",
            title = "Oral History Interview",
            institution = "Nationaal Archief",
            mediaType = ArchivalMediaType.AUDIO,
            sourceUri = "https://www.nationaalarchief.nl/audio/sample.mp3",
            mimeType = "audio/mpeg",
            durationMs = 120_000L,
            rightsStatement = "CC BY 4.0"
        )
        assertTrue(repo.registerAsset(validAudio).isSuccess)
        val jobResult = requestUseCase(validAudio, "nl")
        assertTrue(jobResult.isSuccess)
        val job = jobResult.getOrThrow()
        assertEquals(TranscriptionModality.ASR, job.modality)
        assertTrue(job.status is TranscriptionJobStatus.Failed)
        assertEquals("PROVIDER_NOT_CONFIGURED", (job.status as TranscriptionJobStatus.Failed).errorCode)

        val successState = observeUseCase(recordId = "rec_na_1").first()
        assertTrue(successState is MediaArchiveUiState.Success)
    }

    @Test
    fun institutionalPermissionsAndEducationProgressTrackRealStateWithoutFakeData() = runBlocking {
        val prefs = PreferencesManager(app)
        prefs.clearAllData()
        val instRepo = DefaultInstitutionalAccountRepository(prefs)
        val permUseCase = EvaluateInstitutionalPermissionUseCase()

        // Default is Unaffiliated
        assertTrue(instRepo.observeInstitutionalContext().first() is InstitutionalContextUiState.Unaffiliated)

        val profile = InstitutionalProfile(
            organizationId = "org_na",
            organizationName = "Nationaal Archief",
            domain = "nationaalarchief.nl",
            tier = InstitutionalTier.NATIONAL,
            quota = InstitutionalAccessQuota(
                maxSeats = 50,
                maxOaiEndpoints = 20,
                htrMonthlyPagesLimit = 1000,
                asrMonthlyMinutesLimit = 300,
                sharedWorkspacesEnabled = true
            ),
            verified = true
        )
        instRepo.linkVerifiedOrganization(profile, InstitutionalRole.STUDENT_INTERN)
        val activeState = instRepo.observeInstitutionalContext().first() as InstitutionalContextUiState.Active
        assertFalse(permUseCase.isAllowed(activeState.context, InstitutionalAction.MANAGE_WORKSPACES))
        assertTrue(permUseCase.isAllowed(activeState.context, InstitutionalAction.SUBMIT_TRANSCRIPTION_JOB))

        // Education repository starts empty (no dummy case studies/quizzes)
        val eduRepo = DefaultEducationRepository()
        assertTrue(eduRepo.observeCaseStudies().first().isEmpty())

        // Register a test curriculum module and verify quiz scoring + progress tracking
        val study = CaseStudy(
            id = "cs_oais_1",
            title = "OAIS SIP Validation",
            domain = ArchivalTopicDomain.OAIS,
            difficulty = DifficultyLevel.INTERMEDIATE,
            standardReference = "ISO 14721",
            scenarioDescription = "Validate ingest package checksums.",
            sourceInstitution = "Nationaal Archief",
            sourceUrl = "https://www.nationaalarchief.nl",
            estimatedMinutes = 10
        )
        val q1 = QuizQuestion(
            id = "q1",
            caseStudyId = "cs_oais_1",
            prompt = "Which OAIS entity accepts SIPs from Producers?",
            options = listOf(
                QuizOption("opt_a", "Ingest"),
                QuizOption("opt_b", "Dissemination")
            ),
            correctOptionId = "opt_a",
            standardCitation = "ISO 14721 §4.1.1",
            explanation = "Ingest receives SIPs and prepares AIPs."
        )
        eduRepo.registerCurriculumModule(study, listOf(q1))
        val session = eduRepo.startQuizSession("cs_oais_1").getOrThrow()
        val completed = eduRepo.submitQuizAnswer(session.sessionId, "q1", "opt_a").getOrThrow()
        assertTrue(completed.isCompleted)
        assertEquals(100, completed.scorePercent)

        val progress = eduRepo.observeProgress().first()
        assertTrue("cs_oais_1" in progress.completedCaseStudyIds)
        assertTrue(ArchivalTopicDomain.OAIS in progress.masteredDomains)
    }

    @Test
    fun archiveMapComputesRealHaversineDistancesAndFiltersInstitutions() = runBlocking {
        val db = ArchiefDatabase.getDatabase(app)
        val firestore = FirestoreRepository(app)
        val archiefRepo = ArchiefRepository(db, firestore)
        val mapRepo = DefaultArchiveMapRepository(archiefRepo, db.cachedOaiRecordDao())
        val observeMap = ObserveArchiveMapUseCase(mapRepo)

        // Real WGS84 distance between Den Haag and Amsterdam is ~52 km
        val denHaag = GeoCoordinate(52.0810, 4.3264)
        val amsterdam = GeoCoordinate(52.3647, 4.8926)
        val distKm = denHaag.distanceKmTo(amsterdam)
        assertTrue("Expected ~50-55km, got $distKm", distKm in 45.0..60.0)

        // Proximity sorting from Arnhem should put Gelders Archief first
        val arnhem = GeoCoordinate(51.9765, 5.9154)
        val state = observeMap(
            filter = ArchiveMapFilter(sortByProximity = true),
            selectedOrganizationId = null,
            userCoordinate = arnhem,
            locationPermissionGranted = true
        ).first() as ArchiveMapUiState.Success

        assertEquals(9, state.pins.size)
        assertEquals("inst_gelders", state.pins.first().organization.id)

        // OAI-PMH filter limits results to institutions supporting OAI-PMH
        val oaiOnly = observeMap(
            filter = ArchiveMapFilter(oaiSupportedOnly = true),
            selectedOrganizationId = null,
            userCoordinate = null,
            locationPermissionGranted = false
        ).first() as ArchiveMapUiState.Success
        assertTrue(oaiOnly.pins.all { it.organization.apiPidSupport.contains("OAI-PMH", ignoreCase = true) })
        assertTrue(oaiOnly.pins.size in 4..8)
    }

    @Test
    fun roadmapDialogsRenderStatesAndSynchronizeInteractions() {
        var seekedToMs = -1L
        val audioAsset = ArchivalMediaAsset(
            id = "aud_1",
            recordId = "rec_1",
            title = "Interview 1998",
            institution = "Gelders Archief",
            mediaType = ArchivalMediaType.AUDIO,
            sourceUri = "https://www.geldersarchief.nl/audio/1998.mp3",
            mimeType = "audio/mpeg",
            durationMs = 60_000L,
            rightsStatement = "CC BY 4.0"
        )
        val completedJob = TranscriptionJob(
            jobId = "j_1",
            mediaAssetId = "aud_1",
            modality = TranscriptionModality.ASR,
            languageCode = "nl",
            status = TranscriptionJobStatus.Completed(
                engineName = "TestASR",
                completedAtEpochMillis = 1775000000000L,
                averageConfidence = 0.94f
            ),
            segments = listOf(
                TranscriptSegment(
                    id = "seg_1",
                    startMs = 15_000L,
                    endMs = 22_000L,
                    text = "Welkom bij het Gelders Archief.",
                    speakerLabel = "Archivaris"
                )
            )
        )

        val mediaUiState = mutableStateOf<MediaArchiveUiState>(
            MediaArchiveUiState.Success(
                assets = listOf(audioAsset),
                selectedAsset = audioAsset,
                transcriptionJobs = mapOf("aud_1" to completedJob)
            )
        )

        val db = ArchiefDatabase.getDatabase(app)
        val mapRepo = DefaultArchiveMapRepository(
            ArchiefRepository(db, FirestoreRepository(app)),
            db.cachedOaiRecordDao()
        )
        val initialMap = runBlocking {
            ObserveArchiveMapUseCase(mapRepo)(
                filter = ArchiveMapFilter(),
                selectedOrganizationId = "inst_na",
                userCoordinate = null,
                locationPermissionGranted = false
            ).first()
        }
        val mapState = mutableStateOf(initialMap)
        val activeScreen = mutableStateOf(0)

        composeTestRule.setContent {
            ArchiefHubTheme {
                when (activeScreen.value) {
                    0 -> ArchivalMediaWorkspaceDialog(
                        languageCode = "nl",
                        uiState = mediaUiState.value,
                        playbackState = MediaPlaybackState(
                            assetId = "aud_1",
                            status = MediaPlaybackStatus.PAUSED,
                            positionMs = 0L,
                            durationMs = 60_000L
                        ),
                        onSelectAsset = {},
                        onTogglePlayPause = {},
                        onSeekTo = { seekedToMs = it },
                        onSetSpeed = {},
                        onRequestTranscription = {},
                        onOpenIiifManifest = {},
                        onDismiss = {}
                    )

                    1 -> EducationAndInstitutionDialog(
                        languageCode = "nl",
                        institutionalState = InstitutionalContextUiState.Unaffiliated(),
                        educationUiState = EducationUiState.Empty(),
                        onSelectDomain = {},
                        onStartQuiz = {},
                        onSubmitAnswer = { _, _, _ -> },
                        onDismissQuiz = {},
                        onDismiss = {}
                    )

                    2 -> ArchiveMapDialog(
                        languageCode = "nl",
                        uiState = mapState.value,
                        filter = ArchiveMapFilter(),
                        onQueryChange = {},
                        onProvinceChange = {},
                        onToggleOaiOnly = {},
                        onToggleProximity = {},
                        onRefreshLocation = {},
                        onSelectPin = { orgId ->
                            val current = mapState.value as ArchiveMapUiState.Success
                            val pin = current.pins.first { it.organization.id == orgId }
                            val summary = runBlocking { mapRepo.getCollectionSummary(orgId) }
                            mapState.value = current.copy(selectedPin = pin, selectedSummary = summary)
                        },
                        onOpenUrl = {},
                        onDismiss = {}
                    )
                }
            }
        }

        // 1) Media workspace renders player and clicking time-coded segment seeks player
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("media_workspace_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("archival_audio_player_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transcript_segment_seg_1").performScrollTo().performClick()
        assertEquals(15_000L, seekedToMs)

        // 2) Education dialog renders Unaffiliated + Empty states cleanly
        activeScreen.value = 1
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("education_institution_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("institution_unaffiliated_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("education_empty_card").performScrollTo().assertIsDisplayed()

        // 3) Archive Map dialog renders canvas and synchronizes pin tap with collection summary
        activeScreen.value = 2
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("archive_map_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nl_archive_map_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("map_pin_inst_gelders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("selected_map_collection_summary").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Gelders Archief", substring = true).assertExists()
    }
}
