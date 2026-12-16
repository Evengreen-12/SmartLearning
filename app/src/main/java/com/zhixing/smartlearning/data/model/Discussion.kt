package com.zhixing.smartlearning.data.model

/** 作者摘要（讨论区展示用，避免返回完整用户实体） */
data class UserSummary(
    val id: String,
    val name: String,
    val avatarUrl: String? = null
)

/**
 * 讨论帖子。
 * category 为讨论分类（全部 / 提问 / 分享 / 讨论），新增字段见 README_x.md。
 */
data class Discussion(
    val id: String,
    val courseId: String,
    val author: UserSummary,
    val createdAt: String,
    val content: String,
    val replyCount: Int,
    val likeCount: Int = 0,
    val category: String = "讨论"
)

/** 帖子回复（楼层） */
data class Reply(
    val id: String,
    val discussionId: String,
    val author: UserSummary,
    val createdAt: String,
    val content: String,
    val likeCount: Int = 0
)

/** 讨论排序方式 */
enum class DiscussionSort(val wireValue: String) {
    LATEST("latest"),
    HOT("hot")
}
