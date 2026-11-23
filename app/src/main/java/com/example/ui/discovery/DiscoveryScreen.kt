package com.example.ui.discovery

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.example.data.model.ArchiveRecord
import com.example.data.model.DossierItem
import com.example.data.model.NewsItem
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.SourceRightsBadge
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.keyboardScrollable
import com.example.ui.components.mouseDragScroll
import com.example.ui.components.searchKeyboardNavigation
import com.example.ui.heritage.HeritageDirectoryModal
import com.example.ui.home.NewsCard
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.vacancies.VacancyCard
import com.example.ui.viewmodel.ArchiefViewModel
import kotlinx.coroutines.launch

@Composable
fun DiscoveryScreen(
    viewModel: ArchiefViewModel,
    onOpenNewsDetail: (NewsItem) -> Unit,
    onOpenDossierDetail: (DossierItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Vaknieuws", "Themadossiers", "Archiefbronnen", "Vacatures")
    var showHeritageModal by remember { mutableStateOf(false) }

    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsState()
    val selectedVacancyFilter by viewModel.vacancyFilter.collectAsState()
    val vacancies by viewModel.vacancies.collectAsState()
    val heritageOrgs = viewModel.heritageOrganizations
    val selectedProvince by viewModel.heritageProvinceFilter.collectAsState()

    val newsList by viewModel.newsItems.collectAsState()
    val savedItems by viewModel.savedItems.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val lastUpdatedText by viewModel.lastUpdatedText.collectAsState()
    val savedIds = savedItems.map { it.id }.toSet()

    val newsListState = rememberLazyListState()
    val dossiersListState = rememberLazyListState()
    val recordsListState = rememberLazyListState()
    val vacanciesListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val categories = listOf("Alle", "Wetgeving & Beleid", "AI & OCR/HTR", "Digitaal Bewaren", "Metadata & Linked Data", "Duurzaamheid")
    val vacancyFilterOptions = listOf("Alle", "Vast", "Tijdelijk", "Stage")

    val filteredNews = newsList.filter { item ->
        val matchesCategory = selectedCategory == "Alle" || item.category == selectedCategory
        val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.summary.contains(searchQuery, ignoreCase = true) ||
                item.sourceName.contains(searchQuery, ignoreCase = true)
        matchesCategory && matchesQuery
    }

    val filteredDossiers = viewModel.repository.allDossiers.filter { dossier ->
        searchQuery.isBlank() ||
                dossier.title.contains(searchQuery, ignoreCase = true) ||
                dossier.summary.contains(searchQuery, ignoreCase = true)
    }

    val filteredRecords = viewModel.repository.archiveRecords.filter { record ->
        searchQuery.isBlank() ||
                record.title.contains(searchQuery, ignoreCase = true) ||
                record.institution.contains(searchQuery, ignoreCase = true) ||
                record.collectionName.contains(searchQuery, ignoreCase = true) ||
                record.description.contains(searchQuery, ignoreCase = true)
    }

    val filteredVacancies = vacancies.filter { vac ->
        val matchesType = when (selectedVacancyFilter) {
            "Alle" -> true
            "Stage" -> vac.isInternship || vac.employmentType.contains("Stage", ignoreCase = true)
            else -> vac.employmentType.contains(selectedVacancyFilter, ignoreCase = true)
        }
        val matchesSearch = searchQuery.isBlank() ||
                vac.title.contains(searchQuery, ignoreCase = true) ||
                vac.organization.contains(searchQuery, ignoreCase = true) ||
                vac.location.contains(searchQuery, ignoreCase = true) ||
                vac.summary.contains(searchQuery, ignoreCase = true)
        matchesType && matchesSearch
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .keyboardScrollable(activeListState, coroutineScope)
            .testTag("discovery_screen")
    ) {
        if (!isOnline) {
            OfflineNoticeBanner(
                isOffline = true,
                lastUpdatedText = lastUpdatedText
            )
        }
        // Section Tabs at the very top (Main screen anchor)
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("discovery_tab_row")
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                            )
                        )
                    },
                    modifier = Modifier.testTag("discovery_tab_$index")
                )
            }
        }

        // Unified Search & Contextual Filter Row (No stacked chip row below tabs!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = {
                    val hint = when (selectedTab) {
                        0 -> "Zoek in vaknieuws…"
                        1 -> "Zoek in themadossiers…"
                        2 -> "Zoek in bronnen & akten…"
                        else -> "Zoek in vacatures…"
                    }
                    Text(hint, style = MaterialTheme.typography.bodySmall)
                },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Zoeken")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Wissen")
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
                    .weight(1f)
                    .searchKeyboardNavigation(
                        focusManager = focusManager,
                        onDown = {
                            coroutineScope.launch {
                                activeListState.scrollBy(220f)
                            }
                        }
                    )
                    .testTag("discovery_search_input")
            )

            // Contextual Action/Filter Button beside search
            when (selectedTab) {
                0 -> {
                    // Vaknieuws: Thema dropdown filter button
                    Spacer(modifier = Modifier.width(8.dp))
                    Box {
                        FilterChip(
                            selected = selectedCategory != "Alle",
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
                                    text = if (selectedCategory == "Alle") "Thema" else selectedCategory,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("btn_news_category_filter")
                        )

                        DropdownMenu(
                            expanded = showCategoryMenu,
                            onDismissRequest = { showCategoryMenu = false }
                        ) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(if (cat == "Alle") "Alle thema's" else cat) },
                                    onClick = {
                                        viewModel.setCategoryFilter(cat)
                                        showCategoryMenu = false
                                    },
                                    leadingIcon = {
                                        if (selectedCategory == cat) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                2 -> {
                    // Archiefbronnen: Erfgoedgids & RHC's button
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalIconButton(
                        onClick = { showHeritageModal = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("search_bar_heritage_guide_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = "Erfgoedgids & RHC's",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                3 -> {
                    // Vacatures: Contractvorm filter button
                    Spacer(modifier = Modifier.width(8.dp))
                    Box {
                        FilterChip(
                            selected = selectedVacancyFilter != "Alle",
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
                                    text = if (selectedVacancyFilter == "Alle") "Contract" else selectedVacancyFilter,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("btn_vacancy_filter")
                        )

                        DropdownMenu(
                            expanded = showVacancyMenu,
                            onDismissRequest = { showVacancyMenu = false }
                        ) {
                            vacancyFilterOptions.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(if (opt == "Alle") "Alle contractvormen" else opt) },
                                    onClick = {
                                        viewModel.setVacancyFilter(opt)
                                        showVacancyMenu = false
                                    },
                                    leadingIcon = {
                                        if (selectedVacancyFilter == opt) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    },
                                    modifier = Modifier.testTag("vacancy_filter_$opt")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Active filter indicator badge (gives user immediate clear feedback & one-tap reset)
        if (selectedTab == 0 && selectedCategory != "Alle") {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Thema: $selectedCategory (${filteredNews.size} artikel${if (filteredNews.size != 1) "en" else ""})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = { viewModel.setCategoryFilter("Alle") },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 1.dp)
                    ) {
                        Text(
                            text = "Wissen",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        } else if (selectedTab == 3 && selectedVacancyFilter != "Alle") {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Contract: $selectedVacancyFilter (${filteredVacancies.size} vacature${if (filteredVacancies.size != 1) "s" else ""})",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = { viewModel.setVacancyFilter("Alle") },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.defaultMinSize(minWidth = 1.dp, minHeight = 1.dp)
                    ) {
                        Text(
                            text = "Wissen",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Tab Content
        when (selectedTab) {
            0 -> {
                // News tab
                if (filteredNews.isEmpty()) {
                    EmptyResultsView(query = searchQuery)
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
                            NewsCard(
                                newsItem = newsItem,
                                isSaved = savedIds.contains(newsItem.id),
                                onToggleSave = { viewModel.toggleSaveNews(newsItem, savedIds.contains(newsItem.id)) },
                                onClick = { onOpenNewsDetail(newsItem) }
                            )
                        }
                    }
                }
            }

            1 -> {
                // Dossiers tab
                if (filteredDossiers.isEmpty()) {
                    EmptyResultsView(query = searchQuery)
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
                                                text = "THEMADOSSIER",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.toggleSaveDossier(dossier, isSaved) }
                                        ) {
                                            Icon(
                                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                                contentDescription = "Dossier bewaren",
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
                                        text = "Controle: ${dossier.expertReviewer} • ${dossier.publishedDate}",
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
                // Archive Catalogs tab
                LazyColumn(
                    state = recordsListState,
                    contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .adaptiveScroll(recordsListState, coroutineScope)
                ) {
                    // Dedicated Feature Banner for Erfgoedgids & RHC's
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
                                            text = "Erfgoedgids & RHC's",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Gids van Nederlandse archiefinstellingen & Regionaal Historische Centra",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Open erfgoedgids",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Mandatory Disclaimer per project plan:
                    // "De app vervangt de oorspronkelijke catalogus niet. Toon de instelling en blijvende link bij elk archiefresultaat."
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
                                    text = "De app vervangt de oorspronkelijke archiefcatalogus niet. Alle zoekresultaten tonen de beherende instelling en de officiële persistente identificatiecode (Persistent Identifier).",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (filteredRecords.isEmpty()) {
                        item {
                            EmptyResultsView(query = searchQuery)
                        }
                    } else {
                        items(filteredRecords, key = { it.id }) { record ->
                            val isSaved = savedIds.contains(record.id)
                            ArchiveRecordCard(
                                record = record,
                                isSaved = isSaved,
                                onToggleSave = { viewModel.toggleSaveArchiveRecord(record, isSaved) },
                                onOpenLink = {
                                    viewModel.openSecureLink(context, record.persistentUrl)
                                },
                                onClick = {
                                    viewModel.selectArchiveRecord(record)
                                }
                            )
                        }
                    }
                }
            }

            3 -> {
                // Vacatures & Stages tab
                if (filteredVacancies.isEmpty()) {
                    EmptyResultsView(query = searchQuery)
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
                                            text = "Archief- & Erfgoedvacatures (Nederland)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Geverifieerde banen en stages bij het Nationaal Archief, RHC's, universiteitsbibliotheken en erfgoedinstellingen.",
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
            onProvinceSelect = { viewModel.setHeritageProvinceFilter(it) },
            onDismiss = { showHeritageModal = false }
        )
    }
}

@Composable
fun ArchiveRecordCard(
    record: ArchiveRecord,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onOpenLink: () -> Unit,
    onClick: () -> Unit = {}
) {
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
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = record.catalogType,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Archiefstuk bewaren",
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
                text = "Beherende instelling: ${record.institution}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Datering: ${record.datePeriod} • Collectie: ${record.collectionName}",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Rechten: ${record.rightsStatement}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clickable { onOpenLink() }
                        .padding(start = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Blijvende link (PID)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = "Open in catalogus",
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
fun EmptyResultsView(query: String) {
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
                text = if (query.isNotBlank()) "Geen resultaten gevonden voor „$query”." else "Geen resultaten gevonden in deze categorie.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
