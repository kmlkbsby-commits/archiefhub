package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.GoogleAuthUiClient
import com.example.data.auth.GoogleSignInResult
import com.example.data.local.ArchiefDatabase
import com.example.data.local.BlockedUserEntity
import com.example.data.local.EventLogEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.RecentlyViewedEntity
import com.example.data.local.SavedItemEntity
import com.example.data.local.SyncMetadataEntity
import com.example.data.model.ArchivalUser
import com.example.data.model.ArchiveRecord
import com.example.data.model.AssistantMessage
import com.example.data.model.Country
import com.example.data.model.DossierItem
import com.example.data.model.EventItem
import com.example.data.model.EventLogEntry
import com.example.data.model.ForumReply
import com.example.data.model.ForumTopic
import com.example.data.model.HeritageOrganization
import com.example.data.model.NewsItem
import com.example.data.model.ReportedTopic
import com.example.data.model.UserPreferences
import com.example.data.model.VacancyItem
import com.example.data.repository.AiArticleSummary
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.ArchiefRepository
import com.example.data.repository.FirestoreRepository
import com.example.domain.community.ForumFaqFormatter
import com.example.domain.community.KnowledgeBaseSuggestion
import com.example.domain.community.LinkedFaqRef
import com.example.domain.compliance.AccountDeletionUiState
import com.example.domain.compliance.DeleteUserAccountUseCase
import com.example.domain.compliance.ExportFormat
import com.example.domain.compliance.ExportUserDataUseCase
import com.example.domain.compliance.GdprExportUiState
import com.example.domain.compliance.TermsOfServicePolicy
import com.example.domain.focus.FocusModeHelper
import com.example.domain.oai.OaiEndpointConfig
import com.example.domain.oai.OaiHarvestUiState
import com.example.domain.oai.OaiPmhException
import com.example.domain.pid.PidHealthReport
import com.example.domain.pid.PidSchemeParser
import com.example.domain.pid.PidVerificationStatus
import com.example.util.AppStrings
import com.example.util.LocalizedStrings
import com.example.util.LocationRegionHelper
import com.example.util.NetworkMonitor
import com.example.util.changeAppLanguage
import com.example.util.link.LinkErrorState
import com.example.util.link.LinkHealthResult
import com.example.util.link.LinkSecurityManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AiSummaryUiState {
    data object Idle : AiSummaryUiState
    data object Loading : AiSummaryUiState
    data class Success(val summary: AiArticleSummary) : AiSummaryUiState
    data class Error(val message: String) : AiSummaryUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ArchiefViewModel @Inject constructor(
    val repository: ArchiefRepository,
    val assistantRepository: AiAssistantRepository,
    val firestoreRepository: FirestoreRepository,
    val preferencesManager: PreferencesManager,
    val googleAuthUiClient: GoogleAuthUiClient,
    private val networkMonitor: NetworkMonitor,
    private val database: ArchiefDatabase,
    private val exportUserDataUseCase: ExportUserDataUseCase,
    private val deleteUserAccountUseCase: DeleteUserAccountUseCase
) : ViewModel() {

    companion object {
        private const val TAG = "ArchiefViewModel"

        fun createForTest(application: Application): ArchiefViewModel {
            val db = ArchiefDatabase.getDatabase(application)
            val firestore = FirestoreRepository(application)
            val repo = ArchiefRepository(db, firestore)
            val assistantRepo = AiAssistantRepository(db)
            val prefs = PreferencesManager(application)
            val googleAuth = GoogleAuthUiClient(application)
            return ArchiefViewModel(
                repository = repo,
                assistantRepository = assistantRepo,
                firestoreRepository = firestore,
                preferencesManager = prefs,
                googleAuthUiClient = googleAuth,
                networkMonitor = NetworkMonitor(application),
                database = db,
                exportUserDataUseCase = ExportUserDataUseCase(repo, assistantRepo, firestore, prefs),
                deleteUserAccountUseCase = DeleteUserAccountUseCase(repo, assistantRepo, firestore, prefs, googleAuth)
            )
        }
    }

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val lastUpdatedText: StateFlow<String> = repository.lastUpdatedTime
    val newsSyncMetadata: StateFlow<SyncMetadataEntity?> = repository.newsSyncMetadata
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isDetectingLocation = MutableStateFlow(false)
    val isDetectingLocation: StateFlow<Boolean> = _isDetectingLocation.asStateFlow()

    val recentlyViewed: StateFlow<List<RecentlyViewedEntity>> = repository.recentlyViewed
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _showHomePartnerBanner = MutableStateFlow(true)
    val showHomePartnerBanner: StateFlow<Boolean> = _showHomePartnerBanner.asStateFlow()

    private val _firebaseUser = MutableStateFlow<FirebaseUser?>(Firebase.auth.currentUser)
    val firebaseUser: StateFlow<FirebaseUser?> = _firebaseUser.asStateFlow()

    private val _isVerifiedAdmin = MutableStateFlow(false)
    val isVerifiedAdmin: StateFlow<Boolean> = _isVerifiedAdmin.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        _firebaseUser.value = user
        if (user != null) {
            syncAuthenticatedUser(user)
        } else {
            _isVerifiedAdmin.value = false
        }
    }

    init {
        Firebase.auth.addAuthStateListener(authStateListener)
        Firebase.auth.currentUser?.let { syncAuthenticatedUser(it) }
    }

    override fun onCleared() {
        super.onCleared()
        Firebase.auth.removeAuthStateListener(authStateListener)
        networkMonitor.unregister()
    }

    private fun syncAuthenticatedUser(user: FirebaseUser) {
        viewModelScope.launch {
            preferencesManager.setGoogleSignedIn(
                signedIn = true,
                email = user.email,
                name = user.displayName ?: user.email?.substringBefore("@")
            )
            _isVerifiedAdmin.value = firestoreRepository.isVerifiedAdmin()
            val rulesResult = firestoreRepository.ensureUserProfile()
            rulesResult.getOrNull()?.let { record ->
                if (record.isCurrentVersionAccepted) {
                    preferencesManager.setCommunityRulesAccepted(
                        accepted = true,
                        version = record.acceptedVersion ?: TermsOfServicePolicy.CURRENT_VERSION,
                        acceptedAtEpochMillis = record.acceptedAtEpochMillis ?: System.currentTimeMillis()
                    )
                } else if (record.accepted && !record.acceptedVersion.isNullOrBlank() && (record.acceptedAtEpochMillis ?: 0L) > 0L) {
                    preferencesManager.setCommunityRulesAccepted(
                        accepted = true,
                        version = record.acceptedVersion,
                        acceptedAtEpochMillis = record.acceptedAtEpochMillis!!
                    )
                }
            }
        }
    }

    private fun currentStrings(): LocalizedStrings =
        AppStrings.get(userPreferences.value.selectedLanguageCode)

    fun dismissHomePartnerBanner() {
        _showHomePartnerBanner.value = false
    }

    fun syncNewsSwrIfStale() {
        viewModelScope.launch {
            if (FocusModeHelper.shouldDeferBackgroundSync(userPreferences.value.quietHoursEnabled)) {
                return@launch
            }
            if (!networkMonitor.checkCurrentConnectivity()) return@launch
            repository.syncLatestArchiveData(force = false)
        }
    }

    fun refreshArchiveData() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                if (!networkMonitor.checkCurrentConnectivity()) {
                    _statusNotice.value = currentStrings().offlineNotice
                } else {
                    val synced = repository.syncLatestArchiveData(force = true)
                    _statusNotice.value = if (synced) {
                        "${currentStrings().onlineNoticePrefix} ${repository.lastUpdatedTime.value}"
                    } else {
                        currentStrings().syncFailedNotice
                    }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    val userPreferences: StateFlow<UserPreferences> = preferencesManager.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    fun onLocationChanged(newLocation: String, newLanguage: String) {
        viewModelScope.launch {
            preferencesManager.setCountry(newLocation)
            preferencesManager.setLanguage(newLanguage)
            changeAppLanguage(newLanguage)
            val s = AppStrings.get(newLanguage)
            _statusNotice.value = "${s.countryLabel}: ${newLocation.uppercase()} • ${s.languageLabel}: ${newLanguage.uppercase()}"
        }
    }

    private val _cloudSyncError = MutableStateFlow<String?>(null)
    val cloudSyncError: StateFlow<String?> = _cloudSyncError.asStateFlow()

    fun clearCloudSyncError() {
        _cloudSyncError.value = null
    }

    private val cloudSavedItemsFlow: Flow<List<SavedItemEntity>> = _firebaseUser
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(emptyList())
            } else {
                firestoreRepository.observeSavedItems()
                    .onEach { cloudItems ->
                        _cloudSyncError.value = null
                        repository.syncSavedItemsFromCloud(cloudItems)
                    }
                    .catch { error ->
                        unwrapOrRethrowCancellation(error)
                        emit(emptyList())
                    }
            }
        }

    val savedItems: StateFlow<List<SavedItemEntity>> = combine(
        repository.savedItems,
        cloudSavedItemsFlow,
        _firebaseUser
    ) { local, cloud, user ->
        if (user != null && cloud.isNotEmpty()) cloud else local
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val cloudEventLogsFlow: Flow<List<EventLogEntity>> = _firebaseUser
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(emptyList())
            } else {
                firestoreRepository.observeEventLogs()
                    .onEach { logs ->
                        _cloudSyncError.value = null
                        repository.syncEventLogsFromCloud(logs)
                    }
                    .catch { error ->
                        unwrapOrRethrowCancellation(error)
                        emit(emptyList())
                    }
            }
        }

    val eventLogs: StateFlow<List<EventLogEntry>> = combine(
        repository.eventLogs,
        cloudEventLogsFlow,
        _firebaseUser
    ) { local, cloud, user ->
        if (user != null && cloud.isNotEmpty()) {
            cloud.map { e ->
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
        } else {
            local
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // PID Verification Health Cache per record ID
    private val _pidHealthReports = MutableStateFlow<Map<String, PidHealthReport>>(emptyMap())
    val pidHealthReports: StateFlow<Map<String, PidHealthReport>> = _pidHealthReports.asStateFlow()

    // Live OAI-PMH Harvester States
    val oaiEndpoints: StateFlow<List<OaiEndpointConfig>> = repository.oaiEndpoints
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = OaiEndpointConfig.OFFICIAL_ENDPOINTS
        )

    private val _selectedOaiEndpoint = MutableStateFlow(OaiEndpointConfig.OFFICIAL_ENDPOINTS.first())
    val selectedOaiEndpoint: StateFlow<OaiEndpointConfig> = _selectedOaiEndpoint.asStateFlow()

    private val _oaiHarvestState = MutableStateFlow<OaiHarvestUiState>(OaiHarvestUiState.Idle)
    val oaiHarvestState: StateFlow<OaiHarvestUiState> = _oaiHarvestState.asStateFlow()

    val newsItems: StateFlow<List<NewsItem>> = repository.newsItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val blockedUserIdsFlow: Flow<List<String>> =
        database.moderationDao().getBlockedUserIds()

    val blockedUsers: StateFlow<List<BlockedUserEntity>> = repository.blockedUsers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val forumTopics: StateFlow<List<ForumTopic>> = combine(
        _firebaseUser.flatMapLatest { user ->
            if (user == null) {
                flowOf(emptyList())
            } else {
                firestoreRepository.observeActiveTopics()
                    .onEach { _cloudSyncError.value = null }
                    .catch { error ->
                        unwrapOrRethrowCancellation(error)
                        emit(emptyList())
                    }
            }
        },
        blockedUserIdsFlow
    ) { topics, blockedIds ->
        val blockedSet = blockedIds.toSet()
        topics.filter { it.authorId !in blockedSet }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun observeRepliesForTopic(topicId: String): Flow<List<ForumReply>> {
        if (topicId.isBlank()) return flowOf(emptyList())
        return combine(
            _firebaseUser.flatMapLatest { user ->
                if (user == null) {
                    flowOf(emptyList())
                } else {
                    firestoreRepository.observeActiveReplies(topicId)
                        .catch { error ->
                            unwrapOrRethrowCancellation(error)
                            emit(emptyList())
                        }
                }
            },
            blockedUserIdsFlow
        ) { replies, blockedIds ->
            val blockedSet = blockedIds.toSet()
            replies.filter { it.authorId !in blockedSet }
        }
    }

    val vacancies: StateFlow<List<VacancyItem>> = repository.vacancies
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val heritageOrganizations: List<HeritageOrganization> = repository.heritageOrganizations

    val archivalUsers: StateFlow<List<ArchivalUser>> = combine(_firebaseUser, _isVerifiedAdmin) { user, admin ->
        Pair(user, admin)
    }.flatMapLatest { (user, admin) ->
        if (user == null || !admin) {
            flowOf(emptyList())
        } else {
            firestoreRepository.observeArchivalUsers(isAdmin = true)
                .catch { error ->
                    unwrapOrRethrowCancellation(error)
                    emit(emptyList())
                }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val reportedTopics: StateFlow<List<ReportedTopic>> = combine(_firebaseUser, _isVerifiedAdmin) { user, admin ->
        Pair(user, admin)
    }.flatMapLatest { (user, admin) ->
        if (user == null) {
            repository.reportedTopics
        } else {
            firestoreRepository.observeReports(isAdmin = admin)
                .catch { error ->
                    unwrapOrRethrowCancellation(error)
                    emit(emptyList())
                }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val assistantMessages: StateFlow<List<AssistantMessage>> = assistantRepository.messagesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _streamingAssistantText = MutableStateFlow<String?>(null)
    val streamingAssistantText: StateFlow<String?> = _streamingAssistantText.asStateFlow()

    private val _assistantError = MutableStateFlow<String?>(null)
    val assistantError: StateFlow<String?> = _assistantError.asStateFlow()

    private val _lastFailedAssistantQuery = MutableStateFlow<String?>(null)

    private val _articleSummaryStates = MutableStateFlow<Map<String, AiSummaryUiState>>(emptyMap())
    val articleSummaryStates: StateFlow<Map<String, AiSummaryUiState>> = _articleSummaryStates.asStateFlow()

    // Auth Loading State
    private val _isAuthLoading = MutableStateFlow(false)
    val isAuthLoading: StateFlow<Boolean> = _isAuthLoading.asStateFlow()

    // Active Selection States for Details
    private val _selectedNewsItem = MutableStateFlow<NewsItem?>(null)
    val selectedNewsItem: StateFlow<NewsItem?> = _selectedNewsItem.asStateFlow()

    private val _selectedDossierItem = MutableStateFlow<DossierItem?>(null)
    val selectedDossierItem: StateFlow<DossierItem?> = _selectedDossierItem.asStateFlow()

    private val _selectedEventItem = MutableStateFlow<EventItem?>(null)
    val selectedEventItem: StateFlow<EventItem?> = _selectedEventItem.asStateFlow()

    private val _selectedArchiveRecord = MutableStateFlow<ArchiveRecord?>(null)
    val selectedArchiveRecord: StateFlow<ArchiveRecord?> = _selectedArchiveRecord.asStateFlow()

    private val _selectedForumTopic = MutableStateFlow<ForumTopic?>(null)
    val selectedForumTopic: StateFlow<ForumTopic?> = _selectedForumTopic.asStateFlow()

    private val _selectedVacancyItem = MutableStateFlow<VacancyItem?>(null)
    val selectedVacancyItem: StateFlow<VacancyItem?> = _selectedVacancyItem.asStateFlow()

    // Stable Filter Keys
    private val _vacancyFilter = MutableStateFlow("ALL")
    val vacancyFilter: StateFlow<String> = _vacancyFilter.asStateFlow()

    private val _heritageProvinceFilter = MutableStateFlow("ALL")
    val heritageProvinceFilter: StateFlow<String> = _heritageProvinceFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow("ALL")
    val selectedCategoryFilter: StateFlow<String> = _selectedCategoryFilter.asStateFlow()

    private val _assistantInput = MutableStateFlow("")
    val assistantInput: StateFlow<String> = _assistantInput.asStateFlow()

    private val _isAssistantThinking = MutableStateFlow(false)
    val isAssistantThinking: StateFlow<Boolean> = _isAssistantThinking.asStateFlow()

    private val _selectedChannel = MutableStateFlow("nl")
    val selectedChannel: StateFlow<String> = _selectedChannel.asStateFlow()

    private val _forumSearchQuery = MutableStateFlow("")
    val forumSearchQuery: StateFlow<String> = _forumSearchQuery.asStateFlow()

    private val _likedTopicIds = MutableStateFlow<Set<String>>(emptySet())
    val likedTopicIds: StateFlow<Set<String>> = _likedTopicIds.asStateFlow()

    private val _bookmarkedTopicIds = MutableStateFlow<Set<String>>(emptySet())
    val bookmarkedTopicIds: StateFlow<Set<String>> = _bookmarkedTopicIds.asStateFlow()

    private val _statusNotice = MutableStateFlow<String?>(null)
    val statusNotice: StateFlow<String?> = _statusNotice.asStateFlow()

    private val _liveFaqSuggestions = MutableStateFlow<List<KnowledgeBaseSuggestion>>(emptyList())
    val liveFaqSuggestions: StateFlow<List<KnowledgeBaseSuggestion>> = _liveFaqSuggestions.asStateFlow()

    private var faqLookupJob: Job? = null

    private fun unwrapOrRethrowCancellation(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Firestore stream notice", firestoreError ?: error)
        if (_firebaseUser.value != null) {
            _cloudSyncError.value = currentStrings().cloudSyncErrorNotice
        }
    }

    fun dismissNotice() {
        _statusNotice.value = null
    }

    fun selectNewsItem(item: NewsItem?) {
        _selectedNewsItem.value = item
        item?.let { recordViewed(it.id, "NEWS", it.title, it.sourceName) }
    }

    fun selectDossierItem(item: DossierItem?) {
        _selectedDossierItem.value = item
        item?.let { recordViewed(it.id, "DOSSIER", it.title, it.expertReviewer) }
    }

    fun selectEventItem(item: EventItem?) {
        _selectedEventItem.value = item
        item?.let { recordViewed(it.id, "EVENT", it.title, it.organizer) }
    }

    fun selectArchiveRecord(record: ArchiveRecord?) {
        _selectedArchiveRecord.value = record
        record?.let {
            recordViewed(it.id, "RECORD", it.title, it.institution)
            verifyArchiveRecordPid(it, forceRefresh = false)
        }
    }

    fun verifyArchiveRecordPid(record: ArchiveRecord, forceRefresh: Boolean = false) {
        val rawPid = record.pidIdentifier.ifBlank { record.persistentUrl }
        val existing = _pidHealthReports.value[record.id]
        if (!forceRefresh && existing != null && existing.status != PidVerificationStatus.CHECKING) {
            return
        }
        val (scheme, normalizedUrl) = PidSchemeParser.parse(rawPid)
        _pidHealthReports.value = _pidHealthReports.value + (
            record.id to PidHealthReport(
                rawIdentifier = rawPid,
                normalizedUrl = normalizedUrl,
                scheme = scheme,
                status = PidVerificationStatus.CHECKING
            )
        )
        viewModelScope.launch {
            val report = repository.verifyRecordPid(rawPid, forceRefresh = forceRefresh)
            _pidHealthReports.value = _pidHealthReports.value + (record.id to report)
        }
    }

    fun selectAndHarvestOaiEndpoint(
        endpoint: OaiEndpointConfig,
        metadataPrefix: String? = null,
        setSpec: String? = null,
        forceRefresh: Boolean = false
    ) {
        _selectedOaiEndpoint.value = endpoint
        val initialPrefix = metadataPrefix ?: endpoint.defaultMetadataPrefix
        viewModelScope.launch {
            val cachedInitial = repository.getCachedOaiRecordsOnce(endpoint.id, initialPrefix, setSpec)
            val isFresh = !forceRefresh &&
                cachedInitial.isNotEmpty() &&
                repository.isOaiCacheFresh(endpoint.id, initialPrefix, setSpec)

            if (cachedInitial.isNotEmpty()) {
                _oaiHarvestState.value = OaiHarvestUiState.Success(
                    endpoint = endpoint,
                    identity = null,
                    formats = emptyList(),
                    sets = emptyList(),
                    records = cachedInitial,
                    activeMetadataPrefix = initialPrefix,
                    activeSetSpec = setSpec,
                    resumptionToken = null
                )
                if (isFresh) return@launch
            } else {
                _oaiHarvestState.value = OaiHarvestUiState.Loading(endpoint)
            }

            try {
                val (identityRes, formatsRes, setsRes) = coroutineScope {
                    val idDeferred = async { repository.identifyOaiEndpoint(endpoint.baseUrl) }
                    val fmtDeferred = async { repository.listOaiFormats(endpoint.baseUrl) }
                    val setDeferred = async { repository.listOaiSets(endpoint.baseUrl) }
                    Triple(idDeferred.await(), fmtDeferred.await(), setDeferred.await())
                }

                val formats = formatsRes.getOrDefault(emptyList())
                val effectivePrefix = metadataPrefix
                    ?: formats.firstOrNull { it.metadataPrefix.equals(endpoint.defaultMetadataPrefix, ignoreCase = true) }?.metadataPrefix
                    ?: formats.firstOrNull()?.metadataPrefix
                    ?: endpoint.defaultMetadataPrefix

                val recordsResult = repository.harvestOaiRecords(
                    endpoint = endpoint,
                    metadataPrefix = effectivePrefix,
                    setSpec = setSpec,
                    resumptionToken = null
                )

                recordsResult.onSuccess { page ->
                    if (page.records.isEmpty()) {
                        _oaiHarvestState.value = OaiHarvestUiState.Empty(
                            endpoint = endpoint,
                            message = currentStrings().quality.oaiEmptyRecords
                        )
                    } else {
                        _oaiHarvestState.value = OaiHarvestUiState.Success(
                            endpoint = endpoint,
                            identity = identityRes.getOrNull(),
                            formats = formats,
                            sets = setsRes.getOrDefault(emptyList()).take(40),
                            records = page.records,
                            activeMetadataPrefix = effectivePrefix,
                            activeSetSpec = setSpec,
                            resumptionToken = page.resumptionToken
                        )
                    }
                }.onFailure { err ->
                    val oaiErr = err as? OaiPmhException
                    val fallbackCached = repository.getCachedOaiRecordsOnce(endpoint.id, effectivePrefix, setSpec)
                        .ifEmpty { cachedInitial }
                    if (oaiErr?.errorCode.equals("noRecordsMatch", ignoreCase = true)) {
                        _oaiHarvestState.value = OaiHarvestUiState.Empty(
                            endpoint = endpoint,
                            message = currentStrings().quality.oaiEmptyRecords
                        )
                    } else if (fallbackCached.isNotEmpty()) {
                        _oaiHarvestState.value = OaiHarvestUiState.Success(
                            endpoint = endpoint,
                            identity = identityRes.getOrNull(),
                            formats = formats,
                            sets = setsRes.getOrDefault(emptyList()).take(40),
                            records = fallbackCached,
                            activeMetadataPrefix = effectivePrefix,
                            activeSetSpec = setSpec,
                            resumptionToken = null
                        )
                        _statusNotice.value = currentStrings().offlineNotice
                    } else {
                        _oaiHarvestState.value = OaiHarvestUiState.Error(
                            endpoint = endpoint,
                            message = err.localizedMessage ?: "OAI-PMH connection failed",
                            errorCode = oaiErr?.errorCode
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val fallbackCached = repository.getCachedOaiRecordsOnce(endpoint.id, initialPrefix, setSpec)
                if (fallbackCached.isNotEmpty()) {
                    _oaiHarvestState.value = OaiHarvestUiState.Success(
                        endpoint = endpoint,
                        identity = null,
                        formats = emptyList(),
                        sets = emptyList(),
                        records = fallbackCached,
                        activeMetadataPrefix = initialPrefix,
                        activeSetSpec = setSpec,
                        resumptionToken = null
                    )
                    _statusNotice.value = currentStrings().offlineNotice
                } else {
                    _oaiHarvestState.value = OaiHarvestUiState.Error(
                        endpoint = endpoint,
                        message = e.localizedMessage ?: "OAI-PMH error",
                        errorCode = (e as? OaiPmhException)?.errorCode
                    )
                }
            }
        }
    }

    fun loadMoreOaiRecords() {
        val current = _oaiHarvestState.value as? OaiHarvestUiState.Success ?: return
        val token = current.resumptionToken?.token ?: return
        if (current.isLoadingMore) return

        _oaiHarvestState.value = current.copy(isLoadingMore = true)
        viewModelScope.launch {
            val result = repository.harvestOaiRecords(
                endpoint = current.endpoint,
                metadataPrefix = current.activeMetadataPrefix,
                setSpec = current.activeSetSpec,
                resumptionToken = token
            )
            result.onSuccess { page ->
                _oaiHarvestState.value = current.copy(
                    records = (current.records + page.records).distinctBy { it.id },
                    resumptionToken = page.resumptionToken,
                    isLoadingMore = false
                )
            }.onFailure { err ->
                _oaiHarvestState.value = current.copy(isLoadingMore = false)
                _statusNotice.value = "${currentStrings().quality.oaiErrorPrefix} ${err.localizedMessage ?: ""}"
            }
        }
    }

    fun addCustomOaiEndpoint(
        displayName: String,
        baseUrl: String,
        onSuccess: (OaiEndpointConfig) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.addAndVerifyCustomOaiEndpoint(displayName, baseUrl)
            res.onSuccess { config ->
                onSuccess(config)
                selectAndHarvestOaiEndpoint(config)
            }.onFailure { err ->
                onError(err.localizedMessage ?: "OAI-PMH Identify failed")
            }
        }
    }

    fun removeCustomOaiEndpoint(endpoint: OaiEndpointConfig) {
        viewModelScope.launch {
            repository.removeCustomOaiEndpoint(endpoint.id)
            if (_selectedOaiEndpoint.value.id == endpoint.id) {
                _selectedOaiEndpoint.value = OaiEndpointConfig.OFFICIAL_ENDPOINTS.first()
                _oaiHarvestState.value = OaiHarvestUiState.Idle
            }
        }
    }

    fun saveEventLog(
        event: EventItem,
        notes: String,
        keyTakeaways: String,
        actionItems: String
    ) {
        viewModelScope.launch {
            val entry = EventLogEntry(
                eventId = event.id,
                eventTitle = event.title,
                organizer = event.organizer,
                eventDateEpochMillis = event.startTimestamp,
                notes = notes.trim(),
                keyTakeaways = keyTakeaways.trim(),
                actionItems = actionItems.trim(),
                updatedAtEpochMillis = System.currentTimeMillis()
            )
            repository.saveEventLog(entry)
            _statusNotice.value = currentStrings().quality.eventLogSavedNotice
        }
    }

    fun deleteEventLog(eventId: String) {
        viewModelScope.launch {
            repository.deleteEventLog(eventId)
            _statusNotice.value = currentStrings().quality.eventLogDeletedNotice
        }
    }

    fun selectForumTopic(topic: ForumTopic?) {
        _selectedForumTopic.value = topic
    }

    fun selectVacancyItem(item: VacancyItem?) {
        _selectedVacancyItem.value = item
        item?.let { recordViewed(it.id, "VACANCY", it.title, it.organization) }
    }

    fun recordViewed(id: String, itemType: String, title: String, sourceName: String) {
        viewModelScope.launch {
            repository.recordRecentlyViewed(id, itemType, title, sourceName)
        }
    }

    fun clearRecentlyViewed() {
        viewModelScope.launch {
            repository.clearRecentlyViewed()
            _statusNotice.value = currentStrings().recentlyViewedCleared
        }
    }

    fun setVacancyFilter(filter: String) {
        _vacancyFilter.value = filter
    }

    fun setHeritageProvinceFilter(province: String) {
        _heritageProvinceFilter.value = province
    }

    fun resolveReport(report: ReportedTopic, removeContent: Boolean) {
        val strings = currentStrings()
        viewModelScope.launch {
            if (_firebaseUser.value != null && _isVerifiedAdmin.value) {
                val res = firestoreRepository.resolveReport(
                    reportDocId = report.documentId,
                    targetId = report.targetId,
                    contentType = report.contentType,
                    removeContent = removeContent
                )
                if (res.isSuccess) {
                    _statusNotice.value = if (removeContent) strings.reportRemovedNotice else strings.reportApprovedNotice
                } else {
                    _statusNotice.value = "${strings.actionFailedPrefix} ${res.exceptionOrNull()?.localizedMessage ?: ""}"
                }
            } else {
                _statusNotice.value = strings.authRequiredNotice
            }
        }
    }

    fun resolveReport(topicId: String, removeTopic: Boolean) {
        val match = reportedTopics.value.firstOrNull { it.topicId == topicId || it.documentId == topicId }
            ?: ReportedTopic(topicId = topicId, topicTitle = topicId, authorName = "", reportReason = "", reportedTimestamp = "")
        resolveReport(match, removeTopic)
    }

    fun resolveReport(topicId: String, action: String) {
        val remove = action.equals("REMOVED", ignoreCase = true) || action.equals("Verwijderd", ignoreCase = true)
        resolveReport(topicId, remove)
    }

    fun toggleSaveVacancy(vacancy: VacancyItem, isCurrentlySaved: Boolean) {
        val strings = currentStrings()
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(vacancy.id)
                _statusNotice.value = strings.removedFromReadingList
            } else {
                repository.saveVacancy(vacancy)
                _statusNotice.value = strings.savedToReadingList
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(category: String) {
        _selectedCategoryFilter.value = category
    }

    fun setSelectedChannel(channelId: String) {
        _selectedChannel.value = channelId
    }

    fun setForumSearchQuery(query: String) {
        _forumSearchQuery.value = query
    }

    fun toggleLikeTopic(topicId: String) {
        val user = _firebaseUser.value ?: run {
            _statusNotice.value = currentStrings().authRequiredNotice
            return
        }
        if (user.uid.isBlank()) return
        val current = _likedTopicIds.value
        val alreadyLiked = current.contains(topicId)
        val delta = if (alreadyLiked) -1L else 1L
        _likedTopicIds.value = if (alreadyLiked) current - topicId else current + topicId
        viewModelScope.launch {
            val result = firestoreRepository.toggleTopicLike(topicId, delta)
            if (result.isFailure) {
                _likedTopicIds.value = current
            }
        }
    }

    fun toggleBookmarkTopic(topicId: String) {
        val strings = currentStrings()
        val current = _bookmarkedTopicIds.value
        if (current.contains(topicId)) {
            _bookmarkedTopicIds.value = current - topicId
            _statusNotice.value = strings.removedFromReadingList
        } else {
            _bookmarkedTopicIds.value = current + topicId
            _statusNotice.value = strings.savedToReadingList
        }
    }

    fun setAssistantInput(input: String) {
        _assistantInput.value = input
    }

    // Bookmark / Save actions
    fun toggleSaveNews(news: NewsItem, isCurrentlySaved: Boolean) {
        val strings = currentStrings()
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(news.id)
                _statusNotice.value = strings.removedFromReadingList
            } else {
                repository.saveNewsItem(news)
                _statusNotice.value = strings.savedToReadingList
            }
        }
    }

    fun toggleSaveEvent(event: EventItem, isCurrentlySaved: Boolean) {
        val strings = currentStrings()
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(event.id)
                _statusNotice.value = strings.removedFromReadingList
            } else {
                repository.saveEventItem(event)
                _statusNotice.value = strings.savedToReadingList
            }
        }
    }

    fun toggleSaveDossier(dossier: DossierItem, isCurrentlySaved: Boolean) {
        val strings = currentStrings()
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(dossier.id)
                _statusNotice.value = strings.removedFromReadingList
            } else {
                repository.saveDossierItem(dossier)
                _statusNotice.value = strings.savedToReadingList
            }
        }
    }

    fun toggleSaveArchiveRecord(record: ArchiveRecord, isCurrentlySaved: Boolean) {
        val strings = currentStrings()
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(record.id)
                _statusNotice.value = strings.removedFromReadingList
            } else {
                repository.saveArchiveRecord(record)
                _statusNotice.value = strings.savedToReadingList
            }
        }
    }

    fun removeSavedItem(id: String) {
        val strings = currentStrings()
        viewModelScope.launch {
            repository.removeItem(id)
            _statusNotice.value = strings.removedFromReadingList
        }
    }

    // Community Actions
    fun acceptCommunityRules() {
        val strings = currentStrings()
        val now = System.currentTimeMillis()
        val version = TermsOfServicePolicy.CURRENT_VERSION
        viewModelScope.launch {
            preferencesManager.setCommunityRulesAccepted(
                accepted = true,
                version = version,
                acceptedAtEpochMillis = now
            )
            if (_firebaseUser.value != null) {
                firestoreRepository.updateCommunityRulesAccepted(
                    accepted = true,
                    version = version,
                    acceptedAtEpochMillis = now
                )
            }
            _statusNotice.value = strings.rulesAcceptedNotice
        }
    }

    fun updateTopicComposerFaqSuggestions(title: String, content: String) {
        faqLookupJob?.cancel()
        val query = ForumFaqFormatter.normalizeQueryForMatching(title, content)
        if (query.length < 3) {
            _liveFaqSuggestions.value = emptyList()
            return
        }
        faqLookupJob = viewModelScope.launch {
            delay(220L)
            val chunks = assistantRepository.retrieveRagContext(
                question = query,
                news = newsItems.value,
                records = repository.archiveRecords,
                topK = 6
            )
            _liveFaqSuggestions.value = chunks
                .distinctBy { it.documentId }
                .take(3)
                .map { chunk ->
                    val snippet = chunk.content.trim().let { raw ->
                        if (raw.length > 160) raw.take(160) + "…" else raw
                    }
                    KnowledgeBaseSuggestion(
                        documentId = chunk.documentId,
                        title = chunk.documentTitle,
                        sectionHeading = chunk.sectionHeading,
                        institution = chunk.institution,
                        snippet = snippet,
                        sourceUrl = chunk.sourceUrl,
                        score = chunk.similarityScore.toDouble()
                    )
                }
        }
    }

    fun clearTopicComposerFaqSuggestions() {
        faqLookupJob?.cancel()
        _liveFaqSuggestions.value = emptyList()
    }

    fun createTopic(
        title: String,
        content: String,
        authorName: String,
        authorInstitution: String,
        linkedFaqs: List<LinkedFaqRef> = emptyList()
    ) {
        val strings = currentStrings()
        if (_firebaseUser.value == null) {
            _statusNotice.value = strings.authRequiredNotice
            return
        }
        val encodedContent = ForumFaqFormatter.encodeTopicContentWithRefs(content, linkedFaqs)
        viewModelScope.launch {
            val result = firestoreRepository.createTopic(
                channelId = _selectedChannel.value,
                title = title,
                content = encodedContent,
                authorName = authorName,
                authorInstitution = authorInstitution
            )
            if (result.isSuccess) {
                clearTopicComposerFaqSuggestions()
                _statusNotice.value = strings.topicCreatedNotice
            } else {
                _statusNotice.value = "${strings.actionFailedPrefix} ${result.exceptionOrNull()?.localizedMessage ?: ""}"
            }
        }
    }

    fun addReplyToSelectedTopic(content: String, authorName: String, authorInstitution: String) {
        val topic = _selectedForumTopic.value ?: return
        val strings = currentStrings()
        if (_firebaseUser.value == null) {
            _statusNotice.value = strings.authRequiredNotice
            return
        }
        viewModelScope.launch {
            val result = firestoreRepository.addReply(
                topicId = topic.id,
                content = content,
                authorName = authorName,
                authorInstitution = authorInstitution
            )
            if (result.isSuccess) {
                _statusNotice.value = strings.replyAddedNotice
            } else {
                _statusNotice.value = "${strings.actionFailedPrefix} ${result.exceptionOrNull()?.localizedMessage ?: ""}"
            }
        }
    }

    fun reportContent(
        targetId: String,
        contentType: String,
        reason: String,
        topicTitle: String = "",
        authorName: String = ""
    ) {
        val strings = currentStrings()
        viewModelScope.launch {
            if (_firebaseUser.value != null) {
                val res = firestoreRepository.submitReport(
                    targetId = targetId,
                    contentType = contentType,
                    reason = reason,
                    details = authorName,
                    topicTitle = topicTitle,
                    authorName = authorName
                )
                _statusNotice.value = if (res.isSuccess) {
                    strings.reportSubmittedNotice
                } else {
                    "${strings.actionFailedPrefix} ${res.exceptionOrNull()?.localizedMessage ?: ""}"
                }
            } else {
                _statusNotice.value = strings.authRequiredNotice
            }
        }
    }

    fun blockUser(userId: String, userName: String) {
        val strings = currentStrings()
        viewModelScope.launch {
            repository.blockUser(userId, userName)
            _statusNotice.value = strings.userBlockedNotice
            if (_selectedForumTopic.value?.authorId == userId) {
                _selectedForumTopic.value = null
            }
        }
    }

    fun unblockUser(userId: String) {
        val strings = currentStrings()
        viewModelScope.launch {
            repository.unblockUser(userId)
            _statusNotice.value = strings.compliance.userUnblockedNotice
        }
    }

    // Firebase AI Logic (Streaming Chat & Structured Article Summaries)
    fun sendAssistantQuery(query: String) {
        val q = query.trim()
        if (q.isBlank()) return
        val lang = userPreferences.value.selectedLanguageCode
        val strings = currentStrings()

        _assistantInput.value = ""
        _assistantError.value = null
        _lastFailedAssistantQuery.value = null
        _streamingAssistantText.value = null
        _isAssistantThinking.value = true

        viewModelScope.launch {
            try {
                val historySnapshot = assistantMessages.value
                val liveOaiRecords = (_oaiHarvestState.value as? OaiHarvestUiState.Success)?.records ?: emptyList()
                val allRecords = repository.archiveRecords + liveOaiRecords
                val ragChunks = assistantRepository.retrieveRagContext(
                    question = q,
                    news = newsItems.value,
                    records = allRecords,
                    topK = 4
                )
                val groundingSources = assistantRepository.buildGroundingWithRag(
                    question = q,
                    news = newsItems.value,
                    dossiers = repository.allDossiers,
                    records = allRecords,
                    ragChunks = ragChunks
                )
                assistantRepository.saveUserMessage(q)

                var finalText = ""
                assistantRepository.streamAssistantResponse(
                    question = q,
                    languageCode = lang,
                    history = historySnapshot,
                    groundingSources = groundingSources
                ).collect { partial ->
                    finalText = partial
                    _streamingAssistantText.value = partial
                }

                val evaluated = assistantRepository.evaluateRefuseOrCite(
                    question = q,
                    rawAnswer = finalText,
                    standardRefusalMessage = strings.quality.assistantRefusalMessage,
                    groundingSources = groundingSources
                )
                assistantRepository.saveAssistantMessage(
                    text = evaluated.displayText,
                    citations = evaluated.citations,
                    isRefused = evaluated.isRefused,
                    redirectInstitutions = evaluated.redirectInstitutions
                )
                _streamingAssistantText.value = null
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Assistant timed out", e)
                _streamingAssistantText.value = null
                _lastFailedAssistantQuery.value = q
                _assistantError.value = "${strings.aiErrorPrefix} Timeout (60s)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Assistant failed", e)
                _streamingAssistantText.value = null
                _lastFailedAssistantQuery.value = q
                _assistantError.value = "${strings.aiErrorPrefix} ${e.localizedMessage ?: "Error"}"
            } finally {
                _isAssistantThinking.value = false
            }
        }
    }

    fun retryLastAssistantQuery() {
        val query = _lastFailedAssistantQuery.value ?: return
        sendAssistantQuery(query)
    }

    fun requestArticleSummary(newsItem: NewsItem, forceRefresh: Boolean = false) {
        val currentState = _articleSummaryStates.value[newsItem.id]
        if (!forceRefresh && (currentState is AiSummaryUiState.Loading || currentState is AiSummaryUiState.Success)) {
            return
        }
        val lang = userPreferences.value.selectedLanguageCode
        val key = "${newsItem.id}_$lang"
        if (!forceRefresh && _articleSummaryStates.value[key] is AiSummaryUiState.Success) {
            _articleSummaryStates.value = _articleSummaryStates.value + (newsItem.id to _articleSummaryStates.value.getValue(key))
            return
        }

        _articleSummaryStates.value = _articleSummaryStates.value + (newsItem.id to AiSummaryUiState.Loading)
        viewModelScope.launch {
            try {
                val summary = assistantRepository.summarizeArticle(newsItem, lang)
                val successState = AiSummaryUiState.Success(summary)
                _articleSummaryStates.value = _articleSummaryStates.value +
                    (newsItem.id to successState) +
                    (key to successState)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Summary timed out", e)
                _articleSummaryStates.value = _articleSummaryStates.value +
                    (newsItem.id to AiSummaryUiState.Error("Timeout (60s)"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Summary failed", e)
                _articleSummaryStates.value = _articleSummaryStates.value +
                    (newsItem.id to AiSummaryUiState.Error(e.localizedMessage ?: "AI summary failed."))
            }
        }
    }

    fun rateAssistantAnswer(messageId: String, isPositive: Boolean) {
        val rating = if (isPositive) "POSITIVE" else "NEGATIVE"
        viewModelScope.launch {
            assistantRepository.rateMessage(messageId, rating)
            _statusNotice.value = if (isPositive) currentStrings().rateHelpful else currentStrings().rateNotHelpful
        }
    }

    fun clearAssistantChat() {
        viewModelScope.launch {
            assistantRepository.clearHistory()
            _assistantError.value = null
            _streamingAssistantText.value = null
            _lastFailedAssistantQuery.value = null
            _statusNotice.value = currentStrings().clearChat
        }
    }

    // Settings & Quick Top-Bar Actions
    fun setCountry(code: String) {
        val strings = currentStrings()
        viewModelScope.launch {
            preferencesManager.setCountry(code)
            _statusNotice.value = "${strings.countryLabel}: ${code.uppercase()}"
        }
    }

    fun markLocationPermissionRequested() {
        viewModelScope.launch {
            preferencesManager.setLocationPermissionRequested(true)
        }
    }

    fun detectDeviceRegion(context: Context) {
        if (_isDetectingLocation.value) return
        viewModelScope.launch {
            _isDetectingLocation.value = true
            try {
                val strings = currentStrings()
                val detected = LocationRegionHelper.detectCurrentRegion(context)
                if (detected == null) {
                    _statusNotice.value = strings.locationUnavailableNotice
                } else {
                    preferencesManager.setCountry(detected.countryCode)
                    if (!detected.provinceName.isNullOrBlank()) {
                        _heritageProvinceFilter.value = detected.provinceName
                    }
                    val lang = userPreferences.value.selectedLanguageCode
                    val countryDisplay = Country.localizedName(detected.countryCode, lang)
                    val detail = listOfNotNull(detected.displayLocality, detected.provinceName, countryDisplay)
                        .distinct()
                        .joinToString(", ")
                    _statusNotice.value = "${strings.locationDetectedNoticePrefix} $detail"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _statusNotice.value = currentStrings().locationUnavailableNotice
            } finally {
                _isDetectingLocation.value = false
            }
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            preferencesManager.setLanguage(code)
            changeAppLanguage(code)
            _articleSummaryStates.value = emptyMap()
            val s = AppStrings.get(code)
            _statusNotice.value = "${s.languageLabel}: ${code.uppercase()}"
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(mode)
        }
    }

    fun postNotice(msg: String) {
        _statusNotice.value = msg
    }

    fun toggleTheme(isCurrentlyDark: Boolean? = null) {
        val strings = currentStrings()
        viewModelScope.launch {
            val currentMode = userPreferences.value.isDarkMode
            val isDark = currentMode ?: (isCurrentlyDark ?: false)
            val nextMode = if (isDark) "LIGHT" else "DARK"
            preferencesManager.setThemeMode(nextMode)
            _statusNotice.value = if (nextMode == "DARK") strings.themeDark else strings.themeLight
        }
    }

    fun setQuietHours(enabled: Boolean) {
        val strings = currentStrings()
        viewModelScope.launch {
            preferencesManager.setQuietHours(enabled)
            _statusNotice.value = "${strings.settingQuietHours}: ${if (enabled) "✓" else "✗"}"
        }
    }

    fun setFocusModeEnabled(enabled: Boolean) {
        val strings = currentStrings()
        viewModelScope.launch {
            preferencesManager.setFocusModeEnabled(enabled)
            _statusNotice.value = "${strings.focusFaq.focusModeTitle}: ${if (enabled) strings.focusFaq.focusModeActiveBadge else strings.focusFaq.focusModeOffLabel}"
        }
    }

    fun toggleFocusTopic(topic: String) {
        viewModelScope.launch {
            preferencesManager.toggleFocusTopic(topic)
        }
    }

    fun clearFocusTopics() {
        viewModelScope.launch {
            preferencesManager.setFocusTopics(emptySet())
            preferencesManager.setFocusModeEnabled(false)
        }
    }

    fun attemptAutoSignIn(activityContext: Context) {
        if (Firebase.auth.currentUser != null) return
        viewModelScope.launch {
            val result = googleAuthUiClient.attemptAutoSignIn(activityContext)
            if (result is GoogleSignInResult.Success) {
                syncAuthenticatedUser(result.user)
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        val strings = currentStrings()
        viewModelScope.launch {
            _isAuthLoading.value = true
            try {
                when (val result = googleAuthUiClient.signInInteractive(activityContext)) {
                    is GoogleSignInResult.Success -> {
                        syncAuthenticatedUser(result.user)
                        _statusNotice.value = "${strings.signInSuccess}: ${result.user.email ?: result.user.displayName ?: ""}"
                    }
                    is GoogleSignInResult.Cancelled -> {
                        _statusNotice.value = strings.signInCancelled
                    }
                    is GoogleSignInResult.Error -> {
                        _statusNotice.value = "${strings.actionFailedPrefix} ${result.message}"
                    }
                }
            } finally {
                _isAuthLoading.value = false
            }
        }
    }

    fun signOutFromGoogle() {
        val strings = currentStrings()
        viewModelScope.launch {
            _isAuthLoading.value = true
            try {
                googleAuthUiClient.signOut()
                preferencesManager.setGoogleSignedIn(false)
                _isVerifiedAdmin.value = false
                _statusNotice.value = strings.signedOutSuccess
            } finally {
                _isAuthLoading.value = false
            }
        }
    }

    private val _gdprExportState = MutableStateFlow<GdprExportUiState>(GdprExportUiState.Idle)
    val gdprExportState: StateFlow<GdprExportUiState> = _gdprExportState.asStateFlow()

    private val _accountDeletionState = MutableStateFlow<AccountDeletionUiState>(AccountDeletionUiState.Idle)
    val accountDeletionState: StateFlow<AccountDeletionUiState> = _accountDeletionState.asStateFlow()

    fun generateGdprExport(format: ExportFormat) {
        val strings = currentStrings()
        viewModelScope.launch {
            _gdprExportState.value = GdprExportUiState.Loading(format)
            _gdprExportState.value = exportUserDataUseCase.execute(
                format = format,
                emptyDataMessage = strings.compliance.gdprEmptyMessage,
                fallbackErrorMessage = strings.compliance.gdprFileSaveErrorNotice
            )
        }
    }

    fun resetGdprExportState() {
        _gdprExportState.value = GdprExportUiState.Idle
    }

    fun resetAccountDeletionState() {
        _accountDeletionState.value = AccountDeletionUiState.Idle
    }

    fun submitBugReport(category: String, description: String) {
        val cleanDesc = description.trim()
        if (cleanDesc.isBlank()) return
        val strings = currentStrings()
        viewModelScope.launch {
            val reporter = userPreferences.value.userName ?: "User"
            val targetId = "bug_${System.currentTimeMillis()}"
            if (_firebaseUser.value != null) {
                val res = firestoreRepository.submitReport(
                    targetId = targetId,
                    contentType = "BUG_REPORT",
                    reason = "[$category] $cleanDesc",
                    details = reporter,
                    topicTitle = category,
                    authorName = reporter
                )
                _statusNotice.value = if (res.isSuccess) {
                    strings.bugReportSubmittedNotice
                } else {
                    "${strings.actionFailedPrefix} ${res.exceptionOrNull()?.localizedMessage ?: ""}"
                }
            } else {
                repository.reportContent(
                    targetId = targetId,
                    contentType = "BUG_REPORT",
                    reason = "[$category] $cleanDesc",
                    details = reporter
                )
                _statusNotice.value = strings.bugReportSubmittedNotice
            }
        }
    }

    fun deleteAccount() {
        val strings = currentStrings()
        viewModelScope.launch {
            _isAuthLoading.value = true
            _accountDeletionState.value = AccountDeletionUiState.Loading
            try {
                val outcome = deleteUserAccountUseCase.execute(
                    reauthRequiredMessage = strings.compliance.deleteReauthBody,
                    genericErrorMessage = strings.accountDeleteError
                )
                _accountDeletionState.value = outcome
                when (outcome) {
                    is AccountDeletionUiState.Success -> {
                        _isVerifiedAdmin.value = false
                        _selectedForumTopic.value = null
                        _gdprExportState.value = GdprExportUiState.Idle
                        _statusNotice.value = strings.accountDeletedSuccess
                    }
                    is AccountDeletionUiState.RequiresReauth -> {
                        _statusNotice.value = strings.compliance.deleteReauthTitle
                    }
                    is AccountDeletionUiState.Error -> {
                        _statusNotice.value = outcome.message
                    }
                    else -> Unit
                }
            } finally {
                _isAuthLoading.value = false
            }
        }
    }

    fun reauthenticateForDeletion(activityContext: Context) {
        val strings = currentStrings()
        viewModelScope.launch {
            _isAuthLoading.value = true
            try {
                when (val result = googleAuthUiClient.signInInteractive(activityContext)) {
                    is GoogleSignInResult.Success -> {
                        _firebaseUser.value = result.user
                        _accountDeletionState.value = AccountDeletionUiState.Idle
                        deleteAccount()
                    }
                    is GoogleSignInResult.Cancelled -> {
                        _accountDeletionState.value = AccountDeletionUiState.RequiresReauth(strings.compliance.deleteReauthBody)
                        _statusNotice.value = strings.signInCancelled
                    }
                    is GoogleSignInResult.Error -> {
                        _accountDeletionState.value = AccountDeletionUiState.Error(result.message)
                        _statusNotice.value = "${strings.actionFailedPrefix} ${result.message}"
                    }
                }
            } finally {
                _isAuthLoading.value = false
            }
        }
    }

    // Link Security, 404 Prevention & Chrome Custom Tabs Handling
    private val _linkErrorState = MutableStateFlow<LinkErrorState?>(null)
    val linkErrorState: StateFlow<LinkErrorState?> = _linkErrorState.asStateFlow()

    private val _isCheckingLink = MutableStateFlow(false)
    val isCheckingLink: StateFlow<Boolean> = _isCheckingLink.asStateFlow()

    fun dismissLinkError() {
        _linkErrorState.value = null
    }

    fun reportBrokenLink(url: String) {
        val strings = currentStrings()
        viewModelScope.launch {
            if (_firebaseUser.value != null) {
                firestoreRepository.submitReport(
                    targetId = url,
                    contentType = "BROKEN_LINK",
                    reason = "Broken link: $url",
                    details = url,
                    topicTitle = url,
                    authorName = userPreferences.value.userName ?: "User"
                )
            } else {
                repository.reportContent(
                    targetId = url,
                    contentType = "BROKEN_LINK",
                    reason = "Broken link: $url",
                    details = url
                )
            }
            _statusNotice.value = strings.reportSubmittedNotice
            dismissLinkError()
        }
    }

    fun openSecureLink(context: Context, rawUrlOrKey: String) {
        viewModelScope.launch {
            _isCheckingLink.value = true
            try {
                when (val result = LinkSecurityManager.validateLinkHealth(rawUrlOrKey)) {
                    is LinkHealthResult.Healthy -> {
                        if (!LinkSecurityManager.openSecureCustomTab(context, result.secureUrl)) {
                            _statusNotice.value = currentStrings().noBrowserErrorNotice
                        }
                    }
                    is LinkHealthResult.NotFound -> {
                        _linkErrorState.value = LinkErrorState(
                            originalUrl = result.requestedUrl,
                            fallbackUrl = result.fallbackUrl,
                            domainName = result.domainName,
                            statusCode = result.statusCode,
                            errorDescription = "HTTP ${result.statusCode}"
                        )
                    }
                    is LinkHealthResult.ServerError -> {
                        _linkErrorState.value = LinkErrorState(
                            originalUrl = result.requestedUrl,
                            fallbackUrl = result.fallbackUrl,
                            domainName = result.domainName,
                            statusCode = result.statusCode,
                            errorDescription = "HTTP ${result.statusCode}"
                        )
                    }
                    is LinkHealthResult.Unreachable -> {
                        _linkErrorState.value = LinkErrorState(
                            originalUrl = result.requestedUrl,
                            fallbackUrl = result.fallbackUrl,
                            domainName = result.domainName,
                            statusCode = null,
                            errorDescription = result.reason
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val secureUrl = LinkSecurityManager.enforceHttps(rawUrlOrKey)
                val (fallbackUrl, domainName) = LinkSecurityManager.getFallbackUrlFor(secureUrl)
                _linkErrorState.value = LinkErrorState(
                    originalUrl = secureUrl,
                    fallbackUrl = fallbackUrl,
                    domainName = domainName,
                    statusCode = null,
                    errorDescription = e.localizedMessage ?: "Link check failed"
                )
            } finally {
                _isCheckingLink.value = false
            }
        }
    }

    fun openSecureLinkDirect(context: Context, rawUrl: String) {
        if (!LinkSecurityManager.openSecureCustomTab(context, rawUrl)) {
            _statusNotice.value = currentStrings().noBrowserErrorNotice
        }
    }
}
