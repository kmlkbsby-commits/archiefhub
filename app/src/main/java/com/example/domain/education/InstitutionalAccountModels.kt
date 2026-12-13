package com.example.domain.education

enum class InstitutionalRole {
    ORG_ADMIN,
    SENIOR_ARCHIVIST,
    ARCHIVIST,
    INSTRUCTOR,
    STUDENT_INTERN,
    VIEWER
}

enum class InstitutionalTier {
    MUNICIPAL,
    RHC,
    NATIONAL,
    UNIVERSITY_PROGRAM
}

enum class InstitutionalAction {
    MANAGE_WORKSPACES,
    MANAGE_CUSTOM_OAI,
    SUBMIT_TRANSCRIPTION_JOB,
    PUBLISH_CASE_STUDY,
    VIEW_ARCHIVES
}

data class InstitutionalAccessQuota(
    val maxSeats: Int,
    val maxOaiEndpoints: Int,
    val htrMonthlyPagesLimit: Int,
    val asrMonthlyMinutesLimit: Int,
    val sharedWorkspacesEnabled: Boolean
)

data class InstitutionalProfile(
    val organizationId: String,
    val organizationName: String,
    val registrationCode: String? = null,
    val domain: String,
    val tier: InstitutionalTier,
    val quota: InstitutionalAccessQuota,
    val verified: Boolean = false
)

data class SharedWorkspace(
    val workspaceId: String,
    val organizationId: String,
    val title: String,
    val standardFocus: String,
    val memberCount: Int,
    val createdAtEpochMillis: Long
)

data class InstitutionalContext(
    val activeOrganization: InstitutionalProfile,
    val currentUserRole: InstitutionalRole,
    val workspaces: List<SharedWorkspace> = emptyList()
)

sealed interface InstitutionalContextUiState {
    data object Loading : InstitutionalContextUiState
    data class Unaffiliated(val userEmail: String? = null) : InstitutionalContextUiState
    data class Active(val context: InstitutionalContext) : InstitutionalContextUiState
    data class Error(val message: String) : InstitutionalContextUiState
}
