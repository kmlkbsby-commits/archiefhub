package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.Country
import com.example.data.model.DossierItem
import com.example.data.model.NewsItem
import com.example.domain.focus.FocusModeHelper
import com.example.ui.components.LocationPermissionActionCard
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.SourceRightsBadge
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.keyboardScrollable
import com.example.ui.theme.ArchiveNavy
import com.example.ui.theme.EditorialSerifFontFamily
import com.example.ui.theme.HeritageGold
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.theme.HeritageGoldLight
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings
import com.example.util.LocationPermissionState
import com.example.util.LocationRegionHelper
import com.example.util.isContentNew

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: ArchiefViewModel,
    onNavigateToDiscovery: (String?) -> Unit,
    onOpenNewsDetail: (NewsItem) -> Unit,
    onOpenDossierDetail: (DossierItem) -> Unit,
    onOpenAssistant: () -> Unit = {},
    modifier: Modifier = Modifier,
    onOpenCountryPicker: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val newsList by viewModel.newsItems.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val lastUpdatedText by viewModel.lastUpdatedText.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val recentlyViewed by viewModel.recentlyViewed.collectAsStateWithLifecycle()
    val showHomePartnerBanner by viewModel.showHomePartnerBanner.collectAsStateWithLifecycle()
    val vacancies by viewModel.vacancies.collectAsStateWithLifecycle()
    val isDetectingLocation by viewModel.isDetectingLocation.collectAsStateWithLifecycle()

    val lang = userPrefs.selectedLanguageCode
    val strings = AppStrings.get(lang)
    val savedIds = remember(savedItems) { savedItems.map { it.id }.toSet() }
    val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var homeLocationState by remember(userPrefs.hasRequestedLocationPermission) {
        mutableStateOf(
            LocationRegionHelper.evaluateLocationState(
                context = context,
                wasPreviouslyRequested = userPrefs.hasRequestedLocationPermission
            )
        )
    }

    DisposableEffect(lifecycleOwner, userPrefs.hasRequestedLocationPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                homeLocationState = LocationRegionHelper.evaluateLocationState(
                    context = context,
                    wasPreviouslyRequested = userPrefs.hasRequestedLocationPermission
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val currentCountry = userPrefs.selectedCountryCode.uppercase()
    val regionalCountryObj = remember(currentCountry) {
        Country.ALL.find { it.code == currentCountry } ?: Country.ALL.first()
    }
    val regionalTitle = "${strings.regionalNewsPrefix} ${Country.localizedName(regionalCountryObj.code, lang)}"
    val regionalFlag = "${regionalCountryObj.flag} ${regionalCountryObj.code}"
    val isFocusFiltering = FocusModeHelper.isFocusFilteringActive(
        focusModeEnabled = userPrefs.focusModeEnabled,
        selectedTopics = userPrefs.focusTopics
    )
    val isQuietHoursNow = remember(userPrefs.quietHoursEnabled) {
        FocusModeHelper.shouldDeferBackgroundSync(userPrefs.quietHoursEnabled)
    }
    val effectiveNewsList = remember(newsList, userPrefs.focusModeEnabled, userPrefs.focusTopics) {
        FocusModeHelper.filterNewsByFocus(
            items = newsList,
            focusModeEnabled = userPrefs.focusModeEnabled,
            selectedTopics = userPrefs.focusTopics
        )
    }
    val regionalFilterList = remember(effectiveNewsList, currentCountry) {
        if (currentCountry == "INT") {
            effectiveNewsList.filter { it.countryCode == "NL" }
        } else {
            effectiveNewsList.filter { it.countryCode == currentCountry }
        }
    }
    val primaryNews = remember(regionalFilterList, effectiveNewsList, isFocusFiltering) {
        if (regionalFilterList.isNotEmpty()) {
            regionalFilterList.take(3)
        } else if (isFocusFiltering) {
            effectiveNewsList.take(3)
        } else {
            effectiveNewsList.filter { it.countryCode == "NL" }.take(3)
        }
    }
    val intlNews = remember(effectiveNewsList) {
        effectiveNewsList.filter { it.countryCode == "INT" }.take(3)
    }
    val topicOfTheDay = remember(userPrefs.focusModeEnabled, userPrefs.focusTopics) {
        val focusedDossiers = FocusModeHelper.filterDossiersByFocus(
            dossiers = viewModel.repository.allDossiers,
            focusModeEnabled = userPrefs.focusModeEnabled,
            selectedTopics = userPrefs.focusTopics
        )
        focusedDossiers.firstOrNull() ?: viewModel.repository.topicOfTheDay
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxSize()
            .keyboardScrollable(listState, coroutineScope)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isOnline) {
                OfflineNoticeBanner(
                    isOffline = true,
                    lastUpdatedText = lastUpdatedText,
                    languageCode = lang
                )
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refreshArchiveData() },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .adaptiveScroll(listState, coroutineScope)
                        .testTag("home_screen_lazy_column"),
                    contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Slim Single-Line Search Pill + Single Horizontal Control Strip
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                                shape = RoundedCornerShape(26.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable { onNavigateToDiscovery(null) }
                                    .testTag("home_search_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = strings.discoverTitle,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = strings.searchHintHome,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = userPrefs.focusModeEnabled,
                                    onClick = { viewModel.setFocusModeEnabled(!userPrefs.focusModeEnabled) },
                                    shape = RoundedCornerShape(20.dp),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.CenterFocusStrong,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (userPrefs.focusModeEnabled) {
                                                strings.focusFaq.focusModeActiveBadge
                                            } else {
                                                strings.focusFaq.focusModeTitle
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("btn_toggle_focus_mode")
                                )

                                if (isQuietHoursNow) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .semantics {
                                                contentDescription = strings.focusFaq.quietHoursActiveBadge
                                            }
                                            .testTag("quiet_hours_active_badge")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.NotificationsOff,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "22:00–07:00",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = { viewModel.refreshArchiveData() },
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("btn_home_refresh")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = strings.retry,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = if (isOnline) lastUpdatedText else strings.offlineNotice,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = userPrefs.focusModeEnabled,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_focus_topics_panel")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = strings.focusFaq.focusSelectTopicsHint,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            FocusModeHelper.SUPPORTED_TOPICS.forEachIndexed { index, topic ->
                                                val selected = userPrefs.focusTopics.contains(topic)
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { viewModel.toggleFocusTopic(topic) },
                                                    label = {
                                                        Text(
                                                            text = strings.localizeCategory(topic),
                                                            style = MaterialTheme.typography.labelMedium
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .testTag("focus_topic_chip_$index")
                                                )
                                            }
                                        }
                                        if (userPrefs.focusTopics.isNotEmpty()) {
                                            TextButton(
                                                onClick = { viewModel.clearFocusTopics() },
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("btn_clear_focus_topics")
                                            ) {
                                                Text(strings.focusFaq.focusClearTopicsBtn)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Editorial Hero Feature Card: Thema van de Dag
                    item {
                        val heroBrush = remember(isDarkSurface) {
                            if (isDarkSurface) {
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF1F2D42), Color(0xFF151F2E))
                                )
                            } else {
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFF6F0E4))
                                )
                            }
                        }
                        val heroBorderColor = if (isDarkSurface) {
                            HeritageGold.copy(alpha = 0.36f)
                        } else {
                            ArchiveNavy.copy(alpha = 0.14f)
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, heroBorderColor),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(brush = heroBrush, shape = RoundedCornerShape(18.dp))
                                .clickable { onOpenDossierDetail(topicOfTheDay) }
                                .testTag("topic_of_the_day_card")
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(13.dp)
                                            .background(HeritageGold, RoundedCornerShape(2.dp))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.topicOfTheDayBadge.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp
                                        ),
                                        color = if (isDarkSurface) HeritageGoldLight else HeritageGoldDark
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = topicOfTheDay.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = EditorialSerifFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp,
                                        lineHeight = 28.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = topicOfTheDay.subtitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.5.sp,
                                        lineHeight = 21.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(16.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${strings.verifiedCheckPrefix} ${topicOfTheDay.expertReviewer}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isDarkSurface) HeritageGoldLight.copy(alpha = 0.9f) else HeritageGoldDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = strings.readDossier,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Recently Viewed Strip (compact editorial shelf)
                    if (recentlyViewed.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.recentlyViewedTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    TextButton(
                                        onClick = { viewModel.clearRecentlyViewed() },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("btn_clear_recently_viewed")
                                    ) {
                                        Text(strings.clearAll, style = MaterialTheme.typography.labelSmall)
                                    }
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(recentlyViewed, key = { it.id }) { recent ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .widthIn(min = 188.dp, max = 236.dp)
                                                .clickable {
                                                    when (recent.itemType) {
                                                        "NEWS" -> newsList.find { it.id == recent.id }?.let(onOpenNewsDetail)
                                                        "DOSSIER" -> viewModel.repository.allDossiers.find { it.id == recent.id }?.let(onOpenDossierDetail)
                                                        "RECORD", "ARCHIVE_RECORD" -> viewModel.repository.archiveRecords.find { it.id == recent.id }?.let { viewModel.selectArchiveRecord(it) }
                                                        "VACANCY" -> vacancies.find { it.id == recent.id }?.let { viewModel.selectVacancyItem(it) }
                                                    }
                                                }
                                                .testTag("recent_item_${recent.id}")
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                val typeBadge = when (recent.itemType) {
                                                    "DOSSIER" -> strings.tabDossiers
                                                    "EVENT" -> strings.navAgenda
                                                    "RECORD", "ARCHIVE_RECORD" -> strings.tabCatalogs
                                                    "VACANCY" -> strings.tabVacancies
                                                    else -> strings.tabNews
                                                }
                                                Text(
                                                    text = typeBadge.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = HeritageGoldDark
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = recent.title,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = recent.sourceName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Location Permission Call-To-Action if previously denied or disabled
                    if (userPrefs.hasRequestedLocationPermission &&
                        (homeLocationState == LocationPermissionState.DENIED_CAN_RETRY ||
                            homeLocationState == LocationPermissionState.DENIED_PERMANENTLY ||
                            homeLocationState == LocationPermissionState.SERVICES_DISABLED)
                    ) {
                        item {
                            LocationPermissionActionCard(
                                languageCode = lang,
                                hasPreviouslyRequested = userPrefs.hasRequestedLocationPermission,
                                isDetecting = isDetectingLocation,
                                onMarkPermissionRequested = { viewModel.markLocationPermissionRequested() },
                                onDetectRegion = { viewModel.detectDeviceRegion(context) },
                                onSettingsLaunchFailed = { viewModel.postNotice(strings.settingsUnavailableNotice) }
                            )
                        }
                    }

                    // 5. Section: Regional News (completely unobstructed by any bottom FAB)
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = regionalTitle,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = EditorialSerifFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f, fill = false),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = onOpenCountryPicker,
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("home_regional_flag_picker")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = regionalFlag,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    if (isFocusFiltering && primaryNews.isEmpty() && intlNews.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_focus_empty_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = strings.focusFaq.focusEmptyNewsTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = strings.focusFaq.focusEmptyNewsSubtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = { viewModel.clearFocusTopics() },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("btn_reset_focus_filters")
                                    ) {
                                        Text(strings.focusFaq.focusClearTopicsBtn)
                                    }
                                }
                            }
                        }
                    } else {
                        items(primaryNews, key = { it.id }) { newsItem ->
                            CleanNewsCard(
                                newsItem = newsItem,
                                isSaved = savedIds.contains(newsItem.id),
                                languageCode = lang,
                                onToggleSave = { viewModel.toggleSaveNews(newsItem, savedIds.contains(newsItem.id)) },
                                onClick = { onOpenNewsDetail(newsItem) }
                            )
                        }

                        // 6. Dismissible Gelders Archief Partner Card (compact spotlight below primary news)
                        if (showHomePartnerBanner) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("home_gelders_archief_ad_card")
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            Image(
                                                painter = painterResource(id = R.drawable.img_gelders_archief_banner),
                                                contentDescription = strings.partnerSpotlightTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(108.dp)
                                            )
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(10.dp)
                                            ) {
                                                Text(
                                                    text = strings.partnerSpotlightBadge,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Text(
                                                text = strings.partnerSpotlightTitle,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = EditorialSerifFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = strings.partnerSpotlightSubtitle,
                                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = { viewModel.openSecureLink(context, "https://www.geldersarchief.nl/") },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .testTag("btn_visit_gelders_archief_home")
                                                ) {
                                                    Text(strings.visitPartner)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                                }
                                                OutlinedButton(
                                                    onClick = { viewModel.dismissHomePartnerBanner() },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .testTag("btn_dismiss_home_partner")
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = strings.dismiss, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(strings.dismiss)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (intlNews.isNotEmpty()) {
                            // 7. Section: International
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = strings.internationalNewsHeader,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = EditorialSerifFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 21.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f, fill = false),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "🌍 INT",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            items(intlNews, key = { it.id }) { newsItem ->
                                CleanNewsCard(
                                    newsItem = newsItem,
                                    isSaved = savedIds.contains(newsItem.id),
                                    languageCode = lang,
                                    onToggleSave = { viewModel.toggleSaveNews(newsItem, savedIds.contains(newsItem.id)) },
                                    onClick = { onOpenNewsDetail(newsItem) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CleanNewsCard(
    newsItem: NewsItem,
    isSaved: Boolean,
    languageCode: String = "nl",
    onToggleSave: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = AppStrings.get(languageCode)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("news_card_${newsItem.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            SourceRightsBadge(
                sourceName = newsItem.sourceName,
                dateDisplay = newsItem.publishedDate,
                category = newsItem.category,
                isNew = isContentNew(newsItem.publishedEpochMillis),
                languageCode = languageCode
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = newsItem.title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = EditorialSerifFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.5.sp,
                    lineHeight = 25.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = newsItem.summary,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${newsItem.readTimeMinutes} ${strings.minReadSuffix}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_save_news_${newsItem.id}")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isSaved) strings.saved else strings.save,
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = strings.readMore,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
