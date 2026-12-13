package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.education.DefaultEducationRepository
import com.example.data.education.DefaultInstitutionalAccountRepository
import com.example.data.local.ArchiefDatabase
import com.example.data.local.PreferencesManager
import com.example.data.map.DefaultArchiveMapRepository
import com.example.data.media.AndroidMediaPlayerEngine
import com.example.data.media.DefaultMediaArchiveRepository
import com.example.data.media.UnconfiguredAsrTranscriptionService
import com.example.data.media.UnconfiguredHtrTranscriptionService
import com.example.data.repository.ArchiefRepository
import com.example.data.repository.FirestoreRepository
import com.example.domain.education.ArchivalTopicDomain
import com.example.domain.education.EducationRepository
import com.example.domain.education.EducationUiState
import com.example.domain.education.EvaluateInstitutionalPermissionUseCase
import com.example.domain.education.InstitutionalAccountRepository
import com.example.domain.education.InstitutionalContextUiState
import com.example.domain.education.SubmitQuizAnswerUseCase
import com.example.domain.map.ArchiveMapFilter
import com.example.domain.map.ArchiveMapRepository
import com.example.domain.map.ArchiveMapUiState
import com.example.domain.map.GeoCoordinate
import com.example.domain.map.ObserveArchiveMapUseCase
import com.example.domain.media.ArchivalMediaAsset
import com.example.domain.media.ArchivalMediaPlayerEngine
import com.example.domain.media.MediaArchiveRepository
import com.example.domain.media.MediaArchiveUiState
import com.example.domain.media.MediaPlaybackState
import com.example.domain.media.ObserveMediaArchiveUseCase
import com.example.domain.media.RequestTranscriptionUseCase
import com.example.util.LocationRegionHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RoadmapViewModel @Inject constructor(
    private val mediaArchiveRepository: MediaArchiveRepository,
    private val mediaPlayerEngine: ArchivalMediaPlayerEngine,
    private val requestTranscriptionUseCase: RequestTranscriptionUseCase,
    private val observeMediaArchiveUseCase: ObserveMediaArchiveUseCase,
    private val institutionalAccountRepository: InstitutionalAccountRepository,
    private val educationRepository: EducationRepository,
    val evaluateInstitutionalPermissionUseCase: EvaluateInstitutionalPermissionUseCase,
    private val submitQuizAnswerUseCase: SubmitQuizAnswerUseCase,
    archiveMapRepository: ArchiveMapRepository,
    private val observeArchiveMapUseCase: ObserveArchiveMapUseCase
) : ViewModel() {

    companion object {
        fun createForTest(application: Application): RoadmapViewModel {
            val db = ArchiefDatabase.getDatabase(application)
            val firestore = FirestoreRepository(application)
            val archiefRepo = ArchiefRepository(db, firestore)
            val prefs = PreferencesManager(application)
            val mediaRepo = DefaultMediaArchiveRepository(
                asrService = UnconfiguredAsrTranscriptionService(),
                htrService = UnconfiguredHtrTranscriptionService()
            )
            val player = AndroidMediaPlayerEngine(application)
            val instRepo = DefaultInstitutionalAccountRepository(prefs)
            val eduRepo = DefaultEducationRepository()
            val mapRepo = DefaultArchiveMapRepository(archiefRepo, db.cachedOaiRecordDao())
            return RoadmapViewModel(
                mediaArchiveRepository = mediaRepo,
                mediaPlayerEngine = player,
                requestTranscriptionUseCase = RequestTranscriptionUseCase(mediaRepo),
                observeMediaArchiveUseCase = ObserveMediaArchiveUseCase(mediaRepo),
                institutionalAccountRepository = instRepo,
                educationRepository = eduRepo,
                evaluateInstitutionalPermissionUseCase = EvaluateInstitutionalPermissionUseCase(),
                submitQuizAnswerUseCase = SubmitQuizAnswerUseCase(eduRepo),
                archiveMapRepository = mapRepo,
                observeArchiveMapUseCase = ObserveArchiveMapUseCase(mapRepo)
            )
        }
    }

    // ------------------------------------------------------------------------
    // Feature 1: Media & ASR/HTR Workspace
    // ------------------------------------------------------------------------

    private val _selectedRecordId = MutableStateFlow<String?>(null)
    private val _selectedAssetId = MutableStateFlow<String?>(null)

    val playbackState: StateFlow<MediaPlaybackState> = mediaPlayerEngine.playbackState

    val mediaUiState: StateFlow<MediaArchiveUiState> =
        combine(_selectedRecordId, _selectedAssetId) { recordId, assetId ->
            recordId to assetId
        }.flatMapLatest { (recordId, assetId) ->
            observeMediaArchiveUseCase(recordId = recordId, selectedAssetId = assetId)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000L),
            MediaArchiveUiState.Idle
        )

    fun focusMediaRecord(recordId: String?) {
        _selectedRecordId.value = recordId
    }

    fun selectMediaAsset(asset: ArchivalMediaAsset) {
        _selectedAssetId.value = asset.id
        viewModelScope.launch {
            mediaPlayerEngine.prepare(asset)
        }
    }

    fun togglePlayPause(asset: ArchivalMediaAsset) {
        val current = playbackState.value
        if (current.assetId != asset.id) {
            viewModelScope.launch {
                val prep = mediaPlayerEngine.prepare(asset)
                if (prep.isSuccess) {
                    mediaPlayerEngine.play()
                }
            }
            return
        }
        when (current.status) {
            com.example.domain.media.MediaPlaybackStatus.PLAYING -> mediaPlayerEngine.pause()
            else -> mediaPlayerEngine.play()
        }
    }

    fun seekMediaTo(positionMs: Long) {
        mediaPlayerEngine.seekTo(positionMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        mediaPlayerEngine.setSpeed(speed)
    }

    fun requestTranscription(asset: ArchivalMediaAsset, languageCode: String) {
        viewModelScope.launch {
            requestTranscriptionUseCase(asset, languageCode)
        }
    }

    // ------------------------------------------------------------------------
    // Feature 2: Institutional Context & Education Mode
    // ------------------------------------------------------------------------

    val institutionalState: StateFlow<InstitutionalContextUiState> =
        institutionalAccountRepository.observeInstitutionalContext()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000L),
                InstitutionalContextUiState.Loading
            )

    private val _selectedDomainFilter = MutableStateFlow<ArchivalTopicDomain?>(null)

    val educationUiState: StateFlow<EducationUiState> =
        combine(
            _selectedDomainFilter,
            _selectedDomainFilter.flatMapLatest { domain -> educationRepository.observeCaseStudies(domain) },
            educationRepository.observeActiveSession(),
            educationRepository.observeProgress()
        ) { domainFilter, studies, activeSession, progress ->
            if (studies.isEmpty() && activeSession == null) {
                EducationUiState.Empty(selectedDomain = domainFilter)
            } else {
                EducationUiState.Success(
                    caseStudies = studies,
                    selectedDomain = domainFilter,
                    activeSession = activeSession,
                    progress = progress
                )
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000L),
            EducationUiState.Loading
        )

    fun selectEducationDomain(domain: ArchivalTopicDomain?) {
        _selectedDomainFilter.value = domain
    }

    fun startCaseStudyQuiz(caseStudyId: String) {
        viewModelScope.launch {
            educationRepository.startQuizSession(caseStudyId)
        }
    }

    fun submitQuizAnswer(sessionId: String, questionId: String, selectedOptionId: String) {
        viewModelScope.launch {
            submitQuizAnswerUseCase(sessionId, questionId, selectedOptionId)
        }
    }

    fun dismissQuizSession() {
        viewModelScope.launch {
            educationRepository.dismissActiveSession()
        }
    }

    // ------------------------------------------------------------------------
    // Feature 3: Interactive Archive Map
    // ------------------------------------------------------------------------

    private val _mapFilter = MutableStateFlow(ArchiveMapFilter())
    private val _selectedMapOrgId = MutableStateFlow<String?>(null)
    private val _userCoordinate = MutableStateFlow<GeoCoordinate?>(null)
    private val _locationPermissionGranted = MutableStateFlow(false)

    val mapFilter: StateFlow<ArchiveMapFilter> = _mapFilter.asStateFlow()

    val archiveMapUiState: StateFlow<ArchiveMapUiState> =
        combine(
            _mapFilter,
            _selectedMapOrgId,
            _userCoordinate,
            _locationPermissionGranted
        ) { filter, selectedOrgId, coord, granted ->
            Quadruple(filter, selectedOrgId, coord, granted)
        }.flatMapLatest { (filter, selectedOrgId, coord, granted) ->
            observeArchiveMapUseCase(
                filter = filter,
                selectedOrganizationId = selectedOrgId,
                userCoordinate = coord,
                locationPermissionGranted = granted
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000L),
            ArchiveMapUiState.Loading
        )

    fun updateMapQuery(query: String) {
        _mapFilter.value = _mapFilter.value.copy(query = query)
    }

    fun updateMapProvince(province: String) {
        _mapFilter.value = _mapFilter.value.copy(province = province)
    }

    fun toggleMapOaiOnly() {
        _mapFilter.value = _mapFilter.value.copy(oaiSupportedOnly = !_mapFilter.value.oaiSupportedOnly)
    }

    fun toggleSortByProximity(context: Context) {
        val next = !_mapFilter.value.sortByProximity
        _mapFilter.value = _mapFilter.value.copy(sortByProximity = next)
        if (next && _userCoordinate.value == null) {
            refreshMapLocation(context)
        }
    }

    fun selectMapInstitution(organizationId: String) {
        _selectedMapOrgId.value = organizationId
    }

    fun refreshMapLocation(context: Context) {
        val granted = LocationRegionHelper.hasCoarseLocationPermission(context)
        _locationPermissionGranted.value = granted
        if (!granted) {
            _userCoordinate.value = null
            return
        }
        viewModelScope.launch {
            val pair = LocationRegionHelper.getCurrentCoordinate(context)
            _userCoordinate.value = pair?.let { GeoCoordinate(it.first, it.second) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        mediaPlayerEngine.release()
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
