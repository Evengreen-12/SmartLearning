package com.zhixing.smartlearning.data.model

/** 教师资料 */
data class TeacherProfile(
    val name: String,
    val username: String,
    val email: String,
    val department: String = "计算机学院",
    val avatarUri: String? = null
)

enum class TeacherCourseStatus(val label: String) {
    DRAFT("草稿"),
    PUBLISHED("已发布"),
    UNPUBLISHED("已下架")
}

data class TeacherMaterial(
    val id: String,
    val name: String,
    val type: String,
    val sizeText: String,
    val url: String,
    val uploadStatus: String = "已上传"
)

data class TeacherLesson(
    val id: String,
    val title: String,
    val durationMinutes: Int,
    val hasVideo: Boolean = false,
    val materials: MutableList<TeacherMaterial> = mutableListOf()
)

data class TeacherChapter(
    val id: String,
    val title: String,
    val lessons: MutableList<TeacherLesson> = mutableListOf()
)

data class TeacherCourse(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val level: String,
    val status: TeacherCourseStatus,
    val studentCount: Int,
    val updatedAt: String,
    /** 服务端返回的封面地址（可能是相对路径 /api/v1/covers/{id}） */
    val coverImg: String? = null,
    val chapters: MutableList<TeacherChapter> = mutableListOf()
)

/**
 * 课程难度：库中 `difficulty` 为自由文本（存量多为中文，早期少量英文 wire 值）。
 * 界面统一展示中文标签，提交时也写中文标签，避免新旧数据混用两种取值。
 */
object CourseLevel {
    private val options = listOf(
        "入门" to "beginner",
        "中级" to "intermediate",
        "进阶" to "advanced"
    )

    /** 下拉可选中文标签 */
    val labels: List<String> = options.map { it.first }

    /** 存量值 → 中文标签；早期英文 wire 值映射为中文，其余（基础/强化等自由文本）原样展示 */
    fun labelOf(stored: String?): String {
        val value = stored?.trim().orEmpty()
        if (value.isEmpty()) return "未设置"
        return options.firstOrNull { it.second == value.lowercase() }?.first ?: value
    }

    /** 提交给后端的难度值：只接受下拉中的中文标签，异常值按“中级”兜底 */
    fun saveValue(label: String): String =
        label.trim().takeIf { it in labels } ?: labels[1]
}

data class TeacherDiscussionReply(
    val id: String,
    val author: String,
    val content: String,
    val createdAt: String,
    val isTeacher: Boolean = false
)

enum class TeacherDiscussionStatus(val label: String) {
    PENDING("未回复"),
    REPLIED("已回复"),
    HIDDEN("已隐藏")
}

data class TeacherDiscussion(
    val id: String,
    val courseId: String,
    val courseTitle: String,
    val author: String,
    val category: String,
    val createdAt: String,
    val content: String,
    val status: TeacherDiscussionStatus,
    val replies: MutableList<TeacherDiscussionReply> = mutableListOf()
)

data class TeacherDashboard(
    val teacherName: String,
    val courseCount: Int,
    val studentCount: Int,
    val examCount: Int,
    val liveCount: Int,
    val recentCourses: List<TeacherCourse>,
    val pendingDiscussions: List<TeacherDiscussion>,
    val pendingGrading: Int = 0,
    val activeExamCount: Int = 0,
    val upcomingLiveCount: Int = 0,
    val weeklyLearningCount: Int = 0,
    val schedules: List<TeacherSchedule> = emptyList()
)

/** 工作台待办：进行中的考试或待开播的直播。 */
data class TeacherSchedule(
    val kind: String,
    val id: String,
    val title: String,
    val courseTitle: String,
    val timeText: String,
    val status: String
) {
    val isExam: Boolean get() = kind == "exam"
}

enum class QuestionType(val label: String) {
    SINGLE("单选题"),
    MULTIPLE("多选题"),
    JUDGE("判断题"),
    BLANK("填空题"),
    SHORT("简答题")
}

data class TeacherQuestion(
    val id: String,
    val courseId: String,
    val courseTitle: String,
    val type: QuestionType,
    val stem: String,
    val options: List<String>,
    val answerKey: String,
    val explanation: String,
    val knowledgeTag: String,
    val enabled: Boolean = true,
    val score: Int = 5
)

data class TeacherExamAttempt(
    val id: String,
    val studentName: String,
    val score: Int,
    val totalScore: Int,
    val submittedAt: String,
    val durationMinutes: Int,
    /** 客观题已得分（服务端判分）。 */
    val objectiveScore: Int = 0,
    /** 是否已批阅完成；未批阅时总分尚未确定。 */
    val graded: Boolean = true
)

enum class TeacherExamStatus(val label: String) {
    DRAFT("草稿"),
    PUBLISHED("已发布")
}

data class TeacherExam(
    val id: String,
    val title: String,
    val courseId: String,
    val courseTitle: String,
    val durationMinutes: Int,
    val totalScore: Int,
    val questionIds: List<String>,
    val status: TeacherExamStatus,
    /** 成绩是否已发布：已发布后不再显示「发布成绩」按钮。 */
    val resultReleased: Boolean = false,
    val attempts: MutableList<TeacherExamAttempt> = mutableListOf()
)

data class TeacherStudent(
    val id: String,
    val name: String,
    val username: String,
    val courseId: String,
    val courseTitle: String,
    val progressPercent: Int,
    val lastStudyText: String,
    val averageScore: Int,
    val examCount: Int,
    val completedLessons: Int,
    val totalLessons: Int
)

enum class TeacherLiveStatus(val label: String) {
    UPCOMING("未开始"),
    LIVE("直播中"),
    ENDED("已结束")
}

data class TeacherLiveMessage(
    val id: String,
    val author: String,
    val content: String,
    val time: String,
    val isTeacher: Boolean = false
)

data class TeacherLiveSession(
    val id: String,
    val title: String,
    val courseId: String,
    val courseTitle: String,
    val startTime: String,
    val status: TeacherLiveStatus,
    val pushUrl: String,
    val playbackUrl: String,
    val messages: MutableList<TeacherLiveMessage> = mutableListOf()
)

/** 教师端公告（列表 / 编辑 / 撤回） */
data class TeacherAnnouncement(
    val id: String,
    val courseId: String? = null,
    val courseTitle: String? = null,
    val title: String,
    val content: String,
    val publishedAt: String
)