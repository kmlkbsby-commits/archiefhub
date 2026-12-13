package com.example.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.auth.findActivity
import com.example.data.local.SavedItemEntity
import com.example.data.model.AppLanguage
import com.example.data.model.Country
import com.example.domain.compliance.ExportFormat
import com.example.domain.compliance.GdprExportUiState
import com.example.domain.focus.FocusModeHelper
import com.example.ui.admin.AdminDashboardDialog
import com.example.ui.components.ArchiefWideDialog
import com.example.ui.components.BlockedUsersDialog
import com.example.ui.components.GdprExportDialog
import com.example.ui.components.LocationPermissionActionCard
import com.example.ui.components.PermanentDeleteAccountDialog
import com.example.ui.components.UgcTermsAcceptanceDialog
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.formatComplianceEpoch
import com.example.ui.roadmap.education.EducationAndInstitutionDialog
import com.example.ui.roadmap.map.ArchiveMapDialog
import com.example.ui.roadmap.media.ArchivalMediaWorkspaceDialog
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.ui.viewmodel.RoadmapViewModel
import com.example.util.AppStrings
import com.example.util.LocalizedStrings
import com.example.util.RoadmapStringsRegistry
import com.example.util.ShareUtil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: ArchiefViewModel,
    onOpenCountryPicker: () -> Unit,
    modifier: Modifier = Modifier,
    roadmapViewModel: RoadmapViewModel? = null
) {
    val context = LocalContext.current
    val activeRoadmapVm = roadmapViewModel ?: remember(context) {
        RoadmapViewModel.createForTest(context.applicationContext as android.app.Application)
    }
    val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val isVerifiedAdmin by viewModel.isVerifiedAdmin.collectAsStateWithLifecycle()
    val isAuthLoading by viewModel.isAuthLoading.collectAsStateWithLifecycle()
    val reportedTopics by viewModel.reportedTopics.collectAsStateWithLifecycle()
    val archivalUsers by viewModel.archivalUsers.collectAsStateWithLifecycle()
    val recentlyViewed by viewModel.recentlyViewed.collectAsStateWithLifecycle()
    val isDetectingLocation by viewModel.isDetectingLocation.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val gdprExportState by viewModel.gdprExportState.collectAsStateWithLifecycle()
    val accountDeletionState by viewModel.accountDeletionState.collectAsStateWithLifecycle()

    val lang = preferences.selectedLanguageCode
    val strings = AppStrings.get(lang)
    val rStrings = RoadmapStringsRegistry.get(lang)
    val isSignedIn = firebaseUser != null

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showAdminDashboard by remember { mutableStateOf(false) }
    var showBugReportDialog by remember { mutableStateOf(false) }
    var showGdprExportDialog by remember { mutableStateOf(false) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    var showUgcTermsDialog by remember { mutableStateOf(false) }
    var showMediaWorkspaceDialog by remember { mutableStateOf(false) }
    var showEducationDialog by remember { mutableStateOf(false) }
    var showArchiveMapDialog by remember { mutableStateOf(false) }
    var pendingExportToSave by remember { mutableStateOf<GdprExportUiState.Success?>(null) }
    var viewingSavedItem by remember { mutableStateOf<SavedItemEntity?>(null) }

    fun writeExportToUri(uri: Uri?) {
        val export = pendingExportToSave
        pendingExportToSave = null
        if (uri == null || export == null) return
        try {
            val wrote = context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(export.serializedContent.toByteArray(Charsets.UTF_8))
                stream.flush()
                true
            } ?: false
            viewModel.postNotice(
                if (wrote) strings.compliance.gdprFileSavedNotice else strings.compliance.gdprFileSaveErrorNotice
            )
        } catch (_: Exception) {
            viewModel.postNotice(strings.compliance.gdprFileSaveErrorNotice)
        }
    }

    val jsonSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> writeExportToUri(uri) }

    val csvSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> writeExportToUri(uri) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
            .fillMaxSize()
            .adaptiveScroll(listState, coroutineScope)
            .testTag("profile_screen")
    ) {
        // Account Header Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                border = CardDefaults.outlinedCardBorder(),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = if (isSignedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isSignedIn) {
                                        firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                                            ?: preferences.userName
                                            ?: firebaseUser?.email?.substringBefore("@")
                                            ?: strings.signedInBadge
                                    } else {
                                        strings.guestAccountTitle
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isSignedIn) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = strings.signedInBadge,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isSignedIn) {
                                    firebaseUser?.email ?: preferences.userEmail ?: ""
                                } else {
                                    strings.guestAccountSubtitle
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isSignedIn) Icons.Default.CheckCircle else Icons.Default.Security,
                                contentDescription = null,
                                tint = if (isSignedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isSignedIn) strings.signedInBadge else strings.signInOptionalNote,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (isSignedIn) {
                            OutlinedButton(
                                onClick = { viewModel.signOutFromGoogle() },
                                enabled = !isAuthLoading,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("btn_sign_out_google")
                            ) {
                                if (isAuthLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = strings.signOut,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        } else {
                            Button(
                                onClick = { viewModel.signInWithGoogle(context.findActivity() ?: context) },
                                enabled = !isAuthLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("btn_open_google_signin")
                            ) {
                                if (isAuthLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Mail,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.signInWithGoogleBtn,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section: Reading List
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${strings.readingListTitle} (${savedItems.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (savedItems.isNotEmpty()) {
                        Text(
                            text = strings.readingListOfflineBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = HeritageGoldDark,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        if (savedItems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = strings.readingListEmpty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(savedItems, key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewingSavedItem = item }
                        .testTag("saved_item_${item.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${item.sourceName} • ${item.dateDisplay} • ${strings.localizeCategory(item.category)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.removeSavedItem(item.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_remove_saved_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = strings.remove,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Section: Recently Viewed
        if (recentlyViewed.isNotEmpty()) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${strings.recentlyViewedTitle} (${recentlyViewed.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2
                        )
                        TextButton(
                            onClick = { viewModel.clearRecentlyViewed() },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_profile_clear_recent")
                        ) {
                            Text(strings.clearAll, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(10.dp),
                        border = CardDefaults.outlinedCardBorder(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            recentlyViewed.take(5).forEach { recent ->
                                Text(
                                    text = "• ${recent.title} (${recent.sourceName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section: Preferences
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = strings.preferencesTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onOpenCountryPicker() }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.settingCountry, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = Country.ALL.find { it.code == preferences.selectedCountryCode }
                                    ?.let { "${it.flag} ${it.displayName(lang)}" }
                                    ?: Country.localizedName("NL", lang),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 170.dp)
                            )
                        }

                        LocationPermissionActionCard(
                            languageCode = lang,
                            hasPreviouslyRequested = preferences.hasRequestedLocationPermission,
                            isDetecting = isDetectingLocation,
                            onMarkPermissionRequested = { viewModel.markLocationPermissionRequested() },
                            onDetectRegion = { viewModel.detectDeviceRegion(context) },
                            onSettingsLaunchFailed = { viewModel.postNotice(strings.settingsUnavailableNotice) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showLanguageDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.settingLanguage, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = AppLanguage.ALL.find { it.code == lang }?.displayName ?: "Nederlands",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 170.dp)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showThemeDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.settingTheme, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = when (preferences.isDarkMode) {
                                    true -> strings.themeDark
                                    false -> strings.themeLight
                                    null -> strings.themeSystem
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 170.dp)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(strings.settingQuietHours, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = if (FocusModeHelper.shouldDeferBackgroundSync(preferences.quietHoursEnabled)) {
                                            strings.focusFaq.quietHoursActiveBadge
                                        } else {
                                            strings.focusFaq.quietHoursScheduleDesc
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = preferences.quietHoursEnabled,
                                onCheckedChange = { viewModel.setQuietHours(it) },
                                modifier = Modifier.testTag("switch_quiet_hours")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.CenterFocusStrong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(strings.focusFaq.focusModeTitle, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        strings.focusFaq.focusModeSubtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = preferences.focusModeEnabled,
                                onCheckedChange = { viewModel.setFocusModeEnabled(it) },
                                modifier = Modifier.testTag("switch_profile_focus_mode")
                            )
                        }

                        if (preferences.focusModeEnabled || preferences.focusTopics.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.focusFaq.focusTopicsHeader,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FocusModeHelper.SUPPORTED_TOPICS.forEachIndexed { idx, topic ->
                                        val selected = preferences.focusTopics.contains(topic)
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.toggleFocusTopic(topic) },
                                            label = { Text(strings.localizeCategory(topic), style = MaterialTheme.typography.labelMedium) },
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("profile_focus_topic_$idx")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section: Privacy, GDPR & Support
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = strings.avgPrivacySection,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showPolicyDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.privacyPolicyBtn, style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showTermsDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.termsSourcesBtn, style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showUgcTermsDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_profile_terms_status"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = HeritageGoldDark)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(strings.compliance.termsStatusRowTitle, style = MaterialTheme.typography.bodyMedium)
                                    val acceptedDate = formatComplianceEpoch(preferences.acceptedTermsAtEpochMillis)
                                    Text(
                                        text = if (preferences.hasAcceptedCurrentTerms && acceptedDate != null) {
                                            "${strings.compliance.termsAcceptedStatusPrefix} $acceptedDate"
                                        } else {
                                            strings.compliance.termsNotAcceptedStatus
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = if (preferences.hasAcceptedCurrentTerms) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showBlockedUsersDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_manage_blocked_users"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = strings.compliance.blockedUsersSubtitle(blockedUsers.size),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable {
                                    viewModel.resetGdprExportState()
                                    showGdprExportDialog = true
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_avg_export"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.exportDataBtn, style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showBugReportDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_open_bug_report"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.BugReport, contentDescription = null, tint = HeritageGoldDark)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.reportBugTitle, style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable {
                                    viewModel.resetAccountDeletionState()
                                    showDeleteConfirmDialog = true
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_profile_delete_account"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.deleteAccountBtn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Section: Roadmap & Modular Labs
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = rStrings.roadmapSectionTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = rStrings.roadmapSectionSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showMediaWorkspaceDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_open_roadmap_media"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(rStrings.mediaWorkspaceTitle, style = MaterialTheme.typography.bodyMedium)
                                Text(rStrings.mediaWorkspaceSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showEducationDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_open_roadmap_education"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(rStrings.educationModeTitle, style = MaterialTheme.typography.bodyMedium)
                                Text(rStrings.educationModeSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showArchiveMapDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_open_roadmap_map"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(rStrings.archiveMapTitle, style = MaterialTheme.typography.bodyMedium)
                                Text(rStrings.archiveMapSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Section: Admin Panel (Strictly visible to verified platform administrators only)
        if (isVerifiedAdmin) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.adminSectionTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = strings.adminVerifiedBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showAdminDashboard = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_open_admin_dashboard"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = strings.openAdminPanelBtn,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    val pendingReports = reportedTopics.count {
                                        val s = it.status.trim().uppercase()
                                        s == "PENDING" || s == "IN BEHANDELING" || s.isBlank()
                                    }
                                    Text(
                                        text = "${strings.adminReportsTab}: $pendingReports",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = if (pendingReports > 0) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showLanguageDialog) {
        val scrollState = rememberScrollState()
        ArchiefWideDialog(
            onDismissRequest = { showLanguageDialog = false },
            maxWidth = 480.dp,
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.settingLanguage,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showLanguageDialog = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = { showLanguageDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.close)
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
            ) {
                AppLanguage.ALL.forEach { appLang ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                                viewModel.setLanguage(appLang.code)
                                showLanguageDialog = false
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = lang == appLang.code,
                            onClick = {
                                viewModel.setLanguage(appLang.code)
                                showLanguageDialog = false
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = appLang.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        val scrollState = rememberScrollState()
        ArchiefWideDialog(
            onDismissRequest = { showThemeDialog = false },
            maxWidth = 480.dp,
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.settingTheme,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showThemeDialog = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = { showThemeDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.close)
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
            ) {
                listOf(
                    "SYSTEM" to strings.themeSystem,
                    "LIGHT" to strings.themeLight,
                    "DARK" to strings.themeDark
                ).forEach { (mode, label) ->
                    val isSelected = when (mode) {
                        "LIGHT" -> preferences.isDarkMode == false
                        "DARK" -> preferences.isDarkMode == true
                        else -> preferences.isDarkMode == null
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                                viewModel.setThemeMode(mode)
                                showThemeDialog = false
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = {
                                viewModel.setThemeMode(mode)
                                showThemeDialog = false
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showUgcTermsDialog) {
        UgcTermsAcceptanceDialog(
            strings = strings,
            isCurrentVersionAccepted = preferences.hasAcceptedCurrentTerms,
            acceptedAtEpochMillis = preferences.acceptedTermsAtEpochMillis,
            onConfirm = {
                viewModel.acceptCommunityRules()
                showUgcTermsDialog = false
            },
            onDismiss = { showUgcTermsDialog = false }
        )
    }

    if (showBlockedUsersDialog) {
        BlockedUsersDialog(
            strings = strings,
            blockedUsers = blockedUsers,
            onUnblock = { userId -> viewModel.unblockUser(userId) },
            onDismiss = { showBlockedUsersDialog = false }
        )
    }

    if (showGdprExportDialog) {
        GdprExportDialog(
            strings = strings,
            exportState = gdprExportState,
            onGenerate = { format -> viewModel.generateGdprExport(format) },
            onSaveToDevice = { export ->
                pendingExportToSave = export
                if (export.format == ExportFormat.JSON) {
                    jsonSaveLauncher.launch(export.fileName)
                } else {
                    csvSaveLauncher.launch(export.fileName)
                }
            },
            onShareFile = { export ->
                val shared = ShareUtil.shareExportFile(
                    context = context,
                    fileName = export.fileName,
                    content = export.serializedContent,
                    mimeType = export.format.mimeType,
                    subject = strings.compliance.gdprExportDialogTitle,
                    languageCode = lang
                )
                if (!shared) {
                    viewModel.postNotice(strings.shareUnavailableNotice)
                }
            },
            onDismiss = {
                showGdprExportDialog = false
                viewModel.resetGdprExportState()
            }
        )
    }

    if (showDeleteConfirmDialog) {
        PermanentDeleteAccountDialog(
            strings = strings,
            deletionState = accountDeletionState,
            onConfirmDelete = { viewModel.deleteAccount() },
            onReauthenticate = { viewModel.reauthenticateForDeletion(context.findActivity() ?: context) },
            onDeletionCompleted = {
                showDeleteConfirmDialog = false
                viewModel.resetAccountDeletionState()
            },
            onDismiss = {
                showDeleteConfirmDialog = false
                viewModel.resetAccountDeletionState()
            }
        )
    }

    if (showMediaWorkspaceDialog) {
        val mediaState by activeRoadmapVm.mediaUiState.collectAsStateWithLifecycle()
        val playbackState by activeRoadmapVm.playbackState.collectAsStateWithLifecycle()
        ArchivalMediaWorkspaceDialog(
            languageCode = lang,
            uiState = mediaState,
            playbackState = playbackState,
            onSelectAsset = { activeRoadmapVm.selectMediaAsset(it) },
            onTogglePlayPause = { activeRoadmapVm.togglePlayPause(it) },
            onSeekTo = { activeRoadmapVm.seekMediaTo(it) },
            onSetSpeed = { activeRoadmapVm.setPlaybackSpeed(it) },
            onRequestTranscription = { activeRoadmapVm.requestTranscription(it, lang) },
            onOpenIiifManifest = { url -> viewModel.openSecureLink(context, url) },
            onDismiss = { showMediaWorkspaceDialog = false }
        )
    }

    if (showEducationDialog) {
        val instState by activeRoadmapVm.institutionalState.collectAsStateWithLifecycle()
        val eduState by activeRoadmapVm.educationUiState.collectAsStateWithLifecycle()
        EducationAndInstitutionDialog(
            languageCode = lang,
            institutionalState = instState,
            educationUiState = eduState,
            onSelectDomain = { activeRoadmapVm.selectEducationDomain(it) },
            onStartQuiz = { activeRoadmapVm.startCaseStudyQuiz(it) },
            onSubmitAnswer = { sId, qId, optId -> activeRoadmapVm.submitQuizAnswer(sId, qId, optId) },
            onDismissQuiz = { activeRoadmapVm.dismissQuizSession() },
            onDismiss = { showEducationDialog = false }
        )
    }

    if (showArchiveMapDialog) {
        val mapState by activeRoadmapVm.archiveMapUiState.collectAsStateWithLifecycle()
        val mapFilter by activeRoadmapVm.mapFilter.collectAsStateWithLifecycle()
        ArchiveMapDialog(
            languageCode = lang,
            uiState = mapState,
            filter = mapFilter,
            onQueryChange = { activeRoadmapVm.updateMapQuery(it) },
            onProvinceChange = { activeRoadmapVm.updateMapProvince(it) },
            onToggleOaiOnly = { activeRoadmapVm.toggleMapOaiOnly() },
            onToggleProximity = { activeRoadmapVm.toggleSortByProximity(context) },
            onRefreshLocation = { activeRoadmapVm.refreshMapLocation(context) },
            onSelectPin = { activeRoadmapVm.selectMapInstitution(it) },
            onOpenUrl = { url -> viewModel.openSecureLink(context, url) },
            onDismiss = { showArchiveMapDialog = false }
        )
    }

    if (showPolicyDialog) {
        ArchiefWideDialog(
            onDismissRequest = { showPolicyDialog = false },
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.privacyPolicyBtn,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showPolicyDialog = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = { showPolicyDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.close)
                }
            }
        ) {
            Text(
                text = strings.privacyPolicyBody,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            )
        }
    }

    if (showTermsDialog) {
        ArchiefWideDialog(
            onDismissRequest = { showTermsDialog = false },
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.termsSourcesBtn,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showTermsDialog = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = { showTermsDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.close)
                }
            }
        ) {
            Text(
                text = strings.termsSourcesBody,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            )
        }
    }

    viewingSavedItem?.let { item ->
        ArchiefWideDialog(
            onDismissRequest = { viewingSavedItem = null },
            header = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.localizeCategory(item.category),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = HeritageGoldDark
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    IconButton(
                        onClick = { viewingSavedItem = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = { viewingSavedItem = null },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.close)
                }
                if (item.sourceUrl.isNotBlank()) {
                    Button(
                        onClick = { viewModel.openSecureLink(context, item.sourceUrl) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(strings.viewAtSource)
                    }
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = item.summary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${strings.sourcesLabel} ${item.sourceName} • ${item.dateDisplay}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showAdminDashboard && isVerifiedAdmin) {
        AdminDashboardDialog(
            reportedTopics = reportedTopics,
            archivalUsers = archivalUsers,
            languageCode = lang,
            onResolveReport = { report, removeContent ->
                viewModel.resolveReport(report, removeContent)
            },
            onDismiss = { showAdminDashboard = false }
        )
    }

    if (showBugReportDialog) {
        BugReportDialog(
            strings = strings,
            onSubmit = { category, description ->
                viewModel.submitBugReport(category, description)
                showBugReportDialog = false
            },
            onDismiss = { showBugReportDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BugReportDialog(
    strings: LocalizedStrings,
    onSubmit: (category: String, description: String) -> Unit,
    onDismiss: () -> Unit
) {
    val categories = strings.bugCategories
    var selectedCategory by remember(categories) { mutableStateOf(categories.first()) }
    var description by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    ArchiefWideDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("bug_report_dialog"),
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.BugReport, contentDescription = null, tint = HeritageGoldDark)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = strings.reportBugTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = strings.close)
                }
            }
        },
        actions = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(strings.cancel)
            }
            Button(
                onClick = { onSubmit(selectedCategory, description) },
                enabled = description.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("btn_submit_bug_report")
            ) {
                Text(strings.bugSendBtn)
            }
        }
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
        ) {
            Text(
                text = strings.reportBugSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            categories.forEach { cat ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { selectedCategory = cat }
                        .padding(vertical = 2.dp)
                ) {
                    RadioButton(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(strings.bugDescriptionLabel) },
                placeholder = { Text(strings.bugDescriptionHint) },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_bug_description")
            )
        }
    }
}
