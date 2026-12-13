package com.example.domain.education

enum class ArchivalTopicDomain {
    OAIS,
    ISAD_G,
    ARCHIEFWET,
    MDTO,
    METS_PREMIS,
    PID_GOVERNANCE,
    PRIVACY_AVG
}

enum class DifficultyLevel {
    INTRODUCTORY,
    INTERMEDIATE,
    ADVANCED
}

data class CaseStudy(
    val id: String,
    val title: String,
    val domain: ArchivalTopicDomain,
    val difficulty: DifficultyLevel,
    val standardReference: String,
    val scenarioDescription: String,
    val sourceInstitution: String,
    val sourceUrl: String,
    val learningObjectives: List<String> = emptyList(),
    val estimatedMinutes: Int = 15
)

data class QuizOption(
    val id: String,
    val text: String
)

data class QuizQuestion(
    val id: String,
    val caseStudyId: String,
    val prompt: String,
    val options: List<QuizOption>,
    val correctOptionId: String,
    val standardCitation: String,
    val explanation: String
)

data class QuizAnswerRecord(
    val questionId: String,
    val selectedOptionId: String,
    val isCorrect: Boolean,
    val answeredAtEpochMillis: Long = System.currentTimeMillis()
)

data class QuizSession(
    val sessionId: String,
    val caseStudyId: String,
    val questions: List<QuizQuestion>,
    val currentIndex: Int = 0,
    val answers: Map<String, QuizAnswerRecord> = emptyMap(),
    val startedAtEpochMillis: Long = System.currentTimeMillis(),
    val completedAtEpochMillis: Long? = null
) {
    val isCompleted: Boolean
        get() = completedAtEpochMillis != null || (questions.isNotEmpty() && answers.size >= questions.size)

    val scorePercent: Int
        get() {
            if (questions.isEmpty()) return 0
            val correctCount = answers.values.count { it.isCorrect }
            return ((correctCount.toFloat() / questions.size.toFloat()) * 100f).toInt()
        }
}

data class LearningProgressSummary(
    val userId: String? = null,
    val completedCaseStudyIds: Set<String> = emptySet(),
    val totalQuizzesCompleted: Int = 0,
    val averageScorePercent: Float = 0f,
    val masteredDomains: Set<ArchivalTopicDomain> = emptySet(),
    val lastActivityEpochMillis: Long? = null
)

sealed interface EducationUiState {
    data object Loading : EducationUiState
    data class Empty(val selectedDomain: ArchivalTopicDomain? = null) : EducationUiState
    data class Success(
        val caseStudies: List<CaseStudy>,
        val selectedDomain: ArchivalTopicDomain? = null,
        val activeSession: QuizSession? = null,
        val progress: LearningProgressSummary = LearningProgressSummary()
    ) : EducationUiState
    data class Error(val message: String) : EducationUiState
}
