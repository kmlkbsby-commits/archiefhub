package com.example.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DossierItem
import com.example.data.model.NewsItem
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.SourceRightsBadge
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.keyboardScrollable
import com.example.ui.theme.HeritageGold
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings
import com.example.util.isContentNew

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ArchiefViewModel,
    onNavigateToDiscovery: (String?) -> Unit,
    onOpenNewsDetail: (NewsItem) -> Unit,
    onOpenDossierDetail: (DossierItem) -> Unit,
    onOpenAssistant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val newsList by viewModel.newsItems.collectAsState()
    val savedItems by viewModel.savedItems.collectAsState()
    val userPrefs by viewModel.userPreferences.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val lastUpdatedText by viewModel.lastUpdatedText.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val recentlyViewed by viewModel.recentlyViewed.collectAsState()
    val showHomePartnerBanner by viewModel.showHomePartnerBanner.collectAsState()
    val strings = AppStrings.get(userPrefs.selectedLanguageCode)
    val savedIds = savedItems.map { it.id }.toSet()

    val currentCountry = userPrefs.selectedCountryCode.uppercase()
    val (regionalTitle, regionalFlag, regionalFilterList) = when (currentCountry) {
        "FR" -> Triple("Vaknieuws Frankrijk", "🇫🇷 FR", newsList.filter { it.countryCode == "FR" })
        "ES" -> Triple("Vaknieuws Spanje", "🇪🇸 ES", newsList.filter { it.countryCode == "ES" })
        "DE" -> Triple("Vaknieuws Duitsland", "🇩🇪 DE", newsList.filter { it.countryCode == "DE" })
        "UK" -> Triple("Vaknieuws Verenigd Koninkrijk", "🇬🇧 UK", newsList.filter { it.countryCode == "UK" })
        else -> Triple("Vaknieuws Nederland", "🇳🇱 NL", newsList.filter { it.countryCode == "NL" })
    }
    val primaryNews = if (regionalFilterList.isNotEmpty()) regionalFilterList.take(3) else newsList.filter { it.countryCode == "NL" }.take(3)
    val intlNews = newsList.filter { it.countryCode == "INT" }.take(3)
    val topicOfTheDay = viewModel.repository.topicOfTheDay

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
                    lastUpdatedText = lastUpdatedText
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
                    contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Live Feed Sync Status Bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isOnline) {
                                    "${strings.onlineNoticePrefix} $lastUpdatedText"
                                } else {
                                    strings.offlineNotice
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { viewModel.refreshArchiveData() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_home_refresh")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Vernieuwen",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Search Bar
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            border = CardDefaults.outlinedCardBorder(),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToDiscovery(null) }
                                .testTag("home_search_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Zoeken",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = strings.searchHintHome,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }

                    // Recently Viewed Strip (persisted locally in Room)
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
                                            modifier = Modifier.size(18.dp)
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
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = CardDefaults.outlinedCardBorder(),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .width(210.dp)
                                                .clickable {
                                                    when (recent.itemType) {
                                                        "NEWS" -> newsList.find { it.id == recent.id }?.let(onOpenNewsDetail)
                                                        "DOSSIER" -> viewModel.repository.allDossiers.find { it.id == recent.id }?.let(onOpenDossierDetail)
                                                        "RECORD" -> viewModel.repository.archiveRecords.find { it.id == recent.id }?.let { viewModel.selectArchiveRecord(it) }
                                                        "VACANCY" -> viewModel.vacancies.value.find { it.id == recent.id }?.let { viewModel.selectVacancyItem(it) }
                                                    }
                                                }
                                                .testTag("recent_item_${recent.id}")
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = recent.itemType,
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

                    // Dismissible Gelders Archief Partner Card
                    if (showHomePartnerBanner) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                border = CardDefaults.outlinedCardBorder(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_gelders_archief_ad_card")
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_gelders_archief_banner),
                                            contentDescription = "Gelders Archief Partnerbeeld",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(132.dp)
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
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "Gelders Archief • Arnhem",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = FontFamily.Serif,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Ontdek 38 km aan Gelderse archieven (Westervoortsedijk 67-D, Arnhem). Openbare aktes, kaarten en onderzoeksportaal.",
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = { viewModel.openSecureLink(context, "https://www.geldersarchief.nl/") },
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("btn_visit_gelders_archief_home")
                                            ) {
                                                Text(strings.visitPartner, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.dismissHomePartnerBanner() },
                                                shape = RoundedCornerShape(8.dp),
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

                    // Topic of the Day (Clean, high-typography editorial card)
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = HeritageGoldDark
                                ) {
                                    Text(
                                        text = strings.topicOfTheDayBadge,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        border = CardDefaults.outlinedCardBorder(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDossierDetail(topicOfTheDay) }
                            .testTag("topic_of_the_day_card")
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            // Article Title in 22sp Serif Bold
                            Text(
                                text = topicOfTheDay.title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    lineHeight = 28.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Summary in 16sp Sans-Serif with generous line height
                            Text(
                                text = topicOfTheDay.subtitle,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 25.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Controle: ${topicOfTheDay.expertReviewer}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HeritageGoldDark,
                                    modifier = Modifier.weight(1f, fill = false),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = strings.readDossier,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section: Regional News (Adapts dynamically to chosen country)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = regionalTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = regionalFlag,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            items(primaryNews, key = { it.id }) { newsItem ->
                CleanNewsCard(
                    newsItem = newsItem,
                    isSaved = savedIds.contains(newsItem.id),
                    onToggleSave = { viewModel.toggleSaveNews(newsItem, savedIds.contains(newsItem.id)) },
                    onClick = { onOpenNewsDetail(newsItem) }
                )
            }

            // Section: Internationaal
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.internationalNewsHeader,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "🌍 INT",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            items(intlNews, key = { it.id }) { newsItem ->
                CleanNewsCard(
                    newsItem = newsItem,
                    isSaved = savedIds.contains(newsItem.id),
                    onToggleSave = { viewModel.toggleSaveNews(newsItem, savedIds.contains(newsItem.id)) },
                    onClick = { onOpenNewsDetail(newsItem) }
                )
            }

                // Bottom breathing space for FAB
                item {
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
            }
        }

        // Floating Action Button: "Stel een vakvraag"
        ExtendedFloatingActionButton(
            onClick = onOpenAssistant,
            icon = {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = HeritageGold
                )
            },
            text = {
                Text(
                    text = strings.askQuestionFab,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_home_assistant")
        )
    }
}

/**
 * Editorial News Card with simplified whitespace, 22sp serif headline,
 * 16sp body text with 1.5em line-height, and subtle 1dp border.
 */
@Composable
fun CleanNewsCard(
    newsItem: NewsItem,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = CardDefaults.outlinedCardBorder(),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("news_card_${newsItem.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Source & Verification Badge with isNew check
            SourceRightsBadge(
                sourceName = newsItem.sourceName,
                dateDisplay = newsItem.publishedDate,
                category = newsItem.category,
                isNew = isContentNew(newsItem.publishedEpochMillis)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Article Title in 22sp Serif Bold
            Text(
                text = newsItem.title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    lineHeight = 28.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Summary text in 16sp Sans-Serif with 1.5em line height
            Text(
                text = newsItem.summary,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 25.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(8.dp))

            // Actions: Bookmark Save and "Lees meer"
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${newsItem.readTimeMinutes} min leestijd",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier.testTag("btn_save_news_${newsItem.id}")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isSaved) "Opgeslagen" else "Bewaren",
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "Lees meer",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 2.dp)
                    )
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

/**
 * Editorial NewsCard delegate for screens referencing NewsCard
 */
@Composable
fun NewsCard(
    newsItem: NewsItem,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CleanNewsCard(
        newsItem = newsItem,
        isSaved = isSaved,
        onToggleSave = onToggleSave,
        onClick = onClick,
        modifier = modifier
    )
}

