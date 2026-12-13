package com.example.domain.education

import kotlinx.coroutines.flow.Flow

interface InstitutionalAccountRepository {
    fun observeInstitutionalContext(): Flow<InstitutionalContextUiState>
    suspend fun linkVerifiedOrganization(profile: InstitutionalProfile, role: InstitutionalRole): Result<Unit>
    suspend fun clearOrganizationContext(): Result<Unit>
}

interface EducationRepository {
    fun observeCaseStudies(domainFilter: ArchivalTopicDomain? = null): Flow<List<CaseStudy>>
    fun observeQuestionsForCaseStudy(caseStudyId: String): Flow<List<QuizQuestion>>
    fun observeActiveSession(): Flow<QuizSession?>
    fun observeProgress(): Flow<LearningProgressSummary>
    suspend fun registerCurriculumModule(caseStudy: CaseStudy, questions: List<QuizQuestion>): Result<Unit>
    suspend fun startQuizSession(caseStudyId: String): Result<QuizSession>
    suspend fun submitQuizAnswer(sessionId: String, questionId: String, selectedOptionId: String): Result<QuizSession>
    suspend fun dismissActiveSession()
}
