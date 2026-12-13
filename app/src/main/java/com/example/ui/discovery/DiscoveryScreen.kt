package com.example.ui.discovery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.example.domain.oai.OaiEndpointConfig
import com.example.domain.oai.OaiHarvestUiState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ArchiveRecord
import com.example.data.model.DossierItem
import com.example.data.model.NewsItem
import com.example.ui.components.ArchiefPillTabRow
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.keyboardScrollable
import com.example.ui.components.searchKeyboardNavigation
import com.example.ui.heritage.HeritageDirectoryModal
import com.example.ui.home.CleanNewsCard
import com.example.ui.theme.EditorialSerifFontFamily
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.vacancies.VacancyCard
import com.example.ui.roadmap.map.ArchiveMapDialog
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.ui.viewmodel.RoadmapViewModel
import com.example.util.AppStrings
import com.example.util.RoadmapStringsRegistry
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoveryScreen(
    viewModel: ArchiefViewModel,
    onOpenNewsDetail: (NewsItem) -> Unit,
    onOpenDossierDetail: (DossierItem) -> Unit,
    modifier: Modifier = Modifier,
    roadmapViewModel: RoadmapViewModel? = null
) {
    val context = LocalContext.current
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val lang = preferences.selectedLanguageCode
    val strings = AppStrings.get(lang)
    val rStrings = RoadmapStringsRegistry.get(lang)
    val activeRoadmapVm = roadmapViewModel ?: remember(context) {
        RoadmapViewModel.createForTest(context.applicationContext as android.app.Application)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(strings.tabNews, strings.tabDossiers, strings.tabCatalogs, strings.tabVacancies)
    var showHeritageModal by remember { mutableStateOf(false) }
    var showArchiveMapModal by remember { mutableStateOf(false) }

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val selectedVacancyFilter by viewModel.vacancyFilter.collectAsStateWithLifecycle()
    val vacancies by viewModel.vacancies.collectAsStateWithLifecycle()
    val heritageOrgs = viewModel.heritageOrganizations
    val selectedProvince by viewModel.heritageProvinceFilter.collectAsStateWithLifecycle()

    val newsList by viewModel.newsItems.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val lastUpdatedText by viewModel.lastUpdatedText.collectAsStateWithLifecycle()
    val savedIds = remember(savedItems) { savedItems.map { it.id }.toSet() }

    val oaiEndpoints by viewModel.oaiEndpoints.collectAsStateWithLifecycle()
    val selectedOaiEndpoint by viewModel.selectedOaiEndpoint.collectAsStateWithLifecycle()
    val oaiHarvestState by viewModel.oaiHarvestState.collectAsStateWithLifecycle()
    var showAddOaiDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedTab != 0 && !showHeritageModal && !showAddOaiDialog && !showArchiveMapModal) {
        selectedTab = 0
    }

    val newsListState = rememberLazyListState()
    val dossiersListState = rememberLazyListState()
    val recordsListState = rememberLazyListState()
    val vacanciesListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val categories = listOf(
        "ALL",
        "Wetgeving & Beleid",
        "AI & OCR/HTR",
        "Digitaal Bewaren",
        "Metadata & Linked Data",
        "Standaarden & Beleid",
        "Digitalisering"
    )
    val vacancyFilterKeys = listOf("ALL", "Permanent", "Temp", "Internship")

    val isAllCategories = selectedCategory == "ALL" || selectedCategory == "Alle"
    val filteredNews = remember(newsList, selectedCategory, isAllCategories, searchQuery) {
        newsList.filter { item ->
            val matchesCategory = isAllCategories || item.category.equals(selectedCategory, ignoreCase = true)
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.summary.contains(searchQuery, ignoreCase = true) ||
                item.sourceName.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }

    val allDossiers = viewModel.repository.allDossiers
    val filteredDossiers = remember(allDossiers, searchQuery) {
        allDossiers.filter { dossier ->
            searchQuery.isBlank() ||
                dossier.title.contains(searchQuery, ignoreCase = true) ||
                dossier.summary.contains(searchQuery, ignoreCase = true)
        }
    }

    val allArchiveRecords = viewModel.repository.archiveRecords
    val filteredRecords = remember(allArchiveRecords, searchQuery) {
        allArchiveRecords.filter { record ->
            searchQuery.isBlank() ||
                record.title.contains(searchQuery, ignoreCase = true) ||
                record.institution.contains(searchQuery, ignoreCase = true) ||
                record.collectionName.contains(searchQuery, ignoreCase = true) ||
                record.description.contains(searchQuery, ignoreCase = true)
        }
    }

    val isAllVacancies = selectedVacancyFilter == "ALL" || selectedVacancyFilter == "Alle"
    val filteredVacancies = remember(vacancies, selectedVacancyFilter, searchQuery) {
        vacancies.filter { vac ->
            val matchesType = when (selectedVacancyFilter) {
                "ALL", "Alle" -> true
                "Permanent", "Vast" -> vac.employmentType.contains("Vast", ignoreCase = true) ||
                    vac.employmentType.contains("Permanent", ignoreCase = true)
                "Temp", "Tijdelijk" -> vac.employmentType.contains("Tijdelijk", ignoreCase = true) ||
                    vac.employmentType.contains("Temp", ignoreCase = true) ||
                    vac.employmentType.contains("Fixed", ignoreCase = true)
                "Internship", "Stage" -> vac.isInternship || vac.employmentType.contains("Stage", ignoreCase = true) ||
                    vac.employmentType.contains("Internship", ignoreCase = true)
                else -> vac.employmentType.contains(selectedVacancyFilter, ignoreCase = true)
            }
            val matchesSearch = searchQuery.isBlank() ||
                vac.title.contains(searchQuery, ignoreCase = true) ||
                vac.organization.contains(searchQuery, ignoreCase = true) ||
                vac.location.contains(searchQuery, ignoreCase = true) ||
                vac.summary.contains(searchQuery, ignoreCase = true)
            matchesType && matchesSearch
        }
    }

    val focusManager = LocalFocusManager.current
    val activeListState = when (selectedTab) {
        0 -> newsListState
        1 -> dossiersListState
        2 -> recordsListState
        else -> vacanciesListState
    }

    var showCategoryMenu by remember { mutableStateOf(false) }
    var showVacancyMenu by remember { mutableStateOf(false) }

    fun vacancyFilterLabel(key: String): String = when (key) {
        "ALL", "Alle" -> strings.vacancyFilterAll
        "Permanent", "Vast" -> strings.vacancyFilterPermanent
        "Temp", "Tijdelijk" -> strings.vacancyFilterTemp
        "Internship", "Stage" -> strings.vacancyFilterInternship
        else -> key
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .keyboardScrollable(activeListState, coroutineScope)
            .testTag("discovery_screen")
    ) {
        if (!isOnline) {
            OfflineNoticeBanner(
                isOffline = true,
                lastUpdatedText = lastUpdatedText,
                languageCode = lang
            )
        }

        ArchiefPillTabRow(
            items = tabs.indices.toList(),
            selectedIndex = selectedTab,
            labelFor = { index -> tabs[index] },
            tagFor = { index, _ -> "discovery_tab_$index" },
            onSelect = { index, _ -> selectedTab = index },
            rowTag = "discovery_tab_row",
            compactFit = true
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .searchKeyboardNavigation(
                            focusManager = focusManager,
                            onDown = {
                                coroutineScope.launch { activeListState.scrollBy(220f) }
                            }
                        )
                        .testTag("discovery_search_input"),
                    decorationBox = { innerTextField ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                            shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = 14.dp,
                                        end = if (searchQuery.isNotEmpty()) 2.dp else 14.dp
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = strings.discoverTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = strings.searchHintDiscover,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.setSearchQuery("") },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = strings.clearAll,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                )

                when (selectedTab) {
                    0 -> {
                        Box {
                            Surface(
                                onClick = { showCategoryMenu = true },
                                shape = RoundedCornerShape(26.dp),
                                color = if (!isAllCategories) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (!isAllCategories) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)
                                    }
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .widthIn(max = 132.dp)
                                    .testTag("btn_news_category_filter")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        tint = if (!isAllCategories) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isAllCategories) strings.allCategories else strings.localizeCategory(selectedCategory),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (!isAllCategories) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = if (!isAllCategories) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showCategoryMenu,
                                onDismissRequest = { showCategoryMenu = false }
                            ) {
                                categories.forEach { cat ->
                                    val label = if (cat == "ALL") strings.allCategories else strings.localizeCategory(cat)
                                    val isCurrent = (cat == "ALL" && isAllCategories) || selectedCategory == cat
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            viewModel.setCategoryFilter(cat)
                                            showCategoryMenu = false
                                        },
                                        leadingIcon = {
                                            if (isCurrent) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    3 -> {
                        Box {
                            Surface(
                                onClick = { showVacancyMenu = true },
                                shape = RoundedCornerShape(26.dp),
                                color = if (!isAllVacancies) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (!isAllVacancies) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)
                                    }
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .widthIn(max = 132.dp)
                                    .testTag("btn_vacancy_filter")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkOutline,
                                        contentDescription = null,
                                        tint = if (!isAllVacancies) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = vacancyFilterLabel(selectedVacancyFilter),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (!isAllVacancies) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = if (!isAllVacancies) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showVacancyMenu,
                                onDismissRequest = { showVacancyMenu = false }
                            ) {
                                vacancyFilterKeys.forEach { key ->
                                    val isCurrent = (key == "ALL" && isAllVacancies) || selectedVacancyFilter == key
                                    DropdownMenuItem(
                                        text = { Text(vacancyFilterLabel(key)) },
                                        onClick = {
                                            viewModel.setVacancyFilter(key)
                                            showVacancyMenu = false
                                        },
                                        leadingIcon = {
                                            if (isCurrent) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        },
                                        modifier = Modifier.testTag("vacancy_filter_$key")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTab == 2) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = { showHeritageModal = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("search_bar_heritage_guide_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.heritageTitle,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    FilledTonalButton(
                        onClick = { showArchiveMapModal = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_open_archive_map")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = rStrings.archiveMapOpenBtn,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        if (selectedTab == 0 && !isAllCategories) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.filteredByPrefix} ${strings.localizeCategory(selectedCategory)} (${filteredNews.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.setCategoryFilter("ALL") },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = strings.clearFilters,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        } else if (selectedTab == 3 && !isAllVacancies) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.filteredByPrefix} ${vacancyFilterLabel(selectedVacancyFilter)} (${filteredVacancies.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.setVacancyFilter("ALL") },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = strings.clearFilters,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (filteredNews.isEmpty()) {
                    EmptyResultsView(
                        message = strings.emptyResults,
                        clearLabel = strings.clearFilters,
                        onClear = {
                            viewModel.setSearchQuery("")
                            viewModel.setCategoryFilter("ALL")
                        }
                    )
                } else {
                    LazyColumn(
                        state = newsListState,
                        contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .adaptiveScroll(newsListState, coroutineScope)
                    ) {
                        items(filteredNews, key = { it.id }) { newsItem ->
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

            1 -> {
                if (filteredDossiers.isEmpty()) {
                    EmptyResultsView(
                        message = strings.emptyResults,
                        clearLabel = strings.clearFilters,
                        onClear = { viewModel.setSearchQuery("") }
                    )
                } else {
                    LazyColumn(
                        state = dossiersListState,
                        contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .adaptiveScroll(dossiersListState, coroutineScope)
                    ) {
                        items(filteredDossiers, key = { it.id }) { dossier ->
                            val isSaved = savedIds.contains(dossier.id)
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenDossierDetail(dossier) }
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                                    ) {
                                        Text(
                                            text = strings.tabDossiers,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = strings.verifiedSourceBadge,
                                            tint = HeritageGoldDark,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "${dossier.expertReviewer}  •  ${dossier.publishedDate}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 12.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = dossier.title,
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
                                        text = dossier.subtitle,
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
                                            text = strings.verifiedCheckPrefix.trimEnd(':'),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HeritageGoldDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { viewModel.toggleSaveDossier(dossier, isSaved) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                                    contentDescription = if (isSaved) strings.saved else strings.save,
                                                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = strings.readDossier,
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
                    }
                }
            }

            2 -> {
                LazyColumn(
                    state = recordsListState,
                    contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .adaptiveScroll(recordsListState, coroutineScope)
                        .testTag("discovery_catalogs_list")
                ) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showHeritageModal = true }
                                .testTag("banner_open_heritage_guide")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalance,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = strings.heritageTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.heritageSubtitle,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = strings.heritageTitle,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.catalogDisclaimer,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item {
                        OaiHarvesterControlCard(
                            endpoints = oaiEndpoints,
                            selectedEndpoint = selectedOaiEndpoint,
                            harvestState = oaiHarvestState,
                            languageCode = lang,
                            onSelectEndpoint = { ep -> viewModel.selectAndHarvestOaiEndpoint(ep) },
                            onSelectFormat = { prefix ->
                                viewModel.selectAndHarvestOaiEndpoint(
                                    endpoint = selectedOaiEndpoint,
                                    metadataPrefix = prefix,
                                    setSpec = (oaiHarvestState as? OaiHarvestUiState.Success)?.activeSetSpec
                                )
                            },
                            onSelectSet = { spec ->
                                viewModel.selectAndHarvestOaiEndpoint(
                                    endpoint = selectedOaiEndpoint,
                                    metadataPrefix = (oaiHarvestState as? OaiHarvestUiState.Success)?.activeMetadataPrefix,
                                    setSpec = spec
                                )
                            },
                            onRemoveCustomEndpoint = { ep -> viewModel.removeCustomOaiEndpoint(ep) },
                            onOpenAddCustom = { showAddOaiDialog = true },
                            onHarvestNow = {
                                viewModel.selectAndHarvestOaiEndpoint(
                                    endpoint = selectedOaiEndpoint,
                                    forceRefresh = true
                                )
                            }
                        )
                    }

                    when (val harvest = oaiHarvestState) {
                        is OaiHarvestUiState.Loading -> {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(12.dp),
                                    border = CardDefaults.outlinedCardBorder(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("oai_loading_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                        Text(
                                            text = "${strings.quality.oaiConnectingLabel} (${harvest.endpoint.name})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        is OaiHarvestUiState.Empty -> {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                                    shape = RoundedCornerShape(12.dp),
                                    border = CardDefaults.outlinedCardBorder(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("oai_empty_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = harvest.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.selectAndHarvestOaiEndpoint(
                                                    endpoint = harvest.endpoint,
                                                    forceRefresh = true
                                                )
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.retry)
                                        }
                                    }
                                }
                            }
                        }
                        is OaiHarvestUiState.Error -> {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(12.dp),
                                    border = CardDefaults.outlinedCardBorder(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("oai_error_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${strings.quality.oaiErrorPrefix} ${harvest.message}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                viewModel.selectAndHarvestOaiEndpoint(
                                                    endpoint = harvest.endpoint,
                                                    forceRefresh = true
                                                )
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.retry)
                                        }
                                    }
                                }
                            }
                        }
                        is OaiHarvestUiState.Success -> {
                            val liveFiltered = harvest.records.filter { rec ->
                                searchQuery.isBlank() ||
                                    rec.title.contains(searchQuery, ignoreCase = true) ||
                                    rec.institution.contains(searchQuery, ignoreCase = true) ||
                                    rec.description.contains(searchQuery, ignoreCase = true) ||
                                    rec.collectionName.contains(searchQuery, ignoreCase = true)
                            }
                            if (liveFiltered.isEmpty()) {
                                item {
                                    EmptyResultsView(
                                        message = strings.emptyResults,
                                        clearLabel = strings.clearFilters,
                                        onClear = { viewModel.setSearchQuery("") }
                                    )
                                }
                            } else {
                                items(liveFiltered, key = { it.id }) { record ->
                                    val isSaved = savedIds.contains(record.id)
                                    ArchiveRecordCard(
                                        record = record,
                                        isSaved = isSaved,
                                        languageCode = lang,
                                        onToggleSave = { viewModel.toggleSaveArchiveRecord(record, isSaved) },
                                        onOpenLink = { viewModel.openSecureLink(context, record.persistentUrl) },
                                        onClick = { viewModel.selectArchiveRecord(record) }
                                    )
                                }
                                if (harvest.resumptionToken != null) {
                                    item(key = "oai_load_more_btn") {
                                        OutlinedButton(
                                            onClick = { viewModel.loadMoreOaiRecords() },
                                            enabled = !harvest.isLoadingMore,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("btn_oai_load_more")
                                        ) {
                                            if (harvest.isLoadingMore) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                Spacer(modifier = Modifier.width(8.dp))
                                            }
                                            Text(strings.quality.oaiLoadMoreBtn)
                                        }
                                    }
                                }
                            }
                        }
                        OaiHarvestUiState.Idle -> Unit
                    }

                    if (filteredRecords.isEmpty()) {
                        item {
                            EmptyResultsView(
                                message = strings.emptyResults,
                                clearLabel = strings.clearFilters,
                                onClear = { viewModel.setSearchQuery("") }
                            )
                        }
                    } else {
                        items(filteredRecords, key = { it.id }) { record ->
                            val isSaved = savedIds.contains(record.id)
                            ArchiveRecordCard(
                                record = record,
                                isSaved = isSaved,
                                languageCode = lang,
                                onToggleSave = { viewModel.toggleSaveArchiveRecord(record, isSaved) },
                                onOpenLink = { viewModel.openSecureLink(context, record.persistentUrl) },
                                onClick = { viewModel.selectArchiveRecord(record) }
                            )
                        }
                    }
                }
            }

            3 -> {
                if (filteredVacancies.isEmpty()) {
                    EmptyResultsView(
                        message = strings.emptyResults,
                        clearLabel = strings.clearFilters,
                        onClear = {
                            viewModel.setSearchQuery("")
                            viewModel.setVacancyFilter("ALL")
                        }
                    )
                } else {
                    LazyColumn(
                        state = vacanciesListState,
                        contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .adaptiveScroll(vacanciesListState, coroutineScope)
                            .testTag("vacancies_list")
                    ) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Work,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = strings.vacancyCareerTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.vacancyCareerSubtitle,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        items(filteredVacancies, key = { it.id }) { vacancy ->
                            val isSaved = savedIds.contains(vacancy.id)
                            VacancyCard(
                                vacancy = vacancy,
                                isSaved = isSaved,
                                languageCode = lang,
                                onToggleSave = { viewModel.toggleSaveVacancy(vacancy, isSaved) },
                                onClick = { viewModel.selectVacancyItem(vacancy) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHeritageModal) {
        HeritageDirectoryModal(
            organizations = heritageOrgs,
            selectedProvince = selectedProvince,
            languageCode = lang,
            onProvinceSelect = { viewModel.setHeritageProvinceFilter(it) },
            onOpenUrl = { url -> viewModel.openSecureLink(context, url) },
            onDismiss = { showHeritageModal = false }
        )
    }

    if (showAddOaiDialog) {
        AddCustomOaiEndpointDialog(
            languageCode = lang,
            onDismiss = { showAddOaiDialog = false },
            onSubmit = { name, url, onSuccess, onError ->
                viewModel.addCustomOaiEndpoint(name, url, onSuccess = {
                    showAddOaiDialog = false
                    onSuccess()
                }, onError = onError)
            }
        )
    }

    if (showArchiveMapModal) {
        val mapUiState by activeRoadmapVm.archiveMapUiState.collectAsStateWithLifecycle()
        val mapFilter by activeRoadmapVm.mapFilter.collectAsStateWithLifecycle()
        ArchiveMapDialog(
            languageCode = lang,
            uiState = mapUiState,
            filter = mapFilter,
            onQueryChange = { activeRoadmapVm.updateMapQuery(it) },
            onProvinceChange = { activeRoadmapVm.updateMapProvince(it) },
            onToggleOaiOnly = { activeRoadmapVm.toggleMapOaiOnly() },
            onToggleProximity = { activeRoadmapVm.toggleSortByProximity(context) },
            onRefreshLocation = { activeRoadmapVm.refreshMapLocation(context) },
            onSelectPin = { activeRoadmapVm.selectMapInstitution(it) },
            onOpenUrl = { url -> viewModel.openSecureLink(context, url) },
            onDismiss = { showArchiveMapModal = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OaiHarvesterControlCard(
    endpoints: List<OaiEndpointConfig>,
    selectedEndpoint: OaiEndpointConfig,
    harvestState: OaiHarvestUiState,
    languageCode: String,
    onSelectEndpoint: (OaiEndpointConfig) -> Unit,
    onSelectFormat: (String) -> Unit,
    onSelectSet: (String?) -> Unit,
    onRemoveCustomEndpoint: (OaiEndpointConfig) -> Unit,
    onOpenAddCustom: () -> Unit,
    onHarvestNow: () -> Unit
) {
    val strings = AppStrings.get(languageCode)
    val qStrings = strings.quality
    var showSetsMenu by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("oai_harvester_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = qStrings.oaiHarvesterTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = onOpenAddCustom,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_add_custom_oai")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(qStrings.oaiAddEndpointBtn, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                endpoints.forEach { ep ->
                    val isSelected = ep.id == selectedEndpoint.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectEndpoint(ep) },
                        label = { Text(ep.name, style = MaterialTheme.typography.labelSmall) },
                        trailingIcon = if (!ep.isBuiltIn) {
                            {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable { onRemoveCustomEndpoint(ep) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.remove,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else null,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("oai_endpoint_chip_${ep.id}")
                    )
                }
            }

            if (harvestState is OaiHarvestUiState.Success) {
                harvestState.identity?.let { id ->
                    Text(
                        text = "${id.repositoryName} • OAI-PMH ${id.protocolVersion}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HeritageGoldDark
                    )
                }

                if (harvestState.formats.isNotEmpty() || harvestState.sets.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        harvestState.formats.take(4).forEach { fmt ->
                            FilterChip(
                                selected = harvestState.activeMetadataPrefix.equals(fmt.metadataPrefix, ignoreCase = true),
                                onClick = { onSelectFormat(fmt.metadataPrefix) },
                                label = { Text("${qStrings.oaiFormatLabel} ${fmt.metadataPrefix}", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }

                        if (harvestState.sets.isNotEmpty()) {
                            Box {
                                FilterChip(
                                    selected = harvestState.activeSetSpec != null,
                                    onClick = { showSetsMenu = true },
                                    trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = {
                                        val activeLabel = harvestState.sets
                                            .firstOrNull { it.setSpec == harvestState.activeSetSpec }
                                            ?.setName ?: qStrings.oaiAllSetsLabel
                                        Text(activeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                )
                                DropdownMenu(
                                    expanded = showSetsMenu,
                                    onDismissRequest = { showSetsMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(qStrings.oaiAllSetsLabel) },
                                        onClick = {
                                            showSetsMenu = false
                                            onSelectSet(null)
                                        }
                                    )
                                    harvestState.sets.forEach { oaiSet ->
                                        DropdownMenuItem(
                                            text = { Text("${oaiSet.setName} (${oaiSet.setSpec})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            onClick = {
                                                showSetsMenu = false
                                                onSelectSet(oaiSet.setSpec)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (harvestState is OaiHarvestUiState.Idle) {
                Button(
                    onClick = onHarvestNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_harvest_oai")
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${qStrings.oaiHarvestBtn}: ${selectedEndpoint.name}")
                }
            }
        }
    }
}

@Composable
private fun AddCustomOaiEndpointDialog(
    languageCode: String,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        url: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit
) {
    val strings = AppStrings.get(languageCode)
    val qStrings = strings.quality
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var isValidating by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = !isValidating) {
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = { if (!isValidating) onDismiss() },
        title = { Text(qStrings.oaiAddDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(qStrings.oaiEndpointNameLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_custom_oai_name")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        errorMsg = null
                    },
                    label = { Text(qStrings.oaiEndpointUrlLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_custom_oai_url")
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isValidating = true
                    errorMsg = null
                    onSubmit(
                        name.trim(),
                        url.trim(),
                        { isValidating = false },
                        { msg ->
                            isValidating = false
                            errorMsg = msg
                        }
                    )
                },
                enabled = url.isNotBlank() && !isValidating,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("btn_confirm_custom_oai")
            ) {
                if (isValidating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(qStrings.oaiValidateAndConnectBtn)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isValidating,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(strings.cancel)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiveRecordCard(
    record: ArchiveRecord,
    isSaved: Boolean,
    languageCode: String = "nl",
    onToggleSave: () -> Unit,
    onOpenLink: () -> Unit,
    onClick: () -> Unit = {}
) {
    val strings = AppStrings.get(languageCode)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("archive_record_${record.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
            ) {
                Text(
                    text = record.catalogType,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = strings.verifiedSourceBadge,
                    tint = HeritageGoldDark,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${record.institution}  •  ${record.datePeriod}  •  ${record.collectionName}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = record.title,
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
                text = record.description,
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
                    text = "${strings.rightsLabel} ${record.rightsStatement}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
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
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isSaved) strings.saved else strings.save,
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .widthIn(max = 185.dp)
                            .clickable { onOpenLink() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.persistentLink,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = strings.searchCatalog,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyResultsView(
    message: String,
    clearLabel: String,
    onClear: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onClear,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(clearLabel)
            }
        }
    }
}
