package com.zhixing.smartlearning.data.model

/** 我的课程分类：学习中 / 已完成 */
enum class MyCourseStatus {
    LEARNING,
    COMPLETED
}

/** 我的课程条目 */
data class MyCourseItem(
    val course: Course,
    val status: MyCourseStatus,
    val progress: Float,
    val lastStudyText: String
)
