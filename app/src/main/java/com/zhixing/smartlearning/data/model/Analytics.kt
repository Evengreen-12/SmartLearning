package com.zhixing.smartlearning.data.model

/** 学情统计时间范围 */
enum class AnalyticsPeriod {
    TODAY,
    WEEK,
    MONTH,
    ALL
}

data class DailyDurationPoint(
    val label: String,
    val minutes: Int
)

data class CourseProgressItem(
    val courseId: String,
    val courseTitle: String,
    val progressPercent: Int,
    val lastStudiedText: String
)

/** 个人学情总览 */
data class PeriodSummary(
    val period: AnalyticsPeriod,
    val studyMinutes: Int,
    val activeDays: Int,
    val tasksCompleted: Int,
    val tasksTotal: Int,
    val attendancePresent: Int,
    val attendanceTotal: Int,
    val averageScore: Int,
    val dailyDurations: List<DailyDurationPoint>,
    val courseProgress: List<CourseProgressItem>,
    val wrongCount: Int,
    val hasEnoughData: Boolean
) {
    val taskCompletionRate: Int
        get() = if (tasksTotal > 0) tasksCompleted * 100 / tasksTotal else 0

    val attendanceRate: Int
        get() = if (attendanceTotal > 0) attendancePresent * 100 / attendanceTotal else 0
}

/** 学习单元会话记录 */
data class StudySessionRecord(
    val id: String,
    val dateKey: String,
    val dateLabel: String,
    val courseId: String,
    val courseTitle: String,
    val lessonId: String,
    val lessonTitle: String,
    val durationMinutes: Int,
    val timeRange: String
)

/** 足迹热力图格子（日） */
data class FootprintDay(
    val dateKey: String,
    val dateLabel: String,
    val recordCount: Int,
    val totalMinutes: Int
)

/** 足迹热力图格子（月） */
data class FootprintMonth(
    val monthKey: String,
    val label: String,
    val recordCount: Int,
    val totalMinutes: Int
)

/** 足迹柱状图数据 */
data class FootprintBarPoint(
    val label: String,
    val rangeLabel: String,
    val minutes: Int,
    val dateKeys: List<String>
)

data class CourseDurationShare(
    val courseId: String,
    val courseTitle: String,
    val minutes: Int
)

/** 学习足迹与时长统计数据 */
data class FootprintData(
    val totalMinutes: Int,
    val activeDays: Int,
    val dayCells: List<FootprintDay>,
    val monthCells: List<FootprintMonth>,
    val dailyBars: List<FootprintBarPoint>,
    val weeklyBars: List<FootprintBarPoint>,
    val courseShares: List<CourseDurationShare>,
    val sessions: List<StudySessionRecord>,
    val courseOptions: List<Pair<String, String>>
)

data class ChapterProgress(
    val chapterId: String,
    val title: String,
    val completedLessons: Int,
    val totalLessons: Int,
    val firstLessonId: String
) {
    val percent: Int
        get() = if (totalLessons > 0) completedLessons * 100 / totalLessons else 0
}

enum class CourseTaskStatus {
    COMPLETED,
    IN_PROGRESS,
    NOT_STARTED
}

data class CourseTaskItem(
    val id: String,
    val title: String,
    val status: CourseTaskStatus,
    val deadlineText: String
)

data class ScoreTrendPoint(
    val label: String,
    val score: Int
)

data class KnowledgeMastery(
    val tag: String,
    val accuracyPercent: Int,
    val wrongCount: Int
)

data class UnfinishedLesson(
    val lessonId: String,
    val chapterTitle: String,
    val lessonTitle: String,
    val progressPercent: Int
)

/** 单门课程学情 */
data class CourseAnalyticsData(
    val courseId: String,
    val courseTitle: String,
    val teacher: String,
    val period: AnalyticsPeriod,
    val overallProgressPercent: Int,
    val chapters: List<ChapterProgress>,
    val tasks: List<CourseTaskItem>,
    val studyMinutes: Int,
    val attendanceRatePercent: Int,
    val scoreTrend: List<ScoreTrendPoint>,
    val unfinishedLessons: List<UnfinishedLesson>,
    val knowledgeMastery: List<KnowledgeMastery>
)
