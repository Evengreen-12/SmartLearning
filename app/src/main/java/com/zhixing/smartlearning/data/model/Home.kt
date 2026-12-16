package com.zhixing.smartlearning.data.model

/** 学生端首页统计数据 */
data class StudyStats(
    val todayStudyMinutes: Int,
    val pendingTaskCount: Int,
    val courseCount: Int
)

/** 继续学习卡片：记录最近一次学习的课程与课时 */
data class ContinueLearningItem(
    val courseId: String,
    val courseTitle: String,
    val chapterTitle: String,
    val lessonId: String,
    val lessonTitle: String,
    val progress: Float,
    val lastPositionSeconds: Int
)

/** 学习待办类型：不同任务类型在首页使用不同图标区分 */
enum class TodoType {
    ASSIGNMENT,
    EXAM,
    VIDEO
}

/** 学习待办任务 */
data class StudyTodo(
    val id: String,
    val title: String,
    val type: TodoType,
    val courseTitle: String,
    val deadlineText: String,
    val deadlineAtMillis: Long,
    val urgent: Boolean,
    val description: String,
    val courseId: String? = null,
    val lessonId: String? = null
)

/** 公告 */
data class Announcement(
    val id: String,
    val title: String,
    val publishedAt: String,
    val content: String
)

/** 学生端首页聚合数据 */
data class StudentHomeData(
    val unreadCount: Int,
    val stats: StudyStats,
    val continueLearning: ContinueLearningItem?,
    val todos: List<StudyTodo>,
    val announcements: List<Announcement>,
    val recommendations: List<Course>
)
