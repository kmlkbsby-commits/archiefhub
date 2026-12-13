@file:OptIn(ExperimentalLayoutApi::class)

package com.example.ui.roadmap.education

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.education.ArchivalTopicDomain
import com.example.domain.education.CaseStudy
import com.example.domain.education.EducationUiState
import com.example.domain.education.InstitutionalContextUiState
import com.example.domain.education.LearningProgressSummary
import com.example.domain.education.QuizSession
import com.example.ui.components.ArchiefWideDialog
import com.example.ui.theme.HeritageGoldDark
import com.example.util.AppStrings
import com.example.util.RoadmapStrings
import com.example.util.RoadmapStringsRegistry

@Composable
fun EducationAndInstitutionDialog(
    languageCode: String,
    institutionalState: InstitutionalContextUiState,
    educationUiState: EducationUiState,
    onSelectDomain: (ArchivalTopicDomain?) -> Unit,
    onStartQuiz: (String) -> Unit,
    onSubmitAnswer: (sessionId: String, questionId: String, selectedOptionId: String) -> Unit,
    onDismissQuiz: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(languageCode)
    val rStrings = RoadmapStringsRegistry.get(languageCode)

    ArchiefWideDialog(
        onDismissRequest = onDismiss,
        maxWidth = 620.dp,
        modifier = Modifier.testTag("education_institution_dialog"),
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
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        tint = HeritageGoldDark
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = rStrings.educationModeTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = rStrings.educationModeSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                Text(strings.close)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InstitutionalContextCard(
                state = institutionalState,
                rStrings = rStrings
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            when (educationUiState) {
                is EducationUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is EducationUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = educationUiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                is EducationUiState.Empty -> {
                    DomainFilterRow(
                        selectedDomain = educationUiState.selectedDomain,
                        rStrings = rStrings,
                        onSelectDomain = onSelectDomain
                    )
                    EducationEmptyCard(rStrings = rStrings)
                }

                is EducationUiState.Success -> {
                    val activeSession = educationUiState.activeSession
                    if (activeSession != null) {
                        QuizSessionPanel(
                            session = activeSession,
                            rStrings = rStrings,
                            onSelectOption = { qId, optId ->
                                onSubmitAnswer(activeSession.sessionId, qId, optId)
                            },
                            onBackToStudies = onDismissQuiz
                        )
                    } else {
                        EducationProgressCard(
                            progress = educationUiState.progress,
                            rStrings = rStrings
                        )
                        DomainFilterRow(
                            selectedDomain = educationUiState.selectedDomain,
                            rStrings = rStrings,
                            onSelectDomain = onSelectDomain
                        )
                        if (educationUiState.caseStudies.isEmpty()) {
                            EducationEmptyCard(rStrings = rStrings)
                        } else {
                            educationUiState.caseStudies.forEach { study ->
                                CaseStudyCard(
                                    study = study,
                                    isCompleted = study.id in educationUiState.progress.completedCaseStudyIds,
                                    rStrings = rStrings,
                                    onStartQuiz = { onStartQuiz(study.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InstitutionalContextCard(
    state: InstitutionalContextUiState,
    rStrings: RoadmapStrings,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("institutional_context_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Apartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = rStrings.institutionContextTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            when (state) {
                is InstitutionalContextUiState.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                is InstitutionalContextUiState.Unaffiliated -> {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("institution_unaffiliated_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = rStrings.institutionUnaffiliatedTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = rStrings.institutionUnaffiliatedBody,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is InstitutionalContextUiState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                is InstitutionalContextUiState.Active -> {
                    val ctx = state.context
                    val org = ctx.activeOrganization
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (org.verified) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = org.organizationName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "${rStrings.tierLabel(org.tier)} • ${rStrings.roleLabel(ctx.currentUserRole)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "${rStrings.institutionQuotaHeader}: ${org.quota.maxSeats} seats • ${org.quota.htrMonthlyPagesLimit} HTR p/mo • ${org.quota.asrMonthlyMinutesLimit} ASR min/mo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = rStrings.institutionWorkspacesHeader,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    if (ctx.workspaces.isEmpty()) {
                        Text(
                            text = rStrings.institutionNoWorkspaces,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        ctx.workspaces.forEach { ws ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(ws.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                    Text(ws.standardFocus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DomainFilterRow(
    selectedDomain: ArchivalTopicDomain?,
    rStrings: RoadmapStrings,
    onSelectDomain: (ArchivalTopicDomain?) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            FilterChip(
                selected = selectedDomain == null,
                onClick = { onSelectDomain(null) },
                label = { Text(rStrings.educationAllDomainsChip) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
        }
        items(ArchivalTopicDomain.entries) { domain ->
            FilterChip(
                selected = selectedDomain == domain,
                onClick = { onSelectDomain(domain) },
                label = { Text(rStrings.domainLabel(domain)) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
        }
    }
}

@Composable
private fun EducationEmptyCard(rStrings: RoadmapStrings) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("education_empty_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = rStrings.educationEmptyTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = rStrings.educationEmptyBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EducationProgressCard(
    progress: LearningProgressSummary,
    rStrings: RoadmapStrings
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("education_progress_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = rStrings.educationProgressTitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${rStrings.educationCompletedLabel}: ${progress.completedCaseStudyIds.size}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = "${rStrings.educationAvgScoreLabel}: ${progress.averageScorePercent.toInt()}%",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CaseStudyCard(
    study: CaseStudy,
    isCompleted: Boolean,
    rStrings: RoadmapStrings,
    onStartQuiz: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("case_study_card_${study.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        text = rStrings.domainLabel(study.domain),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        text = "${rStrings.difficultyLabel(study.difficulty)} • ${study.estimatedMinutes} ${rStrings.educationMinutesSuffix}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = study.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = study.scenarioDescription,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${rStrings.educationStandardCitationPrefix} ${study.standardReference} (${study.sourceInstitution})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Button(
                onClick = onStartQuiz,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("btn_start_quiz_${study.id}")
            ) {
                Text(rStrings.educationStartQuizBtn)
            }
        }
    }
}

@Composable
fun QuizSessionPanel(
    session: QuizSession,
    rStrings: RoadmapStrings,
    onSelectOption: (questionId: String, optionId: String) -> Unit,
    onBackToStudies: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quiz_session_panel")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (session.isCompleted) {
                Text(
                    text = rStrings.educationQuizFinishedTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${rStrings.educationAvgScoreLabel}: ${session.scorePercent}%",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.testTag("quiz_final_score_text")
                )
                session.questions.forEach { q ->
                    val ans = session.answers[q.id]
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (ans?.isCorrect == true) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(q.prompt, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            Text(q.explanation, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${rStrings.educationStandardCitationPrefix} ${q.standardCitation}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onBackToStudies,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("btn_quiz_back_to_studies")
                ) {
                    Text(rStrings.educationQuizBackBtn)
                }
            } else {
                val question = session.questions.getOrNull(session.currentIndex)
                if (question != null) {
                    Text(
                        text = "${rStrings.educationQuizProgressPrefix} ${session.currentIndex + 1} / ${session.questions.size}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = HeritageGoldDark
                    )
                    LinearProgressIndicator(
                        progress = { ((session.currentIndex + 1).toFloat() / session.questions.size.coerceAtLeast(1)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = question.prompt,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    question.options.forEach { option ->
                        val selected = session.answers[question.id]?.selectedOptionId == option.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onSelectOption(question.id, option.id) }
                                .padding(vertical = 4.dp)
                                .testTag("quiz_option_${option.id}")
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectOption(question.id, option.id) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = option.text,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
