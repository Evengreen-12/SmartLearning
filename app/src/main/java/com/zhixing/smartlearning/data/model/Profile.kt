package com.zhixing.smartlearning.data.model

/** 学生个人资料 */
data class StudentProfile(
    val nickname: String,
    val realName: String,
    val school: String,
    val major: String,
    val studentNumber: String,
    val email: String,
    val roleLabel: String,
    val avatarUri: String? = null
)

/** 个人学习资产：收藏 */
data class FavoriteItem(
    val id: String,
    val courseId: String,
    val courseTitle: String,
    val title: String,
    val summary: String,
    val updatedAt: String,
    val withdrawn: Boolean = false
)

/** 个人学习资产：笔记 */
data class NoteItem(
    val id: String,
    val courseId: String,
    val courseTitle: String,
    val lessonId: String? = null,
    val lessonTitle: String? = null,
    val content: String,
    val updatedAt: String,
    val withdrawn: Boolean = false
)

/** 个人学习资产：我的帖子 */
data class PostItem(
    val id: String,
    val courseId: String,
    val courseTitle: String,
    val title: String,
    val summary: String,
    val content: String,
    val updatedAt: String,
    val withdrawn: Boolean = false
)

/** 学习记录条目 */
data class LearningRecord(
    val id: String,
    val courseTitle: String,
    val lessonTitle: String,
    val studiedAt: String
)
