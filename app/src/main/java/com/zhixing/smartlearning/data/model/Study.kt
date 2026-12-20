package com.zhixing.smartlearning.data.model

/** 学习页概览数据（由学情、考试、错题、直播多接口聚合得出） */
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
    /** 可进入（练习卷交卷后仍为 available，支持不限次重考） */
    AVAILABLE,
    /** 有进行中的答卷，应显示「继续考试」并恢复作答 */
    IN_PROGRESS,
    /** 正式考试已提交（成绩是否可见由 result_released 决定） */
    COMPLETED
}

data class ExamInfo(
    val id: String,
    val title: String,
    val courseTitle: String,
    val durationMinutes: Int,
    val questionCount: Int,
    val status: ExamStatus,
    val score: Int? = null,
    /** practice（练习卷，交卷即出分）/ formal（正式卷，需教师发布成绩） */
    val examType: String = "practice",
    /** 已用考试次数（含进行中的答卷） */
    val attemptsUsed: Int = 0,
    /** 允许的考试次数，0 表示不限次 */
    val maxAttempts: Int = 0
)

/** 考试题型，wireValue 与后端 question_type 一致 */
enum class ExamQuestionType(val wireValue: String) {
    SINGLE("single"),
    MULTIPLE("multiple"),
    JUDGE("judge"),
    BLANK("blank"),
    SHORT("short");

    companion object {
        fun fromWireValue(value: String?): ExamQuestionType =
            entries.firstOrNull { it.wireValue == value } ?: SINGLE
    }
}

/**
 * 试题：仅包含作答所需信息，后端不返回正确答案与解析。
 * [correctIndex] 仅为兼容旧本地模拟数据保留，真实数据恒为 -1。
 */
data class ExamQuestion(
    val id: String,
    val stem: String,
    val options: List<String>,
    val type: ExamQuestionType = ExamQuestionType.SINGLE,
    val optionKeys: List<String> = emptyList(),
    val score: Int = 0,
    val savedAnswer: String = "",
    val correctIndex: Int = -1,
    val analysis: String = ""
)

/** 已开始的答卷：题目、截止时间与服务端已保存的答案 */
data class ExamAttempt(
    val attemptId: String,
    val examId: String,
    val examTitle: String,
    val durationMinutes: Int,
    val deadlineAt: String?,
    /** 服务端当前时间（ISO UTC），用于校准倒计时，避免本机时间被改动后倒计时失真 */
    val serverTime: String? = null,
    val questions: List<ExamQuestion>
)

/** 考前确认页使用的考试详情 */
data class ExamDetail(
    val id: String,
    val title: String,
    val courseTitle: String,
    val description: String?,
    val durationMinutes: Int,
    val questionCount: Int,
    val totalScore: Int,
    val passScore: Int,
    val maxAttempts: Int,
    val attemptsUsed: Int,
    val examType: String,
    val resultReleased: Boolean
)

/** 交卷结果（totalScore 为 null 表示存在待批阅主观题） */
data class ExamSubmitResult(
    val attemptId: String,
    val status: String,
    val objectiveScore: Int,
    val totalScore: Int?,
    val graded: Boolean,
    val submittedAt: String?
)

/** 待上报的风控事件（event_type：BACKGROUND / MULTI_WINDOW / SPLIT_SCREEN） */
data class RiskEventInfo(
    val eventType: String,
    val occurredAt: String?,
    val detail: String? = null
)

data class ExamResultQuestion(
    val questionId: String,
    val questionType: String = "single",
    val stem: String,
    /** 该题满分 */
    val score: Int = 0,
    val myAnswer: String?,
    val correctAnswer: String?,
    val correct: Boolean?,
    val analysis: String?,
    val myScore: Int?,
    val graded: Boolean
)

/** 答卷详情（正式卷未发布成绩时后端返回 40014，不会到这里） */
data class ExamResult(
    val attemptId: String,
    val examTitle: String,
    val courseTitle: String,
    val totalScore: Int,
    val passScore: Int,
    val score: Int?,
    val objectiveScore: Int,
    val subjectiveScore: Int?,
    val graded: Boolean,
    val resultReleased: Boolean,
    val questions: List<ExamResultQuestion>
)

data class ScoreRecord(
    val id: String,
    val examTitle: String,
    val courseTitle: String,
    val score: Int?,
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
    val status: LiveStatus,
    val courseId: String = "",
    /** 仅直播中返回播放地址；未推流时为 null */
    val streamUrl: String? = null
)
