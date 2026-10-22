package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.ui.agenda.AgendaScreen
import com.example.ui.assistant.AssistantScreen
import com.example.ui.community.CommunityScreen
import com.example.ui.components.ArchiefBottomBar
import com.example.ui.components.ArchiefTopBar
import com.example.ui.components.CountryPickerDialog
import com.example.ui.detail.DossierDetailDialog
import com.example.ui.detail.NewsDetailDialog
import com.example.ui.discovery.DiscoveryScreen
import com.example.ui.home.HomeScreen
import com.example.ui.navigation.NavDestination
import com.example.ui.profile.ProfileScreen
import com.example.ui.viewmodel.ArchiefViewModel

@Composable
fun ArchiefHubApp(viewModel: ArchiefViewModel) {
    var currentDestination by remember { mutableStateOf(NavDestination.HOME) }
    var showCountryDialog by remember { mutableStateOf(false) }
    val preferences by viewModel.userPreferences.collectAsState()
    val statusNotice by viewModel.statusNotice.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val savedItems by viewModel.savedItems.collectAsState()
    val savedIds = savedItems.map { it.id }.toSet()

    val selectedNews by viewModel.selectedNewsItem.collectAsState()
    val selectedDossier by viewModel.selectedDossierItem.collectAsState()

    // Handle Back button to return to Home
    BackHandler(enabled = currentDestination != NavDestination.HOME) {
        currentDestination = NavDestination.HOME
    }

    // Status Notice Snackbar
    LaunchedEffect(statusNotice) {
        statusNotice?.let { notice ->
            snackbarHostState.showSnackbar(notice)
            viewModel.dismissNotice()
        }
    }

    Scaffold(
        topBar = {
            ArchiefTopBar(
                currentDestination = currentDestination,
                countryCode = preferences.selectedCountryCode,
                languageCode = preferences.selectedLanguageCode,
                isDarkMode = preferences.isDarkMode ?: false,
                onOpenCountryPicker = { showCountryDialog = true },
                onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
                onToggleTheme = { viewModel.toggleTheme() },
                onOpenAssistant = { currentDestination = NavDestination.ASSISTANT },
                onBack = if (currentDestination == NavDestination.ASSISTANT) {
                    { currentDestination = NavDestination.HOME }
                } else null,
                title = if (currentDestination == NavDestination.ASSISTANT) "Archief-Assistent" else null
            )
        },
        bottomBar = {
            ArchiefBottomBar(
                currentDestination = currentDestination,
                onNavigate = { dest -> currentDestination = dest },
                languageCode = preferences.selectedLanguageCode
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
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
                        onOpenAssistant = { currentDestination = NavDestination.ASSISTANT }
                    )
                }

                NavDestination.DISCOVER -> {
                    DiscoveryScreen(
                        viewModel = viewModel,
                        onOpenNewsDetail = { item -> viewModel.selectNewsItem(item) },
                        onOpenDossierDetail = { dossier -> viewModel.selectDossierItem(dossier) }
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
                        onOpenCountryPicker = { showCountryDialog = true }
                    )
                }

                NavDestination.ASSISTANT -> {
                    AssistantScreen(viewModel = viewModel)
                }
            }
        }
    }

    // Country Picker Modal
    if (showCountryDialog) {
        CountryPickerDialog(
            currentCountryCode = preferences.selectedCountryCode,
            onSelectCountry = { code ->
                viewModel.setCountry(code)
                showCountryDialog = false
            },
            onDismiss = { showCountryDialog = false }
        )
    }

    // News Detail Modal
    selectedNews?.let { news ->
        val isSaved = savedIds.contains(news.id)
        NewsDetailDialog(
            newsItem = news,
            isSaved = isSaved,
            onToggleSave = { viewModel.toggleSaveNews(news, isSaved) },
            onDismiss = { viewModel.selectNewsItem(null) }
        )
    }

    // Dossier Detail Modal
    selectedDossier?.let { dossier ->
        val isSaved = savedIds.contains(dossier.id)
        DossierDetailDialog(
            dossier = dossier,
            isSaved = isSaved,
            onToggleSave = { viewModel.toggleSaveDossier(dossier, isSaved) },
            onDismiss = { viewModel.selectDossierItem(null) }
        )
    }
}
