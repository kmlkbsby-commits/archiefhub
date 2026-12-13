package com.example.domain.education

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EvaluateInstitutionalPermissionUseCase @Inject constructor() {
    fun isAllowed(
        context: InstitutionalContext,
        action: InstitutionalAction
    ): Boolean {
        if (!context.activeOrganization.verified && action != InstitutionalAction.VIEW_ARCHIVES) {
            return false
        }
        val role = context.currentUserRole
        val quota = context.activeOrganization.quota
        return when (action) {
            InstitutionalAction.VIEW_ARCHIVES -> true
            InstitutionalAction.MANAGE_WORKSPACES ->
                quota.sharedWorkspacesEnabled && (role == InstitutionalRole.ORG_ADMIN || role == InstitutionalRole.SENIOR_ARCHIVIST)
            InstitutionalAction.MANAGE_CUSTOM_OAI ->
                quota.maxOaiEndpoints > 0 && (role == InstitutionalRole.ORG_ADMIN || role == InstitutionalRole.SENIOR_ARCHIVIST || role == InstitutionalRole.ARCHIVIST)
            InstitutionalAction.SUBMIT_TRANSCRIPTION_JOB ->
                (quota.htrMonthlyPagesLimit > 0 || quota.asrMonthlyMinutesLimit > 0) &&
                    role != InstitutionalRole.VIEWER
            InstitutionalAction.PUBLISH_CASE_STUDY ->
                role == InstitutionalRole.ORG_ADMIN || role == InstitutionalRole.SENIOR_ARCHIVIST || role == InstitutionalRole.INSTRUCTOR
        }
    }
}

@Singleton
class SubmitQuizAnswerUseCase @Inject constructor(
    private val educationRepository: EducationRepository
) {
    suspend operator fun invoke(
        sessionId: String,
        questionId: String,
        selectedOptionId: String
    ): Result<QuizSession> =
        educationRepository.submitQuizAnswer(sessionId, questionId, selectedOptionId)
}
