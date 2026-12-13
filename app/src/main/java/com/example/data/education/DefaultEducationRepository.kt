package com.example.data.education

import com.example.domain.education.ArchivalTopicDomain
import com.example.domain.education.CaseStudy
import com.example.domain.education.EducationRepository
import com.example.domain.education.LearningProgressSummary
import com.example.domain.education.QuizAnswerRecord
import com.example.domain.education.QuizQuestion
import com.example.domain.education.QuizSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Clean education repository without hardcoded/dummy case studies or quiz questions.
 * Populated strictly when verified institutional/curriculum modules are registered or synced.
 */
@Singleton
class DefaultEducationRepository @Inject constructor() : EducationRepository {

    private val _caseStudies = MutableStateFlow<List<CaseStudy>>(emptyList())
    private val _questionsByCaseStudy = MutableStateFlow<Map<String, List<QuizQuestion>>>(emptyMap())
    private val _activeSession = MutableStateFlow<QuizSession?>(null)
    private val _progress = MutableStateFlow(LearningProgressSummary())
    private val completedSessionScores = mutableListOf<Int>()

    override fun observeCaseStudies(domainFilter: ArchivalTopicDomain?): Flow<List<CaseStudy>> =
        _caseStudies.map { list ->
            if (domainFilter == null) list else list.filter { it.domain == domainFilter }
        }

    override fun observeQuestionsForCaseStudy(caseStudyId: String): Flow<List<QuizQuestion>> =
        _questionsByCaseStudy.map { map -> map[caseStudyId].orEmpty() }

    override fun observeActiveSession(): Flow<QuizSession?> = _activeSession.asStateFlow()

    override fun observeProgress(): Flow<LearningProgressSummary> = _progress.asStateFlow()

    override suspend fun registerCurriculumModule(
        caseStudy: CaseStudy,
        questions: List<QuizQuestion>
    ): Result<Unit> {
        if (caseStudy.id.isBlank() || caseStudy.title.isBlank()) {
            return Result.failure(IllegalArgumentException("Case study ID and title are required"))
        }
        val filtered = _caseStudies.value.filterNot { it.id == caseStudy.id }
        _caseStudies.value = filtered + caseStudy
        _questionsByCaseStudy.value = _questionsByCaseStudy.value + (caseStudy.id to questions)
        return Result.success(Unit)
    }

    override suspend fun startQuizSession(caseStudyId: String): Result<QuizSession> {
        val questions = _questionsByCaseStudy.value[caseStudyId].orEmpty()
        if (questions.isEmpty()) {
            return Result.failure(IllegalStateException("No verified quiz questions available for this case study"))
        }
        val session = QuizSession(
            sessionId = "quiz_${UUID.randomUUID()}",
            caseStudyId = caseStudyId,
            questions = questions,
            currentIndex = 0,
            answers = emptyMap()
        )
        _activeSession.value = session
        return Result.success(session)
    }

    override suspend fun submitQuizAnswer(
        sessionId: String,
        questionId: String,
        selectedOptionId: String
    ): Result<QuizSession> {
        val session = _activeSession.value
            ?: return Result.failure(IllegalStateException("No active quiz session"))
        if (session.sessionId != sessionId) {
            return Result.failure(IllegalArgumentException("Session ID mismatch"))
        }
        val question = session.questions.firstOrNull { it.id == questionId }
            ?: return Result.failure(IllegalArgumentException("Question not found in session"))

        val record = QuizAnswerRecord(
            questionId = questionId,
            selectedOptionId = selectedOptionId,
            isCorrect = selectedOptionId == question.correctOptionId
        )
        val updatedAnswers = session.answers + (questionId to record)
        val isFinished = updatedAnswers.size >= session.questions.size
        val nextIndex = if (isFinished) {
            session.questions.lastIndex.coerceAtLeast(0)
        } else {
            (session.currentIndex + 1).coerceAtMost(session.questions.lastIndex)
        }
        val updatedSession = session.copy(
            answers = updatedAnswers,
            currentIndex = nextIndex,
            completedAtEpochMillis = if (isFinished) System.currentTimeMillis() else null
        )
        _activeSession.value = updatedSession

        if (isFinished) {
            completedSessionScores.add(updatedSession.scorePercent)
            val study = _caseStudies.value.firstOrNull { it.id == session.caseStudyId }
            val currentProgress = _progress.value
            val updatedDomains = if (updatedSession.scorePercent >= 70 && study != null) {
                currentProgress.masteredDomains + study.domain
            } else {
                currentProgress.masteredDomains
            }
            _progress.value = currentProgress.copy(
                completedCaseStudyIds = currentProgress.completedCaseStudyIds + session.caseStudyId,
                totalQuizzesCompleted = completedSessionScores.size,
                averageScorePercent = completedSessionScores.average().toFloat(),
                masteredDomains = updatedDomains,
                lastActivityEpochMillis = System.currentTimeMillis()
            )
        }

        return Result.success(updatedSession)
    }

    override suspend fun dismissActiveSession() {
        _activeSession.value = null
    }
}
