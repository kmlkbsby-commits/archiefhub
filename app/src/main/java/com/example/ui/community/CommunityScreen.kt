package com.example.ui.community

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.auth.findActivity
import com.example.data.model.ForumReply
import com.example.data.model.ForumTopic
import com.example.domain.community.ForumFaqFormatter
import com.example.domain.community.LinkedFaqRef
import com.example.ui.components.ArchiefPillTabRow
import com.example.ui.components.ArchiefToastBanner
import com.example.ui.components.ArchiefWideDialog
import com.example.ui.components.UgcTermsAcceptanceDialog
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.keyboardScrollable
import com.example.ui.components.mouseDragScroll
import com.example.ui.components.searchKeyboardNavigation
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings
import com.example.util.LocalizedStrings
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityScreen(
    viewModel: ArchiefViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val isAuthLoading by viewModel.isAuthLoading.collectAsStateWithLifecycle()

    val lang = preferences.selectedLanguageCode
    val strings = AppStrings.get(lang)
    val currentCountry = preferences.selectedCountryCode.lowercase()

    val channelIds = remember(currentCountry) {
        val base = listOf("nl", "int", "tech")
        if (currentCountry in listOf("fr", "es", "de", "uk")) {
            listOf(currentCountry) + base
        } else {
            base
        }
    }

    val selectedChannel by viewModel.selectedChannel.collectAsStateWithLifecycle()
    val allTopics by viewModel.forumTopics.collectAsStateWithLifecycle()
    val forumSearchQuery by viewModel.forumSearchQuery.collectAsStateWithLifecycle()
    val likedTopicIds by viewModel.likedTopicIds.collectAsStateWithLifecycle()
    val bookmarkedTopicIds by viewModel.bookmarkedTopicIds.collectAsStateWithLifecycle()

    LaunchedEffect(preferences.selectedCountryCode) {
        val code = preferences.selectedCountryCode.lowercase()
        if (code in listOf("fr", "es", "de", "uk")) {
            viewModel.setSelectedChannel(code)
        }
    }

    if (firebaseUser == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp)
                .testTag("community_screen"),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = CardDefaults.outlinedCardBorder(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("community_google_signin_gate")
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(32.dp)
                        )
                    }
                    Text(
                        text = strings.communityTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.signInRequiredTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.signInRequiredBody,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { viewModel.signInWithGoogle(context.findActivity() ?: context) },
                        enabled = !isAuthLoading,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("btn_community_google_signin")
                    ) {
                        if (isAuthLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = strings.signInWithGoogleBtn,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
        return
    }

    var showRulesDialog by remember { mutableStateOf(false) }
    var pendingCreateTopicAfterRules by remember { mutableStateOf(false) }
    var showNewTopicDialog by remember { mutableStateOf(false) }
    var reportingTopic by remember { mutableStateOf<ForumTopic?>(null) }
    var blockingTopic by remember { mutableStateOf<ForumTopic?>(null) }

    val topicListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val activeChannelTopics = remember(allTopics, selectedChannel, forumSearchQuery) {
        allTopics.filter { topic ->
            val matchesChannel = topic.channelId == selectedChannel
            val matchesSearch = forumSearchQuery.isBlank() ||
                topic.title.contains(forumSearchQuery, ignoreCase = true) ||
                topic.content.contains(forumSearchQuery, ignoreCase = true) ||
                topic.authorName.contains(forumSearchQuery, ignoreCase = true)
            matchesChannel && matchesSearch
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .keyboardScrollable(topicListState, coroutineScope)
            .testTag("community_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val selectedChannelIdx = channelIds.indexOfFirst { it == selectedChannel }.coerceAtLeast(0)
            ArchiefPillTabRow(
                items = channelIds,
                selectedIndex = selectedChannelIdx,
                labelFor = { id -> strings.localizeChannel(id) },
                tagFor = { _, id -> "community_channel_$id" },
                onSelect = { _, id -> viewModel.setSelectedChannel(id) },
                rowTag = "community_channel_row"
            )

            if (!preferences.hasAcceptedCurrentTerms) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = HeritageGoldDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.rulesBannerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = {
                                pendingCreateTopicAfterRules = false
                                showRulesDialog = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_open_rules_banner")
                        ) {
                            Text(
                                text = strings.acceptRulesBtn,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                OutlinedTextField(
                    value = forumSearchQuery,
                    onValueChange = { viewModel.setForumSearchQuery(it) },
                    placeholder = {
                        Text(
                            text = strings.searchTopicsHint,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = strings.searchTopicsHint,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (forumSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setForumSearchQuery("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = strings.clearAll,
                                    modifier = Modifier.size(16.dp)
                                )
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
                                coroutineScope.launch { topicListState.scrollBy(220f) }
                            }
                        )
                        .testTag("forum_search_input")
                )
            }

            if (activeChannelTopics.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (forumSearchQuery.isNotBlank()) strings.emptyResults else strings.noTopicsFound,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = {
                                if (!preferences.hasAcceptedCurrentTerms) {
                                    pendingCreateTopicAfterRules = true
                                    showRulesDialog = true
                                } else {
                                    showNewTopicDialog = true
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.newTopicBtn)
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = topicListState,
                    contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .adaptiveScroll(topicListState, coroutineScope)
                ) {
                    items(activeChannelTopics, key = { it.id }) { topic ->
                        val isLiked = likedTopicIds.contains(topic.id)
                        val isBookmarked = bookmarkedTopicIds.contains(topic.id)

                        TopicCard(
                            topic = topic,
                            isLiked = isLiked,
                            isBookmarked = isBookmarked,
                            strings = strings,
                            onToggleLike = { viewModel.toggleLikeTopic(topic.id) },
                            onToggleBookmark = { viewModel.toggleBookmarkTopic(topic.id) },
                            onClick = { viewModel.selectForumTopic(topic) },
                            onReport = { reportingTopic = topic },
                            onBlock = { blockingTopic = topic },
                            onOpenFaqLink = { url -> viewModel.openSecureLink(context, url) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (!preferences.hasAcceptedCurrentTerms) {
                    pendingCreateTopicAfterRules = true
                    showRulesDialog = true
                } else {
                    showNewTopicDialog = true
                }
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_new_topic")
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = strings.newTopicBtn)
        }
    }

    if (showRulesDialog) {
        UgcTermsAcceptanceDialog(
            strings = strings,
            isCurrentVersionAccepted = preferences.hasAcceptedCurrentTerms,
            acceptedAtEpochMillis = preferences.acceptedTermsAtEpochMillis,
            onConfirm = {
                viewModel.acceptCommunityRules()
                showRulesDialog = false
                if (pendingCreateTopicAfterRules) {
                    pendingCreateTopicAfterRules = false
                    showNewTopicDialog = true
                }
            },
            onDismiss = {
                pendingCreateTopicAfterRules = false
                showRulesDialog = false
            }
        )
    }

    if (showNewTopicDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newContent by remember { mutableStateOf("") }
        var newAuthorName by remember {
            mutableStateOf(
                firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: preferences.userName
                    ?: ""
            )
        }
        var newAuthorOrg by remember { mutableStateOf("") }
        var attachedFaqs by remember { mutableStateOf<List<LinkedFaqRef>>(emptyList()) }
        val liveFaqSuggestions by viewModel.liveFaqSuggestions.collectAsStateWithLifecycle()

        LaunchedEffect(newTitle, newContent) {
            viewModel.updateTopicComposerFaqSuggestions(newTitle, newContent)
        }

        ArchiefWideDialog(
            onDismissRequest = {
                viewModel.clearTopicComposerFaqSuggestions()
                showNewTopicDialog = false
            },
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.newTopicModalTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            viewModel.clearTopicComposerFaqSuggestions()
                            showNewTopicDialog = false
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        viewModel.clearTopicComposerFaqSuggestions()
                        showNewTopicDialog = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        if (newTitle.isNotBlank() && newContent.isNotBlank()) {
                            val cleanAuthor = newAuthorName.trim().ifBlank { "ArchiefHub Member" }
                            val cleanOrg = newAuthorOrg.trim().ifBlank { "Community" }
                            viewModel.createTopic(
                                title = newTitle,
                                content = newContent,
                                authorName = cleanAuthor,
                                authorInstitution = cleanOrg,
                                linkedFaqs = attachedFaqs
                            )
                            viewModel.clearTopicComposerFaqSuggestions()
                            showNewTopicDialog = false
                        }
                    },
                    enabled = newTitle.isNotBlank() && newContent.isNotBlank(),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_submit_topic")
                ) {
                    Text(strings.publishTopicBtn)
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text(strings.topicTitleLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .testTag("input_topic_title")
                )
                OutlinedTextField(
                    value = newContent,
                    onValueChange = { newContent = it },
                    label = { Text(strings.topicContentLabel) },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .testTag("input_topic_content")
                )

                if (liveFaqSuggestions.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        border = CardDefaults.outlinedCardBorder(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("community_faq_suggestions_box")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.focusFaq.faqSuggestionsTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = strings.focusFaq.faqSuggestionsSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            liveFaqSuggestions.forEach { suggestion ->
                                val isAttached = attachedFaqs.any { it.documentId == suggestion.documentId }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("faq_suggestion_card_${suggestion.documentId}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${suggestion.title} • ${suggestion.sectionHeading}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = suggestion.institution,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HeritageGoldDark
                                        )
                                        Text(
                                            text = suggestion.snippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            FilterChip(
                                                selected = isAttached,
                                                onClick = {
                                                    attachedFaqs = if (isAttached) {
                                                        attachedFaqs.filterNot { it.documentId == suggestion.documentId }
                                                    } else {
                                                        (attachedFaqs + suggestion.toLinkedRef()).distinctBy { it.documentId }
                                                    }
                                                },
                                                leadingIcon = if (isAttached) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                } else null,
                                                label = {
                                                    Text(
                                                        text = if (isAttached) strings.focusFaq.faqAttachedBadge else strings.focusFaq.faqAttachBtn,
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                },
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("btn_attach_faq_${suggestion.documentId}")
                                            )
                                            OutlinedButton(
                                                onClick = { viewModel.openSecureLink(context, suggestion.sourceUrl) },
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("btn_open_faq_suggestion_${suggestion.documentId}")
                                            ) {
                                                Text(strings.focusFaq.faqOpenStandardBtn, style = MaterialTheme.typography.labelMedium)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = newAuthorName,
                    onValueChange = { newAuthorName = it },
                    label = { Text(strings.accountSection) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = newAuthorOrg,
                    onValueChange = { newAuthorOrg = it },
                    label = { Text(strings.institutionLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    reportingTopic?.let { topic ->
        val reasons = strings.reportReasons
        var selectedReason by remember { mutableStateOf(reasons.first()) }
        var extraDetails by remember { mutableStateOf("") }

        ArchiefWideDialog(
            onDismissRequest = { reportingTopic = null },
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.reportModalTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { reportingTopic = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = { reportingTopic = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        val fullReason = if (extraDetails.isNotBlank()) {
                            "$selectedReason: ${extraDetails.trim()}"
                        } else {
                            selectedReason
                        }
                        viewModel.reportContent(
                            targetId = topic.id,
                            contentType = "FORUM_TOPIC",
                            reason = fullReason,
                            topicTitle = topic.title,
                            authorName = topic.authorName
                        )
                        reportingTopic = null
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_confirm_report")
                ) {
                    Text(strings.submitReportBtn)
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                reasons.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { selectedReason = reason }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(selected = selectedReason == reason, onClick = { selectedReason = reason })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = reason, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = extraDetails,
                    onValueChange = { extraDetails = it },
                    label = { Text(strings.reportDetailsHint) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    blockingTopic?.let { topic ->
        ArchiefWideDialog(
            onDismissRequest = { blockingTopic = null },
            maxWidth = 500.dp,
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.blockConfirmTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { blockingTopic = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = { blockingTopic = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        viewModel.blockUser(topic.authorId, topic.authorName)
                        blockingTopic = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_confirm_block")
                ) {
                    Text(strings.confirmBlockBtn)
                }
            }
        ) {
            Text(
                text = "${topic.authorName} — ${strings.blockConfirmBody}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    val selectedTopic by viewModel.selectedForumTopic.collectAsStateWithLifecycle()
    selectedTopic?.let { topic ->
        TopicDetailModal(
            topic = topic,
            viewModel = viewModel,
            strings = strings,
            onClose = { viewModel.selectForumTopic(null) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicCard(
    topic: ForumTopic,
    isLiked: Boolean,
    isBookmarked: Boolean,
    strings: LocalizedStrings,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onClick: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onOpenFaqLink: (String) -> Unit = {}
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val displayLikes = topic.likesCount + (if (isLiked) 1 else 0)
    val parsedBody = remember(topic.id, topic.content) {
        ForumFaqFormatter.parseContentAndRefs(topic.content)
    }
    val linkedFaqs = remember(topic.linkedFaqRefs, parsedBody.refs) {
        (topic.linkedFaqRefs + parsedBody.refs).distinctBy { it.documentId }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = CardDefaults.outlinedCardBorder(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("topic_card_${topic.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (topic.isPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = strings.pinnedBadge,
                            tint = HeritageGoldDark,
                            modifier = Modifier
                                .size(14.dp)
                                .padding(end = 4.dp)
                        )
                    }
                    Text(
                        text = "${topic.authorName} • ${topic.authorInstitution}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_topic_options_${topic.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = strings.reportTopicAction,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.reportTopicAction) },
                            leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onReport()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.blockUserAction) },
                            leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onBlock()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = topic.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    lineHeight = 26.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = parsedBody.cleanContent,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3
            )

            if (linkedFaqs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    linkedFaqs.forEach { ref ->
                        AssistChip(
                            onClick = { onOpenFaqLink(ref.sourceUrl) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = ref.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("topic_faq_chip_${ref.documentId}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = topic.timestamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 14.dp)
                )

                FlowRow(
                    verticalArrangement = Arrangement.Center,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clickable { onToggleLike() }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("btn_like_topic_${topic.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = displayLikes.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.repliesCountLabel(topic.repliesCount),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_bookmark_topic_${topic.id}")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isBookmarked) strings.saved else strings.save,
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicDetailModal(
    topic: ForumTopic,
    viewModel: ArchiefViewModel,
    strings: LocalizedStrings,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val replies by viewModel.observeRepliesForTopic(topic.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val statusNotice by viewModel.statusNotice.collectAsStateWithLifecycle()
    var replyText by remember { mutableStateOf("") }

    var topicMenuExpanded by remember { mutableStateOf(false) }
    var reportingTopicInModal by remember { mutableStateOf(false) }
    var blockingTopicAuthorInModal by remember { mutableStateOf(false) }
    var reportingReply by remember { mutableStateOf<ForumReply?>(null) }
    var blockingReplyAuthor by remember { mutableStateOf<ForumReply?>(null) }
    var showTermsDialogInModal by remember { mutableStateOf(false) }
    var pendingReplySubmit by remember { mutableStateOf(false) }

    fun submitCurrentReply() {
        val cleanReply = replyText.trim()
        if (cleanReply.isEmpty()) return
        val displayAuthor = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
            ?: preferences.userName?.takeIf { it.isNotBlank() }
            ?: "ArchiefHub Member"
        viewModel.addReplyToSelectedTopic(
            content = cleanReply,
            authorName = displayAuthor,
            authorInstitution = "Community"
        )
        replyText = ""
    }

    ArchiefWideDialog(
        onDismissRequest = onClose,
        topBanner = {
            ArchiefToastBanner(
                message = statusNotice,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            )
        },
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.communityTitle,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = HeritageGoldDark,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            IconButton(
                                onClick = { topicMenuExpanded = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_topic_modal_options")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = strings.reportTopicAction
                                )
                            }
                            DropdownMenu(
                                expanded = topicMenuExpanded,
                                onDismissRequest = { topicMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.reportTopicAction) },
                                    leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    modifier = Modifier.testTag("menu_modal_report_topic"),
                                    onClick = {
                                        topicMenuExpanded = false
                                        reportingTopicInModal = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.blockUserAction) },
                                    leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    modifier = Modifier.testTag("menu_modal_block_topic_author"),
                                    onClick = {
                                        topicMenuExpanded = false
                                        blockingTopicAuthorInModal = true
                                    }
                                )
                            }
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        actions = {
            TextButton(
                onClick = onClose,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(strings.close)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            val modalParsedBody = remember(topic.id, topic.content) {
                ForumFaqFormatter.parseContentAndRefs(topic.content)
            }
            val modalLinkedFaqs = remember(topic.linkedFaqRefs, modalParsedBody.refs) {
                (topic.linkedFaqRefs + modalParsedBody.refs).distinctBy { it.documentId }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "${topic.authorName} • ${topic.authorInstitution}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = modalParsedBody.cleanContent,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (modalLinkedFaqs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.focusFaq.faqLinkedRefsHeader,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            modalLinkedFaqs.forEach { ref ->
                                AssistChip(
                                    onClick = { viewModel.openSecureLink(context, ref.sourceUrl) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.MenuBook,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = ref.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("modal_faq_chip_${ref.documentId}")
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = strings.repliesCountLabel(replies.size),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))

            val repliesListState = rememberLazyListState()
            val modalScope = rememberCoroutineScope()

            LazyColumn(
                state = repliesListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 120.dp, max = 360.dp)
                    .mouseDragScroll(repliesListState, modalScope),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (replies.isEmpty()) {
                    item {
                        Text(
                            text = strings.noTopicsFound,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(replies, key = { it.id }) { rep ->
                        var replyMenuExpanded by remember(rep.id) { mutableStateOf(false) }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = CardDefaults.outlinedCardBorder(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reply_card_${rep.id}")
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${rep.authorName} (${rep.authorInstitution}) • ${rep.timestamp}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box {
                                        IconButton(
                                            onClick = { replyMenuExpanded = true },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("btn_reply_options_${rep.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = strings.compliance.reportReplyAction,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = replyMenuExpanded,
                                            onDismissRequest = { replyMenuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(strings.compliance.reportReplyAction) },
                                                leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                modifier = Modifier.testTag("menu_report_reply_${rep.id}"),
                                                onClick = {
                                                    replyMenuExpanded = false
                                                    reportingReply = rep
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.blockUserAction) },
                                                leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                modifier = Modifier.testTag("menu_block_reply_${rep.id}"),
                                                onClick = {
                                                    replyMenuExpanded = false
                                                    blockingReplyAuthor = rep
                                                }
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = rep.content,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (firebaseUser == null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = strings.signInRequiredTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                        Button(
                            onClick = { viewModel.signInWithGoogle(context.findActivity() ?: context) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_modal_signin_to_reply")
                        ) {
                            Text(strings.signInWithGoogleBtn, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text(strings.replyPlaceholder, style = MaterialTheme.typography.bodyMedium) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_reply_text"),
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (replyText.isNotBlank()) {
                                if (!preferences.hasAcceptedCurrentTerms) {
                                    pendingReplySubmit = true
                                    showTermsDialogInModal = true
                                } else {
                                    submitCurrentReply()
                                }
                            }
                        },
                        enabled = replyText.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_send_reply")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.sendReplyBtn
                        )
                    }
                }
            }
        }
    }

    if (showTermsDialogInModal) {
        UgcTermsAcceptanceDialog(
            strings = strings,
            isCurrentVersionAccepted = preferences.hasAcceptedCurrentTerms,
            acceptedAtEpochMillis = preferences.acceptedTermsAtEpochMillis,
            onConfirm = {
                viewModel.acceptCommunityRules()
                showTermsDialogInModal = false
                if (pendingReplySubmit) {
                    pendingReplySubmit = false
                    submitCurrentReply()
                }
            },
            onDismiss = {
                pendingReplySubmit = false
                showTermsDialogInModal = false
            }
        )
    }

    if (reportingTopicInModal || reportingReply != null) {
        val reasons = strings.reportReasons
        var selectedReason by remember(reportingTopicInModal, reportingReply?.id) { mutableStateOf(reasons.first()) }
        var extraDetails by remember(reportingTopicInModal, reportingReply?.id) { mutableStateOf("") }
        val targetReply = reportingReply

        ArchiefWideDialog(
            onDismissRequest = {
                reportingTopicInModal = false
                reportingReply = null
            },
            modifier = Modifier.testTag("modal_report_dialog"),
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.reportModalTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            reportingTopicInModal = false
                            reportingReply = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        reportingTopicInModal = false
                        reportingReply = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        val fullReason = if (extraDetails.isNotBlank()) {
                            "$selectedReason: ${extraDetails.trim()}"
                        } else {
                            selectedReason
                        }
                        if (targetReply != null) {
                            viewModel.reportContent(
                                targetId = targetReply.id,
                                contentType = "FORUM_REPLY",
                                reason = fullReason,
                                topicTitle = topic.title,
                                authorName = targetReply.authorName
                            )
                        } else {
                            viewModel.reportContent(
                                targetId = topic.id,
                                contentType = "FORUM_TOPIC",
                                reason = fullReason,
                                topicTitle = topic.title,
                                authorName = topic.authorName
                            )
                        }
                        reportingTopicInModal = false
                        reportingReply = null
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_confirm_report")
                ) {
                    Text(strings.submitReportBtn)
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                reasons.forEach { reason ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { selectedReason = reason }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(selected = selectedReason == reason, onClick = { selectedReason = reason })
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = reason, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = extraDetails,
                    onValueChange = { extraDetails = it },
                    label = { Text(strings.reportDetailsHint) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (blockingTopicAuthorInModal || blockingReplyAuthor != null) {
        val targetUid = blockingReplyAuthor?.authorId ?: topic.authorId
        val targetName = blockingReplyAuthor?.authorName ?: topic.authorName
        ArchiefWideDialog(
            onDismissRequest = {
                blockingTopicAuthorInModal = false
                blockingReplyAuthor = null
            },
            maxWidth = 500.dp,
            modifier = Modifier.testTag("modal_block_dialog"),
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.blockConfirmTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            blockingTopicAuthorInModal = false
                            blockingReplyAuthor = null
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        blockingTopicAuthorInModal = false
                        blockingReplyAuthor = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        viewModel.blockUser(targetUid, targetName)
                        blockingTopicAuthorInModal = false
                        blockingReplyAuthor = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_confirm_block")
                ) {
                    Text(strings.confirmBlockBtn)
                }
            }
        ) {
            Text(
                text = "$targetName — ${strings.blockConfirmBody}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
