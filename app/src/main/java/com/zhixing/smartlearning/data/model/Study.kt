package com.zhixing.smartlearning.data.model

/** 学习页概览数据 */
data class StudyOverview(
    val weeklyMinutes: Int,
    val weeklyGoalMinutes: Int,
    val streakDays: Int,
    val completionRatePercent: Int,
    val pendingExamCount: Int,
    val averageScore: Int,
    val wrongAnswerCount: Int,
    val liveNowCount: Int
)

enum class ExamStatus {
    AVAILABLE,
    COMPLETED
}

data class ExamInfo(
    val id: String,
    val title: String,
    val courseTitle: String,
    val durationMinutes: Int,
    val questionCount: Int,
    val status: ExamStatus,
    val score: Int? = null
)

data class ExamQuestion(
    val id: String,
    val stem: String,
    val options: List<String>,
    val correctIndex: Int,
    val analysis: String
)

data class ScoreRecord(
    val id: String,
    val examTitle: String,
    val courseTitle: String,
    val score: Int,
    val totalScore: Int,
    val submittedAt: String,
    val durationMinutes: Int
)

data class WrongQuestion(
    val id: String,
    val courseTitle: String,
    val knowledgeTag: String,
    val stem: String,
    val myAnswer: String,
    val correctAnswer: String,
    val analysis: String
)

enum class LiveStatus {
    LIVE,
    UPCOMING,
    ENDED
}

data class LiveSession(
    val id: String,
    val title: String,
    val courseTitle: String,
    val teacher: String,
    val startTime: String,
    val status: LiveStatus
)
