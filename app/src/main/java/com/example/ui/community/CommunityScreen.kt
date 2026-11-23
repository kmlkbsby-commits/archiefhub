package com.example.ui.community

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import com.example.ui.components.ArchiefToastBanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.keyboardScrollable
import com.example.ui.components.mouseDragScroll
import com.example.ui.components.searchKeyboardNavigation
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ForumReply
import com.example.data.model.ForumTopic
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.viewmodel.ArchiefViewModel

@Composable
fun CommunityScreen(
    viewModel: ArchiefViewModel,
    modifier: Modifier = Modifier
) {
    val preferences by viewModel.userPreferences.collectAsState()
    val currentCountry = preferences.selectedCountryCode.lowercase()

    val regionalChannel = when (currentCountry) {
        "fr" -> Pair("fr", "France (AAF & Archives Nationales)")
        "es" -> Pair("es", "España (Archiveros Españoles)")
        "de" -> Pair("de", "Deutschland (VdA & Bundesarchiv)")
        "uk" -> Pair("uk", "UK & Ireland (ARA)")
        else -> null
    }

    val baseChannels = listOf(
        Pair("nl", "Nederland (KVAN & KIA)"),
        Pair("int", "Internationaal"),
        Pair("tech", "Digitaal Bewaren & Standaarden")
    )

    val channels = if (regionalChannel != null && regionalChannel.first != "nl") {
        listOf(regionalChannel) + baseChannels
    } else {
        baseChannels
    }

    val selectedChannel by viewModel.selectedChannel.collectAsState()
    val allTopics by viewModel.forumTopics.collectAsState()
    val forumSearchQuery by viewModel.forumSearchQuery.collectAsState()
    val likedTopicIds by viewModel.likedTopicIds.collectAsState()
    val bookmarkedTopicIds by viewModel.bookmarkedTopicIds.collectAsState()

    androidx.compose.runtime.LaunchedEffect(preferences.selectedCountryCode) {
        val code = preferences.selectedCountryCode.lowercase()
        if (code in listOf("fr", "es", "de", "uk")) {
            viewModel.setSelectedChannel(code)
        }
    }

    var showAuthRequiredDialog by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showNewTopicDialog by remember { mutableStateOf(false) }
    var reportingTopic by remember { mutableStateOf<ForumTopic?>(null) }
    val topicListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var blockingTopic by remember { mutableStateOf<ForumTopic?>(null) }

    val activeChannelTopics = allTopics.filter { topic ->
        val matchesChannel = topic.channelId == selectedChannel
        val matchesSearch = forumSearchQuery.isBlank() ||
                topic.title.contains(forumSearchQuery, ignoreCase = true) ||
                topic.content.contains(forumSearchQuery, ignoreCase = true) ||
                topic.authorName.contains(forumSearchQuery, ignoreCase = true)
        matchesChannel && matchesSearch
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .keyboardScrollable(topicListState, coroutineScope)
            .testTag("community_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Channel Tabs
            ScrollableTabRow(
                selectedTabIndex = channels.indexOfFirst { it.first == selectedChannel }.coerceAtLeast(0),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 20.dp
            ) {
                channels.forEachIndexed { index, (id, label) ->
                    Tab(
                        selected = selectedChannel == id,
                        onClick = { viewModel.setSelectedChannel(id) },
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selectedChannel == id) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 14.sp
                                )
                            )
                        },
                        modifier = Modifier.testTag("community_channel_$id")
                    )
                }
            }

            // Real-time Forum Search Bar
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
                            text = "Zoek in discussies en vakgenoten…",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Zoek forum",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (forumSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setForumSearchQuery("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Wissen",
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
                                coroutineScope.launch {
                                    topicListState.scrollBy(220f)
                                }
                            }
                        )
                        .testTag("forum_search_input")
                )
            }

            // Topics List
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
                            text = if (forumSearchQuery.isNotBlank()) "Geen onderwerpen gevonden voor „$forumSearchQuery”" else "Nog geen onderwerpen in dit kanaal",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Start als eerste een inhoudelijk vakoverleg over archiefbeheer, wetgeving of digitalisering.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = {
                                if (!preferences.isGoogleSignedIn) {
                                    showAuthRequiredDialog = true
                                } else if (!preferences.communityRulesAccepted) {
                                    showRulesDialog = true
                                } else {
                                    showNewTopicDialog = true
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nieuw onderwerp starten")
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
                            onToggleLike = { viewModel.toggleLikeTopic(topic.id) },
                            onToggleBookmark = { viewModel.toggleBookmarkTopic(topic.id) },
                            onClick = { viewModel.selectForumTopic(topic) },
                            onReport = { reportingTopic = topic },
                            onBlock = { blockingTopic = topic }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(72.dp))
                    }
                }
            }
        }

        // FAB: New Topic (Gated: requires Google Sign-In & Code of Conduct acceptance)
        FloatingActionButton(
            onClick = {
                if (!preferences.isGoogleSignedIn) {
                    showAuthRequiredDialog = true
                } else if (!preferences.communityRulesAccepted) {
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
            Icon(imageVector = Icons.Default.Add, contentDescription = "Nieuw gesprek")
        }
    }

    // Google Sign-In Required Dialog for Community Posting
    if (showAuthRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showAuthRequiredDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = HeritageGoldDark)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Aanmelden vereist",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            text = {
                Text(
                    text = "Om onderwerpen of reacties te plaatsen op het vakforum is een geverifieerd Google-account vereist conform het communitybeleid.",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAuthRequiredDialog = false
                        viewModel.signInWithGoogle()
                    },
                    modifier = Modifier.testTag("btn_auth_required_signin")
                ) {
                    Text("Aanmelden met Google")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAuthRequiredDialog = false }) {
                    Text("Annuleren")
                }
            }
        )
    }

    // Community Rules Acceptance Dialog
    if (showRulesDialog) {
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = HeritageGoldDark)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ArchiefHub Gedragscode",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            text = {
                Text(
                    text = "Om deel te nemen aan het vakforum vragen wij alle professionals akkoord te gaan met collegiaal respect, bronvermelding en AVG-naleving.",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.acceptCommunityRules()
                        showRulesDialog = false
                        showNewTopicDialog = true
                    },
                    modifier = Modifier.testTag("btn_accept_rules")
                ) {
                    Text("Ik ga akkoord")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRulesDialog = false }) {
                    Text("Annuleren")
                }
            }
        )
    }

    // Create New Topic Dialog
    if (showNewTopicDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newContent by remember { mutableStateOf("") }
        var newAuthorName by remember { mutableStateOf(preferences.userName ?: "") }
        var newAuthorOrg by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showNewTopicDialog = false },
            title = {
                Text(
                    text = "Nieuw onderwerp starten",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Titel") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("input_topic_title")
                    )
                    OutlinedTextField(
                        value = newContent,
                        onValueChange = { newContent = it },
                        label = { Text("Uw vraag of stelling") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("input_topic_content")
                    )
                    OutlinedTextField(
                        value = newAuthorName,
                        onValueChange = { newAuthorName = it },
                        label = { Text("Uw naam") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = newAuthorOrg,
                        onValueChange = { newAuthorOrg = it },
                        label = { Text("Organisatie") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank() && newContent.isNotBlank()) {
                            val cleanAuthor = newAuthorName.trim().ifBlank { "Archiefprofessional" }
                            val cleanOrg = newAuthorOrg.trim().ifBlank { "Onafhankelijk" }
                            viewModel.createTopic(newTitle, newContent, cleanAuthor, cleanOrg)
                            showNewTopicDialog = false
                        }
                    },
                    enabled = newTitle.isNotBlank() && newContent.isNotBlank(),
                    modifier = Modifier.testTag("btn_submit_topic")
                ) {
                    Text("Plaatsen")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewTopicDialog = false }) {
                    Text("Annuleren")
                }
            }
        )
    }

    // Report Dialog
    reportingTopic?.let { topic ->
        var selectedReason by remember { mutableStateOf("Ongepaste inhoud") }
        val reasons = listOf("Ongepaste inhoud", "Spam of reclame", "Auteursrechtschending", "Desinformatie")

        AlertDialog(
            onDismissRequest = { reportingTopic = null },
            title = {
                Text(
                    text = "Bericht melden bij moderatie",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column {
                    reasons.forEach { r ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedReason = r }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(selected = selectedReason == r, onClick = { selectedReason = r })
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = r, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.reportContent(topic.id, "FORUM_TOPIC", selectedReason)
                        reportingTopic = null
                    },
                    modifier = Modifier.testTag("btn_confirm_report")
                ) {
                    Text("Melden")
                }
            },
            dismissButton = {
                TextButton(onClick = { reportingTopic = null }) {
                    Text("Annuleren")
                }
            }
        )
    }

    // Block User Dialog
    blockingTopic?.let { topic ->
        AlertDialog(
            onDismissRequest = { blockingTopic = null },
            title = {
                Text(
                    text = "Gebruiker blokkeren?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = "Weet u zeker dat u ${topic.authorName} wilt blokkeren? Berichten van deze auteur worden direct verborgen.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.blockUser(topic.authorId, topic.authorName)
                        blockingTopic = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_block")
                ) {
                    Text("Blokkeren")
                }
            },
            dismissButton = {
                TextButton(onClick = { blockingTopic = null }) {
                    Text("Annuleren")
                }
            }
        )
    }

    // Active Topic Detail Modal
    val selectedTopic by viewModel.selectedForumTopic.collectAsState()
    selectedTopic?.let { topic ->
        TopicDetailModal(
            topic = topic,
            viewModel = viewModel,
            onClose = { viewModel.selectForumTopic(null) }
        )
    }
}

@Composable
fun TopicCard(
    topic: ForumTopic,
    isLiked: Boolean,
    isBookmarked: Boolean,
    onToggleLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onClick: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val displayLikes = topic.likesCount + (if (isLiked) 1 else 0)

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
            // Author header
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
                            contentDescription = "Vastgepind",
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(48.dp).testTag("btn_topic_options_${topic.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opties",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rapporteer bericht") },
                            leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onReport()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Blokkeer auteur") },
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

            // Topic Title in 20sp Bold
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

            // Topic Content in 16sp Sans-Serif
            Text(
                text = topic.content,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(8.dp))

            // Footer controls: Timestamp, Like Heart, Comment Count, Bookmark
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = topic.timestamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Like Button (Interactive Heart)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { onToggleLike() }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("btn_like_topic_${topic.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isLiked) "Vind ik niet meer leuk" else "Vind ik leuk",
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

                    // Comment Count
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = topic.repliesCount.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Bookmark / Save Topic Button
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_bookmark_topic_${topic.id}")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Opgeslagen in favorieten" else "Bewaar onderwerp",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TopicDetailModal(
    topic: ForumTopic,
    viewModel: ArchiefViewModel,
    onClose: () -> Unit
) {
    val replies by viewModel.repository.getRepliesForTopic(topic.id).collectAsState(initial = emptyList())
    val preferences by viewModel.userPreferences.collectAsState()
    val statusNotice by viewModel.statusNotice.collectAsState()
    var replyText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column {
                ArchiefToastBanner(
                    message = statusNotice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vakdiscussie",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = HeritageGoldDark
                    )
                    TextButton(onClick = onClose) { Text("Sluiten") }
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
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 280.dp, max = 440.dp)
            ) {
                // Topic content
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
                            text = topic.content,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Reacties (${replies.size}):",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))

                val repliesListState = rememberLazyListState()
                val modalScope = rememberCoroutineScope()

                // Replies List
                LazyColumn(
                    state = repliesListState,
                    modifier = Modifier
                        .weight(1f)
                        .mouseDragScroll(repliesListState, modalScope),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (replies.isEmpty()) {
                        item {
                            Text(
                                text = "Nog geen reacties. Deel als eerste uw vakervaring!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    } else {
                        items(replies, key = { it.id }) { rep ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = CardDefaults.outlinedCardBorder(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "${rep.authorName} (${rep.authorInstitution}) • ${rep.timestamp}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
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

                // Reply composer (Gated: requires Google Sign-In)
                if (!preferences.isGoogleSignedIn) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Meld u aan met Google om te reageren.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = { viewModel.signInWithGoogle() },
                                modifier = Modifier.testTag("btn_modal_signin_to_reply")
                            ) {
                                Text("Aanmelden", style = MaterialTheme.typography.labelSmall)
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
                            placeholder = { Text("Plaats een reactie…", style = MaterialTheme.typography.bodyMedium) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_reply_text"),
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                if (replyText.isNotBlank()) {
                                    viewModel.addReplyToSelectedTopic(
                                        content = replyText,
                                        authorName = preferences.userName?.takeIf { it.isNotBlank() } ?: "Archiefprofessional",
                                        authorInstitution = "Lid"
                                    )
                                    replyText = ""
                                }
                            },
                            enabled = replyText.isNotBlank(),
                            modifier = Modifier.testTag("btn_send_reply")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Plaats reactie",
                                tint = if (replyText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )
}
