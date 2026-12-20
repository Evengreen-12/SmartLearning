package com.zhixing.smartlearning.data.model

/**
 * 课程详情：对应 GET /courses/{id} 返回的基础信息。
 * objectives / difficulty 为详情页新增展示字段（具体见 README_x.md）。
 */
data class CourseDetail(
    val id: String,
    val title: String,
    val coverUrl: String? = null,
    val description: String,
    val teacher: String,
    val objectives: List<String>,
    val difficulty: String,
    val category: String = "",
    val targetAudience: String = "",
    val subscribed: Boolean = false,
    val courseType: String = "free",
    val price: String = "0",
    val buyStatus: Boolean = false
)

/** 章节：GET chapters 返回的章节结构，内含课时列表 */
data class Chapter(
    val id: String,
    val title: String,
    val lessons: List<Lesson>
)

/** 课时条目 */
data class Lesson(
    val id: String,
    val title: String,
    val durationSeconds: Int,
    val completed: Boolean = false
)

/** 课时详情：GET /lessons/{id} 返回视频地址、时长、进度与配套资料 */
data class LessonDetail(
    val id: String,
    val title: String,
    val videoUrl: String,
    val durationSeconds: Int,
    val description: String,
    val materials: List<LessonMaterial>,
    val courseId: String = "",
    val courseTitle: String = "",
    val chapterTitle: String = "",
    val positionSeconds: Int = 0,
    val watchedSeconds: Int = 0,
    val completed: Boolean = false,
    val prevLessonId: String? = null,
    val nextLessonId: String? = null,
    /** 托管视频 id（无托管视频为 null），用于拉取时间段 AI 知识点 */
    val videoId: String? = null,
    /** 章节 id，用于拉取章节整体 AI 总结 */
    val chapterId: String = ""
)

/** 配套学习资料 */
data class LessonMaterial(
    val id: String,
    val name: String,
    val url: String,
    val fileType: String = "",
    val required: Boolean = false,
    val completed: Boolean = false
)

/** 服务端保存的学习进度 */
data class LessonProgress(
    val positionSeconds: Int,
    val watchedSeconds: Int,
    val durationSeconds: Int,
    val completed: Boolean
)

/** 已观看区间（秒），服务端按区间并集计算完成度 */
data class WatchSegment(
    val startSecond: Int,
    val endSecond: Int
)

/** 订阅状态：GET enrollment status / POST enroll 返回 */
enum class EnrollmentStatus {
    SUBSCRIBED,
    NOT_SUBSCRIBED
}
