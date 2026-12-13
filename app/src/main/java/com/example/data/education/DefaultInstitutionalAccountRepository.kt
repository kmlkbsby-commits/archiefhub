package com.example.data.education

import com.example.data.local.PreferencesManager
import com.example.domain.education.InstitutionalAccountRepository
import com.example.domain.education.InstitutionalContext
import com.example.domain.education.InstitutionalContextUiState
import com.example.domain.education.InstitutionalProfile
import com.example.domain.education.InstitutionalRole
import com.example.domain.education.SharedWorkspace
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultInstitutionalAccountRepository @Inject constructor(
    private val preferencesManager: PreferencesManager
) : InstitutionalAccountRepository {

    private val linkedOrganization = MutableStateFlow<Pair<InstitutionalProfile, InstitutionalRole>?>(null)
    private val workspaces = MutableStateFlow<List<SharedWorkspace>>(emptyList())

    override fun observeInstitutionalContext(): Flow<InstitutionalContextUiState> =
        combine(
            preferencesManager.userPreferencesFlow,
            linkedOrganization,
            workspaces
        ) { prefs, linked, activeWorkspaces ->
            if (linked == null) {
                InstitutionalContextUiState.Unaffiliated(userEmail = prefs.userEmail)
            } else {
                val (profile, role) = linked
                val orgWorkspaces = activeWorkspaces.filter { it.organizationId == profile.organizationId }
                InstitutionalContextUiState.Active(
                    InstitutionalContext(
                        activeOrganization = profile,
                        currentUserRole = role,
                        workspaces = orgWorkspaces
                    )
                )
            }
        }

    override suspend fun linkVerifiedOrganization(
        profile: InstitutionalProfile,
        role: InstitutionalRole
    ): Result<Unit> {
        if (profile.organizationId.isBlank() || profile.organizationName.isBlank()) {
            return Result.failure(IllegalArgumentException("Organization identifier and name are required"))
        }
        linkedOrganization.value = profile to role
        return Result.success(Unit)
    }

    override suspend fun clearOrganizationContext(): Result<Unit> {
        linkedOrganization.value = null
        workspaces.value = emptyList()
        return Result.success(Unit)
    }
}
