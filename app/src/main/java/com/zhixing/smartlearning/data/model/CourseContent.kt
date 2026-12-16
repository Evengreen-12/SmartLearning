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
    val difficulty: String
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
    val durationSeconds: Int
)

/** 课时详情：GET /lesson 返回视频地址、时长与配套资料 */
data class LessonDetail(
    val id: String,
    val title: String,
    val videoUrl: String,
    val durationSeconds: Int,
    val description: String,
    val materials: List<LessonMaterial>
)

/** 配套学习资料 */
data class LessonMaterial(
    val id: String,
    val name: String,
    val url: String
)

/** 订阅状态：GET enrollment status / POST enroll 返回 */
enum class EnrollmentStatus {
    SUBSCRIBED,
    NOT_SUBSCRIBED
}
