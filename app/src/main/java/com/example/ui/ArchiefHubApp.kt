package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.ui.agenda.AgendaScreen
import com.example.ui.assistant.AssistantScreen
import com.example.ui.community.CommunityScreen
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
import com.example.ui.theme.HeritageGold
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.vacancies.VacancyDetailModal
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings
import com.example.util.link.LinkSecurityManager
import kotlinx.coroutines.delay

@Composable
fun ArchiefHubApp(viewModel: ArchiefViewModel) {
    val isSystemDark = isSystemInDarkTheme()
    var currentDestination by remember { mutableStateOf(NavDestination.HOME) }
    var showCountryDialog by remember { mutableStateOf(false) }
    val preferences by viewModel.userPreferences.collectAsState()
    val statusNotice by viewModel.statusNotice.collectAsState()

    val savedItems by viewModel.savedItems.collectAsState()
    val savedIds = savedItems.map { it.id }.toSet()

    val selectedNews by viewModel.selectedNewsItem.collectAsState()
    val selectedDossier by viewModel.selectedDossierItem.collectAsState()
    val selectedVacancy by viewModel.selectedVacancyItem.collectAsState()
    val selectedRecord by viewModel.selectedArchiveRecord.collectAsState()
    val linkErrorState by viewModel.linkErrorState.collectAsState()
    val isCheckingLink by viewModel.isCheckingLink.collectAsState()
    val showLaunchAd by viewModel.showLaunchAd.collectAsState()
    val strings = AppStrings.get(preferences.selectedLanguageCode)

    // Handle Back button to return to Home
    BackHandler(enabled = currentDestination != NavDestination.HOME) {
        currentDestination = NavDestination.HOME
    }

    // Status Notice Auto-Dismiss (1.8 seconds)
    LaunchedEffect(statusNotice) {
        if (statusNotice != null) {
            delay(1800)
            viewModel.dismissNotice()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                ArchiefTopBar(
                    currentDestination = currentDestination,
                    countryCode = preferences.selectedCountryCode,
                    languageCode = preferences.selectedLanguageCode,
                    isDarkMode = preferences.isDarkMode ?: isSystemDark,
                    onOpenCountryPicker = { showCountryDialog = true },
                    onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
                    onToggleTheme = { viewModel.toggleTheme(isSystemDark) },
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
            }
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
                statusNotice = statusNotice,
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
                statusNotice = statusNotice,
                onDismiss = { viewModel.selectDossierItem(null) }
            )
        }

        // Vacancy Detail Modal
        selectedVacancy?.let { vacancy ->
            val isSaved = savedIds.contains(vacancy.id)
            VacancyDetailModal(
                vacancy = vacancy,
                isSaved = isSaved,
                onToggleSave = { viewModel.toggleSaveVacancy(vacancy, isSaved) },
                statusNotice = statusNotice,
                onDismiss = { viewModel.selectVacancyItem(null) }
            )
        }

        // Archive Record Detail Modal
        val context = LocalContext.current
        selectedRecord?.let { record ->
            val isSaved = savedIds.contains(record.id)
            ArchiveRecordDetailModal(
                record = record,
                isSaved = isSaved,
                onToggleSave = { viewModel.toggleSaveArchiveRecord(record, isSaved) },
                onOpenLink = {
                    viewModel.openSecureLink(context, record.persistentUrl)
                },
                statusNotice = statusNotice,
                onDismiss = { viewModel.selectArchiveRecord(null) }
            )
        }

        // Smart 404 & Broken Link Fallback Modal
        linkErrorState?.let { errorState ->
            ArchiefLinkErrorDialog(
                errorState = errorState,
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
                }
            )
        }

        // Global Top-Level Toast / Notification Overlay (Highest Z-Index)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 10.dp)
                .zIndex(9999f),
            contentAlignment = Alignment.TopCenter
        ) {
            if (selectedNews == null && selectedDossier == null && selectedVacancy == null && selectedRecord == null && !showCountryDialog && !showLaunchAd) {
                ArchiefToastBanner(message = statusNotice)
            }
        }

        // 3-Second Skippable Gelders Archief Partner Launch Spotlight
        if (showLaunchAd) {
            GeldersArchiefLaunchSpotlight(
                skipLabel = strings.skipAd,
                visitLabel = strings.visitPartner,
                onSkip = { viewModel.dismissLaunchAd() },
                onVisit = {
                    viewModel.dismissLaunchAd()
                    viewModel.openSecureLink(context, "https://www.geldersarchief.nl/")
                }
            )
        }
    }
}

@Composable
private fun GeldersArchiefLaunchSpotlight(
    skipLabel: String,
    visitLabel: String,
    onSkip: () -> Unit,
    onVisit: () -> Unit
) {
    var secondsLeft by remember { mutableIntStateOf(3) }

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
        onSkip()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF071A30).copy(alpha = 0.96f))
            .statusBarsPadding()
            .padding(24.dp)
            .zIndex(9998f)
            .testTag("gelders_archief_launch_ad"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.img_archiefhub_emblem),
                        contentDescription = "ArchiefHub Emblem",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ArchiefHub",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "PARTNER SPOTLIGHT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = HeritageGold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onSkip,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("btn_skip_ad_splash")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$skipLabel (${secondsLeft}s)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (3 - secondsLeft).coerceIn(0, 3) / 3f },
                color = HeritageGold,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_gelders_archief_banner),
                        contentDescription = "Gelders Archief Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = HeritageGoldDark.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "REGIONAAL HISTORISCH CENTRUM • ARNHEM",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = HeritageGoldDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "Gelders Archief",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ruim 38 kilometer aan Gelderse geschiedenis vanaf de 9e eeuw. Raadpleeg aktes, kaarten en charters via de officiële studiezaal en collectieportal.",
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Westervoortsedijk 67-D, 6827 AT Arnhem • geldersarchief.nl",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onVisit,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_visit_gelders_archief_splash")
                        ) {
                            Text(
                                text = visitLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
