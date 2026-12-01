package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.GoogleAuthUiClient
import com.example.data.auth.GoogleSignInResult
import com.example.data.local.ArchiefDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.RecentlyViewedEntity
import com.example.data.local.SavedItemEntity
import com.example.data.model.ArchivalUser
import com.example.data.model.ArchiveRecord
import com.example.data.model.AssistantMessage
import com.example.data.model.Country
import com.example.data.model.DossierItem
import com.example.data.model.EventItem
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
import com.example.util.AppStrings
import com.example.util.LocalizedStrings
import com.example.util.LocationRegionHelper
import com.example.util.NetworkMonitor
import com.example.util.ShareUtil
import com.example.util.changeAppLanguage
import com.example.util.link.LinkErrorState
import com.example.util.link.LinkHealthResult
import com.example.util.link.LinkSecurityManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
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

sealed interface AiSummaryUiState {
    data object Idle : AiSummaryUiState
    data object Loading : AiSummaryUiState
    data class Success(val summary: AiArticleSummary) : AiSummaryUiState
    data class Error(val message: String) : AiSummaryUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ArchiefViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "ArchiefViewModel"
    }

    private val database = ArchiefDatabase.getDatabase(application)
    val firestoreRepository = FirestoreRepository(application)
    val repository = ArchiefRepository(database, firestoreRepository)
    val assistantRepository = AiAssistantRepository(database)
    val preferencesManager = PreferencesManager(application)
    val googleAuthUiClient = GoogleAuthUiClient(application)
    private val networkMonitor = NetworkMonitor(application)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val lastUpdatedText: StateFlow<String> = repository.lastUpdatedTime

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
            rulesResult.getOrNull()?.let { cloudRulesAccepted ->
                if (cloudRulesAccepted) {
                    preferencesManager.setCommunityRulesAccepted(true)
                }
            }
        }
    }

    private fun currentStrings(): LocalizedStrings =
        AppStrings.get(userPreferences.value.selectedLanguageCode)

    fun dismissHomePartnerBanner() {
        _showHomePartnerBanner.value = false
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

    val newsItems: StateFlow<List<NewsItem>> = repository.newsItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val blockedUserIdsFlow: Flow<List<String>> =
        database.moderationDao().getBlockedUserIds()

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
        record?.let { recordViewed(it.id, "RECORD", it.title, it.institution) }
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
        viewModelScope.launch {
            preferencesManager.setCommunityRulesAccepted(true)
            if (_firebaseUser.value != null) {
                firestoreRepository.updateCommunityRulesAccepted(true)
            }
            _statusNotice.value = strings.rulesAcceptedNotice
        }
    }

    fun createTopic(title: String, content: String, authorName: String, authorInstitution: String) {
        val strings = currentStrings()
        if (_firebaseUser.value == null) {
            _statusNotice.value = strings.authRequiredNotice
            return
        }
        viewModelScope.launch {
            val result = firestoreRepository.createTopic(
                channelId = _selectedChannel.value,
                title = title,
                content = content,
                authorName = authorName,
                authorInstitution = authorInstitution
            )
            if (result.isSuccess) {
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
                assistantRepository.saveUserMessage(q)

                var finalText = ""
                assistantRepository.streamAssistantResponse(
                    question = q,
                    languageCode = lang,
                    history = historySnapshot
                ).collect { partial ->
                    finalText = partial
                    _streamingAssistantText.value = partial
                }

                val citations = assistantRepository.extractRelevantCitations(q, finalText)
                assistantRepository.saveAssistantMessage(finalText, citations)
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

    fun buildAvgExportText(): String {
        val prefs = userPreferences.value
        val saved = savedItems.value
        val viewed = recentlyViewed.value
        val msgCount = assistantMessages.value.size
        return buildString {
            appendLine("=== ArchiefHub AVG / GDPR Data Export ===")
            appendLine("Region: ${prefs.selectedCountryCode}")
            appendLine("Language: ${prefs.selectedLanguageCode}")
            appendLine("Dark mode: ${prefs.isDarkMode ?: "SYSTEM"}")
            appendLine("Quiet hours: ${prefs.quietHoursEnabled}")
            appendLine("Google Sign-In: ${prefs.isGoogleSignedIn}")
            if (prefs.isGoogleSignedIn) {
                appendLine("Name: ${prefs.userName ?: "-"}")
                appendLine("Email: ${prefs.userEmail ?: "-"}")
            }
            appendLine()
            appendLine("Reading list (${saved.size}):")
            saved.forEach { appendLine("- [${it.itemType}] ${it.title} (${it.sourceName})") }
            appendLine()
            appendLine("Recently viewed (${viewed.size}):")
            viewed.forEach { appendLine("- [${it.itemType}] ${it.title} (${it.sourceName})") }
            appendLine()
            appendLine("Assistant messages: $msgCount")
        }
    }

    fun exportUserData(context: Context? = null) {
        val lang = userPreferences.value.selectedLanguageCode
        val strings = AppStrings.get(lang)
        val exportText = buildAvgExportText()
        if (context != null) {
            val shared = ShareUtil.shareText(
                context = context,
                subject = "ArchiefHub AVG / GDPR Export",
                body = exportText,
                languageCode = lang
            )
            _statusNotice.value = if (shared) strings.exportDataBtn else strings.shareUnavailableNotice
        } else {
            _statusNotice.value = strings.exportDataBtn
        }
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
            try {
                if (_firebaseUser.value != null) {
                    val cloudDeleteResult = firestoreRepository.deleteUserProfile()
                    if (cloudDeleteResult.isFailure) {
                        _statusNotice.value = strings.accountDeleteError
                        return@launch
                    }
                }
                googleAuthUiClient.signOut()
                preferencesManager.clearAllData()
                repository.clearSavedItems()
                repository.clearRecentlyViewed()
                assistantRepository.clearHistory()
                _isVerifiedAdmin.value = false
                _statusNotice.value = strings.accountDeletedSuccess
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
