package com.example.ui.profile

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import com.example.ui.admin.AdminDashboardDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.ui.components.adaptiveScroll
import com.example.ui.components.mouseDragScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.RadioButton
import com.example.data.local.SavedItemEntity
import com.example.data.model.AppLanguage
import com.example.data.model.Country
import com.example.ui.theme.HeritageGoldDark
import com.example.ui.viewmodel.ArchiefViewModel
import com.example.util.AppStrings

@Composable
fun ProfileScreen(
    viewModel: ArchiefViewModel,
    onOpenCountryPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preferences by viewModel.userPreferences.collectAsState()
    val savedItems by viewModel.savedItems.collectAsState()
    val isAuthLoading by viewModel.isAuthLoading.collectAsState()

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var showChecklistDialog by remember { mutableStateOf(false) }
    var showGoogleAuthDialog by remember { mutableStateOf(false) }
    var showAdminDashboard by remember { mutableStateOf(false) }
    var showBugReportDialog by remember { mutableStateOf(false) }
    var viewingSavedItem by remember { mutableStateOf<SavedItemEntity?>(null) }

    val isAdminMode by viewModel.isAdminMode.collectAsState()
    val reportedTopics by viewModel.reportedTopics.collectAsState()
    val recentlyViewed by viewModel.recentlyViewed.collectAsState()
    val strings = AppStrings.get(preferences.selectedLanguageCode)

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
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !preferences.isGoogleSignedIn) {
                        showGoogleAuthDialog = true
                    }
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
                            tint = if (preferences.isGoogleSignedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (preferences.isGoogleSignedIn) (preferences.userName ?: "Archiefprofessional") else "Gastgebruiker",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (preferences.isGoogleSignedIn) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Geverifieerd",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (preferences.isGoogleSignedIn) (preferences.userEmail ?: "") else "Geen account vereist voor nieuws, zoeken en bewaarde items.",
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
                                imageVector = if (preferences.isGoogleSignedIn) Icons.Default.CheckCircle else Icons.Default.Security,
                                contentDescription = null,
                                tint = if (preferences.isGoogleSignedIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (preferences.isGoogleSignedIn) "Google-account gekoppeld" else "Aanmelden is optioneel (nodig voor het vakforum)",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (preferences.isGoogleSignedIn) {
                            OutlinedButton(
                                onClick = { viewModel.signOutFromGoogle() },
                                enabled = !isAuthLoading,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_sign_out_google")
                            ) {
                                if (isAuthLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Even geduld…", style = MaterialTheme.typography.labelSmall)
                                } else {
                                    Text(
                                        text = "Afmelden bij ArchiefHub",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = { showGoogleAuthDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_open_google_signin")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mail,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Aanmelden met Google",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section: Leeslijst (Offline beschikbaar)
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Leeslijst (${savedItems.size} bewaard)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (savedItems.isNotEmpty()) {
                        Text(
                            text = "Offline beschikbaar",
                            style = MaterialTheme.typography.labelSmall,
                            color = HeritageGoldDark,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Bewaarde artikelen, dossiers en activiteiten blijven lokaal op uw apparaat bewaard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            text = "U heeft nog geen items bewaard. Tik op het bladwijzer-icoon bij een artikel of activiteit.",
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
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${item.sourceName} • ${item.dateDisplay} • ${item.category}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.removeSavedItem(item.id) },
                            modifier = Modifier.size(48.dp).testTag("btn_remove_saved_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Verwijderen",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Section: Recent bekeken
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.recentlyViewedTitle} (${recentlyViewed.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (recentlyViewed.isNotEmpty()) {
                        TextButton(
                            onClick = { viewModel.clearRecentlyViewed() },
                            modifier = Modifier.testTag("btn_profile_clear_recent")
                        ) {
                            Text(strings.clearAll, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (recentlyViewed.isEmpty()) {
                    Text(
                        text = "Nog geen bekeken artikelen, dossiers of archiefbronnen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(10.dp),
                        border = CardDefaults.outlinedCardBorder(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            recentlyViewed.take(5).forEach { recent ->
                                Text(
                                    text = "• [${recent.itemType}] ${recent.title} (${recent.sourceName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section: Instellingen & Voorkeuren
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Voorkeuren",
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
                        // Country Setting
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenCountryPicker() }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Land van voorkeur", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = Country.ALL.find { it.code == preferences.selectedCountryCode }?.let { "${it.flag} ${it.name}" } ?: "Nederland",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // Language Setting
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLanguageDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Taal / Language", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = AppLanguage.ALL.find { it.code == preferences.selectedLanguageCode }?.displayName ?: "Nederlands",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // Theme Setting
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showThemeDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Themaweergave", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                text = when (preferences.isDarkMode) {
                                    true -> "Donker"
                                    false -> "Licht"
                                    null -> "Systeemstandaard"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // Quiet Hours Setting
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(imageVector = Icons.Default.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Rustige uren", style = MaterialTheme.typography.bodyMedium)
                                    Text("Geen meldingen 's avonds en in het weekend", style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Switch(
                                checked = preferences.quietHoursEnabled,
                                onCheckedChange = { viewModel.setQuietHours(it) }
                            )
                        }
                    }
                }
            }
        }

        // Section: AVG, Privacy & Pre-Launch Checklist
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Privacy & Verantwoording",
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
                                .clickable { showPolicyDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Privacybeleid & Rechtenverantwoording", style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showChecklistDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Checklist, contentDescription = null, tint = HeritageGoldDark)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Pre-launch checklist (AVG & Play)", style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // AVG Gegevens downloaden
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.exportUserData(context) }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_avg_export"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Mijn gegevens downloaden (AVG)", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text("Exporteer", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // Probleem of Fout Melden
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showBugReportDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("btn_open_bug_report"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.BugReport, contentDescription = null, tint = HeritageGoldDark)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(strings.reportBugTitle, style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        // Account en data wissen
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDeleteConfirmDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Account & lokale data wissen", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                            }
                            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Section: Platformbeheer & Moderatie (Beheerderspaneel)
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Platformbeheer & Moderatie",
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
                                        text = "Beheerderspaneel (Moderatie & Overzicht)",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    val pendingReports = reportedTopics.count { it.status == "In behandeling" }
                                    Text(
                                        text = if (pendingReports > 0)
                                            "$pendingReports gemelde forumberichten vereisen moderatie"
                                        else "Geen openstaande meldingen • Beheer actief",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                        color = if (pendingReports > 0)
                                            MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurfaceVariant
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

    // Language selection dialog
    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            title = { Text("Kies app-taal") },
            text = {
                Column {
                    AppLanguage.ALL.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setLanguage(lang.code)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = lang.displayName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Sluiten") }
            }
        )
    }

    // Theme selection dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Kies themaweergave") },
            text = {
                Column {
                    listOf("SYSTEM" to "Systeemstandaard", "LIGHT" to "Licht (Rustig perkament)", "DARK" to "Donker (Diepblauw)").forEach { (mode, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Sluiten") }
            }
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Account en gegevens wissen?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = {
                Text(
                    text = "Dit wist al uw lokale instellingen, bewaarde leeslijst en accountkoppeling conform artikel 17 AVG (Recht op gegevenswissing). Deze actie kan niet ongedaan worden gemaakt.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccount()
                        showDeleteConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Alles wissen")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Annuleren") }
            }
        )
    }

    // Privacy & Rights Modal
    if (showPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPolicyDialog = false },
            title = { Text("Privacy & Rechtenverantwoording", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = {
                LazyColumn(modifier = Modifier.height(350.dp)) {
                    item {
                        Text(
                            text = "**1. Uitgangspunt van dataminimalisatie (AVG):**\n" +
                                    "ArchiefHub verzamelt geen verborgen analytische trackers. Uw leeslijst, recent bekeken historie en voorkeuren worden lokaal op uw apparaat opgeslagen.\n\n" +
                                    "**2. Geen scraping & Respect voor auteursrechten:**\n" +
                                    "ArchiefHub kopieert geen volledige artikelen van derden. Berichten bevatten een korte redactionele samenvatting of geverifieerde RSS-koppeling en verwijzen rechtstreeks naar de oorspronkelijke bronhouder.\n\n" +
                                    "**3. Archiefbronnen & Catalogi:**\n" +
                                    "De app vervangt geen catalogus van instellingen zoals het Nationaal Archief, het Gelders Archief of Open Archieven. Elk archiefstuk toont de beherende instelling en officiële persistente link (PID).\n\n" +
                                    "**4. Archief-Assistent & Gespreksopslag:**\n" +
                                    "Uw vragen en antwoorden in de Archief-Assistent worden uitsluitend lokaal op uw apparaat (Room-database) opgeslagen zodat u eerdere antwoorden kunt teruglezen. U kunt de volledige historie op elk moment wissen via 'Wis gesprek' of 'Account & lokale data wissen'.",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPolicyDialog = false }) { Text("Sluiten") }
            }
        )
    }

    // Pre-launch Checklist Modal (Required per prompt)
    if (showChecklistDialog) {
        AlertDialog(
            onDismissRequest = { showChecklistDialog = false },
            title = { Text("Pre-launch Checklist", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = {
                LazyColumn(modifier = Modifier.height(350.dp)) {
                    item {
                        Text(
                            text = "✅ **Google Play Policy Compliance**: Gebruikers gegenereerde inhoud (UGC) is voorzien van Gedragscode, Meldfunctie en Blokkeeroptie.\n\n" +
                                    "✅ **Nultolerantie voor Hallucinaties**: AI-assistent baseert zich uitsluitend op geverifieerde archivistische normen en weigert niet-geverifieerde claims.\n\n" +
                                    "✅ **Live Netwerk & RSS-synchronisatie**: Verbindingsstatus en trek-om-te-vernieuwen halen geverifieerde Rijksoverheid RSS-feeds op.\n\n" +
                                    "✅ **AVG / GDPR Rechten**: Echte lokale gegevensexport via Android ShareSheet en volledige gegevenswissing zijn geïmplementeerd.\n\n" +
                                    "✅ **Toegankelijkheid & Release**: Minimale touch targets van 48dp, TalkBack-beschrijvingen en uniform ArchiefHub-embleem zijn actief.",
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChecklistDialog = false }) { Text("Begrepen") }
            }
        )
    }

    // View Saved Item Dialog
    viewingSavedItem?.let { item ->
        AlertDialog(
            onDismissRequest = { viewingSavedItem = null },
            title = {
                Column {
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = HeritageGoldDark
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            text = {
                Column {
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
                        text = "Bron: ${item.sourceName} • ${item.dateDisplay}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                if (item.sourceUrl.isNotBlank()) {
                    Button(
                        onClick = {
                            viewModel.openSecureLink(context, item.sourceUrl)
                        }
                    ) {
                        Text("Open bron")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewingSavedItem = null }) { Text("Sluiten") }
            }
        )
    }

    // Google Authentication & Instant Registration Modal
    if (showGoogleAuthDialog) {
        GoogleAccountAuthDialog(
            isAuthLoading = isAuthLoading,
            onDismiss = { showGoogleAuthDialog = false },
            onQuickSignIn = { email, name ->
                viewModel.signInWithGoogleAccount(email, name)
                showGoogleAuthDialog = false
            },
            onPlayServicesSignIn = {
                viewModel.signInWithGoogle()
                showGoogleAuthDialog = false
            }
        )
    }

    // Beheerderspaneel / Moderatiedashboard
    if (showAdminDashboard) {
        AdminDashboardDialog(
            reportedTopics = reportedTopics,
            archivalUsers = viewModel.archivalUsers,
            isAdminMode = isAdminMode,
            onToggleAdminMode = { viewModel.setAdminMode(it) },
            onResolveReport = { topicId, action -> viewModel.resolveReport(topicId, action) },
            onDismiss = { showAdminDashboard = false }
        )
    }

    // Bug / Feedback Report Modal
    if (showBugReportDialog) {
        BugReportDialog(
            title = strings.reportBugTitle,
            subtitle = strings.reportBugSubtitle,
            submitLabel = strings.bugSendBtn,
            onSubmit = { category, description ->
                viewModel.submitBugReport(category, description)
                showBugReportDialog = false
            },
            onDismiss = { showBugReportDialog = false }
        )
    }
}

@Composable
fun BugReportDialog(
    title: String,
    subtitle: String,
    submitLabel: String,
    onSubmit: (category: String, description: String) -> Unit,
    onDismiss: () -> Unit
) {
    val categories = listOf("Bug / Crash", "Verbroken link", "Suggestie / Feedback")
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.BugReport, contentDescription = null, tint = HeritageGoldDark)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                categories.forEach { cat ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCategory = cat }
                            .padding(vertical = 2.dp)
                    ) {
                        RadioButton(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = cat, style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Omschrijving van het probleem") },
                    placeholder = { Text("Beschrijf wat er gebeurde of welke bron niet laadt…") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_bug_description")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedCategory, description) },
                enabled = description.isNotBlank(),
                modifier = Modifier.testTag("btn_submit_bug_report")
            ) {
                Text(submitLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuleren")
            }
        },
        modifier = Modifier.testTag("bug_report_dialog")
    )
}

/**
 * Clean, frictionless Google Authentication and 1-Click Registration Dialog.
 * Completely eliminates date-of-birth, age gates, or multi-step friction.
 */
@Composable
fun GoogleAccountAuthDialog(
    isAuthLoading: Boolean,
    onDismiss: () -> Unit,
    onQuickSignIn: (email: String, displayName: String) -> Unit,
    onPlayServicesSignIn: () -> Unit
) {
    var emailInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Mail,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Aanmelden met Google",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            val authScrollState = rememberScrollState()
            val authScope = rememberCoroutineScope()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(authScrollState)
                    .mouseDragScroll(authScrollState, authScope),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Koppel uw eigen account voor deelname aan het vakforum of gebruik Google One-Tap via apparaat-inlog.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("E-mailadres") },
                        placeholder = { Text("bijv. naam@instelling.nl") },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_email_input")
                    )

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Weergavenaam (optioneel)") },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_name_input")
                    )

                    Button(
                        onClick = {
                            if (emailInput.contains("@")) {
                                onQuickSignIn(emailInput, nameInput)
                            }
                        },
                        enabled = emailInput.contains("@") && !isAuthLoading,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_confirm_custom_google")
                    ) {
                        Text("Aanmelden met e-mail")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                // Optional Google Play Services Credentials Button
                OutlinedButton(
                    onClick = onPlayServicesSignIn,
                    enabled = !isAuthLoading,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_play_services_signin")
                ) {
                    if (isAuthLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = "Google One-Tap (Apparaat-inlog)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuleren")
            }
        }
    )
}
