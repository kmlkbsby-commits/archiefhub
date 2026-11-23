package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.util.link.LinkErrorState
import com.example.util.link.LinkHealthResult
import com.example.util.link.LinkSecurityManager
import com.example.data.auth.GoogleAuthUiClient
import com.example.data.auth.SignInResult
import com.example.data.local.ArchiefDatabase
import com.example.data.local.PreferencesManager
import com.example.data.local.RecentlyViewedEntity
import com.example.data.local.SavedItemEntity
import com.example.data.model.ArchivalUser
import com.example.data.model.ArchiveRecord
import com.example.data.model.AssistantMessage
import com.example.data.model.DossierItem
import com.example.data.model.EventItem
import com.example.data.model.ForumReply
import com.example.data.model.ForumTopic
import com.example.data.model.HeritageOrganization
import com.example.data.model.NewsItem
import com.example.data.model.ArchiveUiState
import com.example.data.model.ReportedTopic
import com.example.data.model.UserPreferences
import com.example.data.model.VacancyItem
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.ArchiefRepository
import com.example.data.repository.UserPreferencesRepository
import com.example.util.NetworkMonitor
import com.example.util.ShareUtil
import com.example.util.changeAppLanguage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ArchiefViewModel(application: Application) : AndroidViewModel(application) {

    private val database = ArchiefDatabase.getDatabase(application)
    val repository = ArchiefRepository(database)
    val assistantRepository = AiAssistantRepository(database)
    val preferencesManager = PreferencesManager(application)
    val userPreferencesRepository = UserPreferencesRepository(application)
    val googleAuthUiClient = GoogleAuthUiClient(application)
    private val networkMonitor = NetworkMonitor(application)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val lastUpdatedText: StateFlow<String> = repository.lastUpdatedDisplay

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val recentlyViewed: StateFlow<List<RecentlyViewedEntity>> = repository.recentlyViewed
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _showLaunchAd = MutableStateFlow(true)
    val showLaunchAd: StateFlow<Boolean> = _showLaunchAd.asStateFlow()

    private val _showHomePartnerBanner = MutableStateFlow(true)
    val showHomePartnerBanner: StateFlow<Boolean> = _showHomePartnerBanner.asStateFlow()

    override fun onCleared() {
        super.onCleared()
        networkMonitor.unregister()
    }

    fun dismissLaunchAd() {
        _showLaunchAd.value = false
    }

    fun dismissHomePartnerBanner() {
        _showHomePartnerBanner.value = false
    }

    fun refreshArchiveData() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                if (!networkMonitor.checkCurrentConnectivity()) {
                    _statusNotice.value = "Offline modus — geen live netwerkverbinding"
                } else {
                    val synced = repository.syncLatestArchiveData()
                    _statusNotice.value = if (synced) {
                        "Archiefaanbod bijgewerkt met officiële feeds"
                    } else {
                        "Bronnen gecontroleerd (lokale cache actueel)"
                    }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun fetchArchiveNews(location: String): Flow<ArchiveUiState> {
        return repository.fetchArchiveNewsState(location)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ArchiveUiState> = userPreferencesRepository.userPreferencesFlow
        .flatMapLatest { prefs ->
            fetchArchiveNews(prefs.location)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ArchiveUiState.Loading
        )

    fun onLocationChanged(newLocation: String, newLanguage: String) {
        viewModelScope.launch {
            userPreferencesRepository.updateLocationAndLanguage(newLocation, newLanguage)
            preferencesManager.setCountry(newLocation)
            preferencesManager.setLanguage(newLanguage)
            changeAppLanguage(newLanguage)
            _statusNotice.value = "Regio: ${newLocation.uppercase()}, Taal: ${newLanguage.uppercase()}"
        }
    }

    val userPreferences: StateFlow<UserPreferences> = preferencesManager.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    val savedItems: StateFlow<List<SavedItemEntity>> = repository.savedItems
        .stateIn(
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

    val forumTopics: StateFlow<List<ForumTopic>> = repository.forumTopics
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val vacancies: StateFlow<List<VacancyItem>> = repository.vacancies
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val heritageOrganizations: List<HeritageOrganization> = repository.heritageOrganizations
    val archivalUsers: List<ArchivalUser> = repository.archivalUsers

    val reportedTopics: StateFlow<List<ReportedTopic>> = repository.reportedTopics
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val assistantMessages: StateFlow<List<AssistantMessage>> = assistantRepository.messages
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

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

    private val _vacancyFilter = MutableStateFlow("Alle")
    val vacancyFilter: StateFlow<String> = _vacancyFilter.asStateFlow()

    private val _heritageProvinceFilter = MutableStateFlow("Alle")
    val heritageProvinceFilter: StateFlow<String> = _heritageProvinceFilter.asStateFlow()

    private val _isAdminMode = MutableStateFlow(false)
    val isAdminMode: StateFlow<Boolean> = _isAdminMode.asStateFlow()

    // Discovery Search State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow("Alle")
    val selectedCategoryFilter: StateFlow<String> = _selectedCategoryFilter.asStateFlow()

    // Agenda View State
    private val _isMonthView = MutableStateFlow(false)
    val isMonthView: StateFlow<Boolean> = _isMonthView.asStateFlow()

    private val _agendaFilter = MutableStateFlow("Alle")
    val agendaFilter: StateFlow<String> = _agendaFilter.asStateFlow()

    // Assistant Input State
    private val _assistantInput = MutableStateFlow("")
    val assistantInput: StateFlow<String> = _assistantInput.asStateFlow()

    private val _isAssistantThinking = MutableStateFlow(false)
    val isAssistantThinking: StateFlow<Boolean> = _isAssistantThinking.asStateFlow()

    // Active Forum Channel & Forum Search
    private val _selectedChannel = MutableStateFlow("nl")
    val selectedChannel: StateFlow<String> = _selectedChannel.asStateFlow()

    private val _forumSearchQuery = MutableStateFlow("")
    val forumSearchQuery: StateFlow<String> = _forumSearchQuery.asStateFlow()

    private val _likedTopicIds = MutableStateFlow<Set<String>>(emptySet())
    val likedTopicIds: StateFlow<Set<String>> = _likedTopicIds.asStateFlow()

    private val _bookmarkedTopicIds = MutableStateFlow<Set<String>>(emptySet())
    val bookmarkedTopicIds: StateFlow<Set<String>> = _bookmarkedTopicIds.asStateFlow()

    // Feedback Toast / Status Banner
    private val _statusNotice = MutableStateFlow<String?>(null)
    val statusNotice: StateFlow<String?> = _statusNotice.asStateFlow()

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
            _statusNotice.value = "Recent bekeken geschiedenis gewist"
        }
    }

    fun setVacancyFilter(filter: String) {
        _vacancyFilter.value = filter
    }

    fun setHeritageProvinceFilter(province: String) {
        _heritageProvinceFilter.value = province
    }

    fun toggleAdminMode() {
        _isAdminMode.value = !_isAdminMode.value
        _statusNotice.value = if (_isAdminMode.value) "Beheerdersmodus geactiveerd" else "Beheerdersmodus gedeactiveerd"
    }

    fun setAdminMode(enabled: Boolean) {
        _isAdminMode.value = enabled
        _statusNotice.value = if (enabled) "Beheerdersmodus geactiveerd" else "Beheerdersmodus gedeactiveerd"
    }

    fun resolveReport(topicId: String, removeTopic: Boolean) {
        viewModelScope.launch {
            repository.resolveReportedTopic(topicId, removeTopic)
            _statusNotice.value = if (removeTopic) "Bericht verwijderd uit forum" else "Melding goedgekeurd & afgesloten"
        }
    }

    fun resolveReport(topicId: String, action: String) {
        val remove = action.equals("REMOVED", ignoreCase = true) || action.equals("Verwijderd", ignoreCase = true)
        resolveReport(topicId, remove)
    }

    fun toggleSaveVacancy(vacancy: VacancyItem, isCurrentlySaved: Boolean) {
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(vacancy.id)
                _statusNotice.value = "Vacature verwijderd uit leeslijst"
            } else {
                repository.saveVacancy(vacancy)
                _statusNotice.value = "Vacature bewaard in leeslijst (offline)"
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(category: String) {
        _selectedCategoryFilter.value = category
    }

    fun toggleAgendaView(isMonth: Boolean) {
        _isMonthView.value = isMonth
    }

    fun setAgendaFilter(filter: String) {
        _agendaFilter.value = filter
    }

    fun setSelectedChannel(channelId: String) {
        _selectedChannel.value = channelId
    }

    fun setForumSearchQuery(query: String) {
        _forumSearchQuery.value = query
    }

    fun toggleLikeTopic(topicId: String) {
        val current = _likedTopicIds.value
        if (current.contains(topicId)) {
            _likedTopicIds.value = current - topicId
        } else {
            _likedTopicIds.value = current + topicId
        }
    }

    fun toggleBookmarkTopic(topicId: String) {
        val current = _bookmarkedTopicIds.value
        if (current.contains(topicId)) {
            _bookmarkedTopicIds.value = current - topicId
            _statusNotice.value = "Onderwerp verwijderd uit opgeslagen gesprekken"
        } else {
            _bookmarkedTopicIds.value = current + topicId
            _statusNotice.value = "Onderwerp opgeslagen in favorieten"
        }
    }

    fun setAssistantInput(input: String) {
        _assistantInput.value = input
    }

    // Bookmark / Save actions
    fun toggleSaveNews(news: NewsItem, isCurrentlySaved: Boolean) {
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(news.id)
                _statusNotice.value = "Verwijderd uit bewaarde leeslijst"
            } else {
                repository.saveNewsItem(news)
                _statusNotice.value = "Opgeslagen in leeslijst (offline beschikbaar)"
            }
        }
    }

    fun toggleSaveEvent(event: EventItem, isCurrentlySaved: Boolean) {
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(event.id)
                _statusNotice.value = "Activiteit verwijderd uit leeslijst"
            } else {
                repository.saveEventItem(event)
                _statusNotice.value = "Activiteit bewaard (offline beschikbaar)"
            }
        }
    }

    fun toggleSaveDossier(dossier: DossierItem, isCurrentlySaved: Boolean) {
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(dossier.id)
                _statusNotice.value = "Dossier verwijderd uit leeslijst"
            } else {
                repository.saveDossierItem(dossier)
                _statusNotice.value = "Dossier bewaard in leeslijst"
            }
        }
    }

    fun toggleSaveArchiveRecord(record: ArchiveRecord, isCurrentlySaved: Boolean) {
        viewModelScope.launch {
            if (isCurrentlySaved) {
                repository.removeItem(record.id)
                _statusNotice.value = "Archiefbron verwijderd uit leeslijst"
            } else {
                repository.saveArchiveRecord(record)
                _statusNotice.value = "Archiefbron bewaard (met PID)"
            }
        }
    }

    fun removeSavedItem(id: String) {
        viewModelScope.launch {
            repository.removeItem(id)
            _statusNotice.value = "Item verwijderd"
        }
    }

    // Community Actions
    fun acceptCommunityRules() {
        viewModelScope.launch {
            preferencesManager.setCommunityRulesAccepted(true)
            _statusNotice.value = "Gedragscode geaccepteerd"
        }
    }

    fun createTopic(title: String, content: String, authorName: String, authorInstitution: String) {
        viewModelScope.launch {
            repository.addTopic(_selectedChannel.value, title, content, authorName, authorInstitution)
            _statusNotice.value = "Onderwerp geplaatst in het vakforum"
        }
    }

    fun addReplyToSelectedTopic(content: String, authorName: String, authorInstitution: String) {
        val topic = _selectedForumTopic.value ?: return
        viewModelScope.launch {
            repository.addReply(topic.id, content, authorName, authorInstitution)
            _statusNotice.value = "Reactie geplaatst"
        }
    }

    fun reportContent(targetId: String, contentType: String, reason: String) {
        viewModelScope.launch {
            repository.reportContent(targetId, contentType, reason)
            _statusNotice.value = "Melding ontvangen. Onze moderators beoordelen dit binnen 24 uur."
        }
    }

    fun blockUser(userId: String, userName: String) {
        viewModelScope.launch {
            repository.blockUser(userId, userName)
            _statusNotice.value = "Gebruiker $userName is geblokkeerd. Berichten verborgen."
            if (_selectedForumTopic.value?.authorId == userId) {
                _selectedForumTopic.value = null
            }
        }
    }

    // AI Assistant Actions
    fun sendAssistantQuery(query: String) {
        val q = query.trim()
        if (q.isBlank()) return
        _assistantInput.value = ""
        _isAssistantThinking.value = true
        viewModelScope.launch {
            assistantRepository.sendMessage(q)
            _isAssistantThinking.value = false
        }
    }

    fun rateAssistantAnswer(messageId: String, isPositive: Boolean) {
        viewModelScope.launch {
            assistantRepository.rateAnswer(messageId, isPositive)
            _statusNotice.value = if (isPositive) "Bedankt voor uw positieve feedback" else "Feedback geregistreerd voor kwaliteitscontrole"
        }
    }

    fun clearAssistantChat() {
        viewModelScope.launch {
            assistantRepository.clearHistory()
            _statusNotice.value = "Gesprekshistorie gewist"
        }
    }

    // Settings & Quick Top-Bar Actions
    fun setCountry(code: String) {
        viewModelScope.launch {
            preferencesManager.setCountry(code)
            _statusNotice.value = "Regio: $code"
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            preferencesManager.setLanguage(code)
            userPreferencesRepository.updateLocationAndLanguage(userPreferences.value.location, code)
            changeAppLanguage(code)
            _statusNotice.value = "Taal: ${code.uppercase()}"
        }
    }

    fun cycleNextLanguage() {
        viewModelScope.launch {
            val currentLang = userPreferences.value.selectedLanguageCode
            val nextLang = when (currentLang) {
                "nl" -> "en"
                "en" -> "de"
                "de" -> "fr"
                "fr" -> "es"
                else -> "nl"
            }
            preferencesManager.setLanguage(nextLang)
            userPreferencesRepository.updateLocationAndLanguage(userPreferences.value.location, nextLang)
            changeAppLanguage(nextLang)
            _statusNotice.value = "Taal: ${nextLang.uppercase()}"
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
        viewModelScope.launch {
            val currentMode = userPreferences.value.isDarkMode
            val isDark = currentMode ?: (isCurrentlyDark ?: false)
            val nextMode = if (isDark) "LIGHT" else "DARK"
            preferencesManager.setThemeMode(nextMode)
            _statusNotice.value = if (nextMode == "DARK") "Donker thema geactiveerd" else "Licht thema geactiveerd"
        }
    }

    fun setQuietHours(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setQuietHours(enabled)
            _statusNotice.value = if (enabled) "Rustige uren ingeschakeld" else "Rustige uren uitgeschakeld"
        }
    }

    /**
     * Direct sign-in / registration with any Google Account (instant 1-click account creation).
     * No date of birth, age checks, or redundant registration steps required.
     */
    fun signInWithGoogleAccount(email: String, displayName: String) {
        viewModelScope.launch {
            _isAuthLoading.value = true
            val cleanEmail = email.trim()
            val cleanName = displayName.trim().ifBlank { 
                cleanEmail.substringBefore("@").replace(".", " ").split(" ")
                    .joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }
            }
            preferencesManager.setGoogleSignedIn(true, cleanEmail, cleanName)
            _statusNotice.value = "Aangemeld met Google: $cleanEmail"
            _isAuthLoading.value = false
        }
    }

    // Robust Google Authentication
    fun signInWithGoogle() {
        viewModelScope.launch {
            _isAuthLoading.value = true
            when (val result = googleAuthUiClient.signIn()) {
                is SignInResult.Success -> {
                    preferencesManager.setGoogleSignedIn(true, result.email, result.displayName)
                    _statusNotice.value = "Aangemeld als ${result.displayName}"
                }
                is SignInResult.Error -> {
                    _statusNotice.value = "Aanmelden mislukt: ${result.message}"
                }
                is SignInResult.Cancelled -> {
                    _statusNotice.value = "Aanmelden geannuleerd"
                }
            }
            _isAuthLoading.value = false
        }
    }

    fun signOutFromGoogle() {
        viewModelScope.launch {
            _isAuthLoading.value = true
            googleAuthUiClient.signOut()
            preferencesManager.setGoogleSignedIn(false)
            _statusNotice.value = "Afgemeld bij ArchiefHub"
            _isAuthLoading.value = false
        }
    }

    fun toggleGoogleSignIn() {
        if (userPreferences.value.isGoogleSignedIn) {
            signOutFromGoogle()
        } else {
            signInWithGoogle()
        }
    }

    fun buildAvgExportText(): String {
        val prefs = userPreferences.value
        val saved = savedItems.value
        val viewed = recentlyViewed.value
        val msgCount = assistantMessages.value.size
        return buildString {
            appendLine("=== ArchiefHub AVG / GDPR Gegevensexport ===")
            appendLine("Land voorkeur: ${prefs.selectedCountryCode}")
            appendLine("Taal voorkeur: ${prefs.selectedLanguageCode}")
            appendLine("Donkere modus: ${prefs.isDarkMode ?: "Systeemstandaard"}")
            appendLine("Rustige uren: ${prefs.quietHoursEnabled}")
            appendLine("Google-account gekoppeld: ${prefs.isGoogleSignedIn}")
            if (prefs.isGoogleSignedIn) {
                appendLine("Accountnaam: ${prefs.userName ?: "-"}")
                appendLine("E-mail: ${prefs.userEmail ?: "-"}")
            }
            appendLine()
            appendLine("Bewaarde leeslijst (${saved.size} items):")
            saved.forEach { appendLine("- [${it.itemType}] ${it.title} (${it.sourceName})") }
            appendLine()
            appendLine("Recent bekeken (${viewed.size} items):")
            viewed.forEach { appendLine("- [${it.itemType}] ${it.title} (${it.sourceName})") }
            appendLine()
            appendLine("Lokale Archief-Assistent berichten: $msgCount")
            appendLine("Server-tracking: Uitgeschakeld (gegevens staan lokaal op uw apparaat)")
        }
    }

    fun exportUserData(context: Context? = null) {
        val exportText = buildAvgExportText()
        if (context != null) {
            ShareUtil.shareText(
                context = context,
                subject = "ArchiefHub AVG Gegevensexport",
                body = exportText,
                chooserTitle = "AVG Gegevensexport opslaan of delen"
            )
        }
        _statusNotice.value = "AVG Gegevensexport gereed (lokaal opgeslagen gegevens geëxporteerd)."
    }

    fun submitBugReport(category: String, description: String) {
        val cleanDesc = description.trim()
        if (cleanDesc.isBlank()) return
        viewModelScope.launch {
            val reporter = userPreferences.value.userName ?: "Gebruiker"
            repository.reportContent(
                targetId = "bug_${System.currentTimeMillis()}",
                contentType = "BUG_REPORT",
                reason = "[$category] $cleanDesc",
                details = "Gemeld door: $reporter"
            )
            _statusNotice.value = "Melding ontvangen. Bedankt voor uw feedback!"
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            googleAuthUiClient.signOut()
            preferencesManager.clearAllData()
            repository.clearSavedItems()
            repository.clearRecentlyViewed()
            assistantRepository.clearHistory()
            _statusNotice.value = "Account en lokale gegevens conform AVG succesvol gewist."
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
        viewModelScope.launch {
            repository.reportContent(
                targetId = url,
                contentType = "BROKEN_LINK",
                reason = "Verbroken link gemeld: $url",
                details = url
            )
        }
        _statusNotice.value = "Bedankt! Verbroken link gemeld aan de redactie."
        dismissLinkError()
    }

    /**
     * Centralized secure link opener with pre-check health validation and Chrome Custom Tabs.
     * Prevents raw 404 errors by offering smart fallback routing.
     */
    fun openSecureLink(context: Context, rawUrlOrKey: String) {
        viewModelScope.launch {
            _isCheckingLink.value = true
            try {
                when (val result = LinkSecurityManager.validateLinkHealth(rawUrlOrKey)) {
                    is LinkHealthResult.Healthy -> {
                        LinkSecurityManager.openSecureCustomTab(context, result.secureUrl)
                    }
                    is LinkHealthResult.NotFound -> {
                        _linkErrorState.value = LinkErrorState(
                            originalUrl = result.requestedUrl,
                            fallbackUrl = result.fallbackUrl,
                            domainName = result.domainName,
                            statusCode = result.statusCode,
                            errorDescription = "Pagina niet gevonden op de server (HTTP 404)."
                        )
                    }
                    is LinkHealthResult.ServerError -> {
                        _linkErrorState.value = LinkErrorState(
                            originalUrl = result.requestedUrl,
                            fallbackUrl = result.fallbackUrl,
                            domainName = result.domainName,
                            statusCode = result.statusCode,
                            errorDescription = "Serverfout bij broninstelling (HTTP ${result.statusCode})."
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
            } catch (e: Exception) {
                LinkSecurityManager.openSecureCustomTab(context, rawUrlOrKey)
            } finally {
                _isCheckingLink.value = false
            }
        }
    }

    fun openSecureLinkDirect(context: Context, rawUrl: String) {
        LinkSecurityManager.openSecureCustomTab(context, rawUrl)
    }
}
