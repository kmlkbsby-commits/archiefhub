package com.example.ui.discovery

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.vacancies.VacancyCard
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoveryScreen(
    viewModel: ArchiefViewModel,
    onOpenNewsDetail: (NewsItem) -> Unit,
    onOpenDossierDetail: (DossierItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val lang = preferences.selectedLanguageCode
    val strings = AppStrings.get(lang)

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(strings.tabNews, strings.tabDossiers, strings.tabCatalogs, strings.tabVacancies)
    var showHeritageModal by remember { mutableStateOf(false) }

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

    BackHandler(enabled = selectedTab != 0 && !showHeritageModal) {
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
            rowTag = "discovery_tab_row"
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = {
                    Text(
                        text = strings.searchHintDiscover,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = strings.discoverTitle)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = strings.clearAll)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .searchKeyboardNavigation(
                        focusManager = focusManager,
                        onDown = {
                            coroutineScope.launch { activeListState.scrollBy(220f) }
                        }
                    )
                    .testTag("discovery_search_input")
            )

            when (selectedTab) {
                0 -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            FilterChip(
                                selected = !isAllCategories,
                                onClick = { showCategoryMenu = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (isAllCategories) strings.allCategories else strings.localizeCategory(selectedCategory),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("btn_news_category_filter")
                            )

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
                }
                2 -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showHeritageModal = true },
                            shape = RoundedCornerShape(10.dp),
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
                    }
                }
                3 -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            FilterChip(
                                selected = !isAllVacancies,
                                onClick = { showVacancyMenu = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.WorkOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = vacancyFilterLabel(selectedVacancyFilter),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("btn_vacancy_filter")
                            )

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
        }

        if (selectedTab == 0 && !isAllCategories) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "${strings.filteredByPrefix} ${strings.localizeCategory(selectedCategory)} (${filteredNews.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    TextButton(
                        onClick = { viewModel.setCategoryFilter("ALL") },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "${strings.filteredByPrefix} ${vacancyFilterLabel(selectedVacancyFilter)} (${filteredVacancies.size})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    TextButton(
                        onClick = { viewModel.setVacancyFilter("ALL") },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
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
                        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 96.dp),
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
                        contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .adaptiveScroll(dossiersListState, coroutineScope)
                    ) {
                        items(filteredDossiers, key = { it.id }) { dossier ->
                            val isSaved = savedIds.contains(dossier.id)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                border = CardDefaults.outlinedCardBorder(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenDossierDetail(dossier) }
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = HeritageGoldDark
                                        ) {
                                            Text(
                                                text = strings.tabDossiers.uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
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
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = dossier.title,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                            lineHeight = 26.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = dossier.subtitle,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 16.sp,
                                            lineHeight = 24.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "${strings.verifiedCheckPrefix} ${dossier.expertReviewer} • ${dossier.publishedDate}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = HeritageGoldDark
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    state = recordsListState,
                    contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .adaptiveScroll(recordsListState, coroutineScope)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            border = CardDefaults.outlinedCardBorder(),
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
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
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
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            border = CardDefaults.outlinedCardBorder(),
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
                        contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .adaptiveScroll(vacanciesListState, coroutineScope)
                            .testTag("vacancies_list")
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                border = CardDefaults.outlinedCardBorder(),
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

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = CardDefaults.outlinedCardBorder(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("archive_record_${record.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = record.catalogType,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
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
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = record.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    lineHeight = 26.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${strings.holdingInstitution} ${record.institution}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${strings.datingPeriod} ${record.datePeriod} • ${record.collectionName}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = record.description,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${strings.rightsLabel} ${record.rightsStatement}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable { onOpenLink() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.persistentLink,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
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
