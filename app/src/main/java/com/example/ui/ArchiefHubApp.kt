package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.agenda.AgendaScreen
import com.example.ui.assistant.AssistantScreen
import com.example.ui.community.CommunityScreen
import com.example.ui.components.AdaptiveText
import com.example.ui.components.ArchiefBottomBar
import com.example.ui.components.ArchiefLinkErrorDialog
import com.example.ui.components.ArchiefToastBanner
import com.example.ui.components.ArchiefTopBar
import com.example.ui.components.CountryPickerDialog
import com.example.ui.detail.ArchiveRecordDetailModal
import com.example.ui.detail.DossierDetailDialog
import com.example.ui.detail.NewsDetailDialog
import com.example.ui.discovery.DiscoveryScreen
import com.example.ui.home.HomeScreen
import com.example.ui.navigation.NavDestination
import com.example.ui.profile.ProfileScreen
import com.example.ui.vacancies.VacancyDetailModal
import com.example.ui.viewmodel.AiSummaryUiState
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.ui.viewmodel.RoadmapViewModel
import com.example.util.AppStrings
import kotlinx.coroutines.delay

@Composable
fun ArchiefHubApp(
    viewModel: ArchiefViewModel,
    roadmapViewModel: RoadmapViewModel? = null
) {
    val isSystemDark = isSystemInDarkTheme()
    var currentDestination by remember { mutableStateOf(NavDestination.HOME) }
    var showCountryDialog by remember { mutableStateOf(false) }
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val statusNotice by viewModel.statusNotice.collectAsStateWithLifecycle()

    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val savedIds = remember(savedItems) { savedItems.map { it.id }.toSet() }
    val cloudSyncError by viewModel.cloudSyncError.collectAsStateWithLifecycle()

    val selectedNews by viewModel.selectedNewsItem.collectAsStateWithLifecycle()
    val selectedDossier by viewModel.selectedDossierItem.collectAsStateWithLifecycle()
    val selectedVacancy by viewModel.selectedVacancyItem.collectAsStateWithLifecycle()
    val selectedRecord by viewModel.selectedArchiveRecord.collectAsStateWithLifecycle()
    val pidHealthReports by viewModel.pidHealthReports.collectAsStateWithLifecycle()
    val linkErrorState by viewModel.linkErrorState.collectAsStateWithLifecycle()
    val summaryStates by viewModel.articleSummaryStates.collectAsStateWithLifecycle()
    val isDetectingLocation by viewModel.isDetectingLocation.collectAsStateWithLifecycle()

    val lang = preferences.selectedLanguageCode
    val strings = AppStrings.get(lang)
    val context = LocalContext.current

    BackHandler(enabled = currentDestination != NavDestination.HOME) {
        currentDestination = NavDestination.HOME
    }

    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(2200)
            viewModel.dismissNotice()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp
        val railItems = remember {
            listOf(
                NavDestination.HOME,
                NavDestination.DISCOVER,
                NavDestination.AGENDA,
                NavDestination.COMMUNITY,
                NavDestination.PROFILE,
                NavDestination.ASSISTANT
            )
        }

        Scaffold(
            topBar = {
                ArchiefTopBar(
                    currentDestination = currentDestination,
                    countryCode = preferences.selectedCountryCode,
                    languageCode = lang,
                    isDarkMode = preferences.isDarkMode ?: isSystemDark,
                    onOpenCountryPicker = { showCountryDialog = true },
                    onSelectLanguage = { newLang -> viewModel.setLanguage(newLang) },
                    onToggleTheme = { viewModel.toggleTheme(isSystemDark) },
                    onOpenAssistant = { currentDestination = NavDestination.ASSISTANT },
                    onBack = if (currentDestination == NavDestination.ASSISTANT) {
                        { currentDestination = NavDestination.HOME }
                    } else null,
                    title = if (currentDestination == NavDestination.ASSISTANT) strings.navAssistant else null
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    ArchiefBottomBar(
                        currentDestination = currentDestination,
                        onNavigate = { dest -> currentDestination = dest },
                        languageCode = lang
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                cloudSyncError?.let { errorMsg ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("cloud_sync_error_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearCloudSyncError() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_dismiss_cloud_error")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.dismiss,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            railItems.forEach { dest ->
                                val isSelected = currentDestination == dest
                                val label = dest.localizedLabel(lang)
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { currentDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        AdaptiveText(
                                            text = label,
                                            maxLines = 2,
                                            minFontSize = 9.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                        VerticalDivider(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .then(if (useNavigationRail) Modifier.widthIn(max = 760.dp) else Modifier)
                        .then(if (currentDestination == NavDestination.ASSISTANT) Modifier.imePadding() else Modifier)

                    Box(modifier = contentModifier) {
                        when (currentDestination) {
                            NavDestination.HOME -> {
                                HomeScreen(
                                    viewModel = viewModel,
                                    onNavigateToDiscovery = { initialQuery ->
                                        if (initialQuery != null) viewModel.setSearchQuery(initialQuery)
                                        currentDestination = NavDestination.DISCOVER
                                    },
                                    onOpenNewsDetail = { item -> viewModel.selectNewsItem(item) },
                                    onOpenDossierDetail = { dossier -> viewModel.selectDossierItem(dossier) },
                                    onOpenAssistant = { currentDestination = NavDestination.ASSISTANT },
                                    onOpenCountryPicker = { showCountryDialog = true }
                                )
                            }

                            NavDestination.DISCOVER -> {
                                DiscoveryScreen(
                                    viewModel = viewModel,
                                    onOpenNewsDetail = { item -> viewModel.selectNewsItem(item) },
                                    onOpenDossierDetail = { dossier -> viewModel.selectDossierItem(dossier) },
                                    roadmapViewModel = roadmapViewModel
                                )
                            }

                            NavDestination.AGENDA -> {
                                AgendaScreen(viewModel = viewModel)
                            }

                            NavDestination.COMMUNITY -> {
                                CommunityScreen(viewModel = viewModel)
                            }

                            NavDestination.PROFILE -> {
                                ProfileScreen(
                                    viewModel = viewModel,
                                    onOpenCountryPicker = { showCountryDialog = true },
                                    roadmapViewModel = roadmapViewModel
                                )
                            }

                            NavDestination.ASSISTANT -> {
                                AssistantScreen(viewModel = viewModel)
                            }
                        }
                    }
                    }
                }
            }
        }

        BackHandler(
            enabled = linkErrorState != null ||
                showCountryDialog ||
                selectedNews != null ||
                selectedDossier != null ||
                selectedVacancy != null ||
                selectedRecord != null
        ) {
            when {
                linkErrorState != null -> viewModel.dismissLinkError()
                showCountryDialog -> showCountryDialog = false
                selectedNews != null -> viewModel.selectNewsItem(null)
                selectedDossier != null -> viewModel.selectDossierItem(null)
                selectedVacancy != null -> viewModel.selectVacancyItem(null)
                selectedRecord != null -> viewModel.selectArchiveRecord(null)
            }
        }

        if (showCountryDialog) {
            CountryPickerDialog(
                currentCountryCode = preferences.selectedCountryCode,
                languageCode = lang,
                onSelectCountry = { code ->
                    viewModel.setCountry(code)
                    showCountryDialog = false
                },
                onDismiss = { showCountryDialog = false },
                hasPreviouslyRequestedLocation = preferences.hasRequestedLocationPermission,
                isDetectingLocation = isDetectingLocation,
                statusNotice = statusNotice,
                onMarkLocationPermissionRequested = { viewModel.markLocationPermissionRequested() },
                onDetectRegion = { viewModel.detectDeviceRegion(context) },
                onSettingsLaunchFailed = { viewModel.postNotice(strings.settingsUnavailableNotice) }
            )
        }

        selectedNews?.let { news ->
            val isSaved = savedIds.contains(news.id)
            NewsDetailDialog(
                newsItem = news,
                isSaved = isSaved,
                languageCode = lang,
                summaryState = summaryStates[news.id] ?: AiSummaryUiState.Idle,
                onRequestSummary = { force -> viewModel.requestArticleSummary(news, forceRefresh = force) },
                onToggleSave = { viewModel.toggleSaveNews(news, isSaved) },
                onOpenUrl = { url -> viewModel.openSecureLink(context, url) },
                statusNotice = statusNotice,
                onShareFailed = { viewModel.postNotice(strings.shareUnavailableNotice) },
                onDismiss = { viewModel.selectNewsItem(null) }
            )
        }

        selectedDossier?.let { dossier ->
            val isSaved = savedIds.contains(dossier.id)
            DossierDetailDialog(
                dossier = dossier,
                isSaved = isSaved,
                languageCode = lang,
                onToggleSave = { viewModel.toggleSaveDossier(dossier, isSaved) },
                onOpenUrl = { url -> viewModel.openSecureLink(context, url) },
                statusNotice = statusNotice,
                onShareFailed = { viewModel.postNotice(strings.shareUnavailableNotice) },
                onDismiss = { viewModel.selectDossierItem(null) }
            )
        }

        selectedVacancy?.let { vacancy ->
            val isSaved = savedIds.contains(vacancy.id)
            VacancyDetailModal(
                vacancy = vacancy,
                isSaved = isSaved,
                languageCode = lang,
                onToggleSave = { viewModel.toggleSaveVacancy(vacancy, isSaved) },
                onOpenUrl = { url -> viewModel.openSecureLink(context, url) },
                statusNotice = statusNotice,
                onShareFailed = { viewModel.postNotice(strings.shareUnavailableNotice) },
                onDismiss = { viewModel.selectVacancyItem(null) }
            )
        }

        selectedRecord?.let { record ->
            val isSaved = savedIds.contains(record.id)
            ArchiveRecordDetailModal(
                record = record,
                isSaved = isSaved,
                languageCode = lang,
                pidHealthReport = pidHealthReports[record.id],
                onRefreshPid = { viewModel.verifyArchiveRecordPid(record, forceRefresh = true) },
                onToggleSave = { viewModel.toggleSaveArchiveRecord(record, isSaved) },
                onOpenLink = { viewModel.openSecureLink(context, record.persistentUrl) },
                statusNotice = statusNotice,
                onShareFailed = { viewModel.postNotice(strings.shareUnavailableNotice) },
                onDismiss = { viewModel.selectArchiveRecord(null) }
            )
        }

        linkErrorState?.let { errorState ->
            ArchiefLinkErrorDialog(
                errorState = errorState,
                languageCode = lang,
                onDismiss = { viewModel.dismissLinkError() },
                onOpenFallback = { fallbackUrl ->
                    viewModel.openSecureLinkDirect(context, fallbackUrl)
                    viewModel.dismissLinkError()
                },
                onForceOpen = { originalUrl ->
                    viewModel.openSecureLinkDirect(context, originalUrl)
                    viewModel.dismissLinkError()
                },
                onReportBroken = { url ->
                    viewModel.reportBrokenLink(url)
                },
                statusNotice = statusNotice,
                onCopySuccess = {
                    viewModel.postNotice(strings.linkCopiedNotice)
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 10.dp)
                .zIndex(9999f),
            contentAlignment = Alignment.TopCenter
        ) {
            if (selectedNews == null && selectedDossier == null && selectedVacancy == null && selectedRecord == null && linkErrorState == null && !showCountryDialog) {
                ArchiefToastBanner(message = statusNotice)
            }
        }
    }
}
