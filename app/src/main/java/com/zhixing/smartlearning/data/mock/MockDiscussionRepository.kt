package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.Discussion
import com.zhixing.smartlearning.data.model.DiscussionSort
import com.zhixing.smartlearning.data.model.Reply
import com.zhixing.smartlearning.data.model.UserSummary
import kotlinx.coroutines.delay

/**
 * 课程讨论数据源（本地模拟）。
 *
 * 真实接入位置：
 * - GET /courses/{id}/discussions -> [getDiscussions]
 * - POST /discussions             -> [createDiscussion]
 * - GET replies                   -> [getReplies]
 * - POST replies                  -> [createReply]
 * 发帖 / 回复 / 编辑 / 删除的权限校验由后端负责。
 */
object MockDiscussionRepository {

    const val ALL_CATEGORY = "全部"
    val categories = listOf(ALL_CATEGORY, "提问", "分享", "讨论")

    private val currentUser = UserSummary("me", "我")

    private val discussionsByCourse = mutableMapOf<String, MutableList<Discussion>>()
    private val repliesByDiscussion = mutableMapOf<String, MutableList<Reply>>()
    private var seq = 1000

    suspend fun getDiscussions(
        courseId: String,
        category: String,
        sort: DiscussionSort
    ): List<Discussion> {
        delay(400)
        val all = courseDiscussions(courseId)
        val filtered = if (category == ALL_CATEGORY) all else all.filter { it.category == category }
        return when (sort) {
            DiscussionSort.LATEST -> filtered.toList()
            DiscussionSort.HOT -> filtered.sortedByDescending { it.replyCount + it.likeCount }
        }
    }

    suspend fun createDiscussion(
        courseId: String,
        content: String,
        category: String
    ): Discussion {
        delay(500)
        val discussion = Discussion(
            id = "discussion-${seq++}",
            courseId = courseId,
            author = currentUser,
            createdAt = "刚刚",
            content = content.trim(),
            replyCount = 0,
            likeCount = 0,
            category = if (category == ALL_CATEGORY) "讨论" else category
        )
        courseDiscussions(courseId).add(0, discussion)
        repliesByDiscussion[discussion.id] = mutableListOf()
        return discussion
    }

    suspend fun getDiscussion(courseId: String, discussionId: String): Discussion? {
        delay(250)
        return courseDiscussions(courseId).firstOrNull { it.id == discussionId }
    }

    suspend fun getReplies(discussionId: String): List<Reply> {
        delay(300)
        return repliesByDiscussion.getOrPut(discussionId) { mutableListOf() }.toList()
    }

    suspend fun createReply(discussionId: String, content: String): Reply {
        delay(400)
        val reply = Reply(
            id = "reply-${seq++}",
            discussionId = discussionId,
            author = currentUser,
            createdAt = "刚刚",
            content = content.trim()
        )
        repliesByDiscussion.getOrPut(discussionId) { mutableListOf() }.add(reply)
        // 同步帖子回复数
        discussionsByCourse.values.forEach { list ->
            val index = list.indexOfFirst { it.id == discussionId }
            if (index >= 0) {
                val target = list[index]
                list[index] = target.copy(replyCount = target.replyCount + 1)
            }
        }
        return reply
    }

    private fun courseDiscussions(courseId: String): MutableList<Discussion> =
        discussionsByCourse.getOrPut(courseId) { seed(courseId) }

    private fun seed(courseId: String): MutableList<Discussion> {
        val d1 = Discussion(
            id = "$courseId-disc-1",
            courseId = courseId,
            author = UserSummary("u1", "李同学"),
            createdAt = "2 小时前",
            content = "第二章的内容有点难，大家有什么学习建议吗？",
            replyCount = 2,
            likeCount = 5,
            category = "提问"
        )
        val d2 = Discussion(
            id = "$courseId-disc-2",
            courseId = courseId,
            author = UserSummary("u2", "王同学"),
            createdAt = "昨天",
            content = "整理了一份课前预习笔记，欢迎一起交流～",
            replyCount = 1,
            likeCount = 12,
            category = "分享"
        )
        val d3 = Discussion(
            id = "$courseId-disc-3",
            courseId = courseId,
            author = UserSummary("u3", "张同学"),
            createdAt = "3 天前",
            content = "大家一般每周安排多少时间学习这门课？",
            replyCount = 0,
            likeCount = 3,
            category = "讨论"
        )
        repliesByDiscussion[d1.id] = mutableListOf(
            Reply("r1", d1.id, UserSummary("u2", "王同学"), "1 小时前", "建议先看完示例再做题，会顺很多。"),
            Reply("r2", d1.id, UserSummary("u3", "张同学"), "30 分钟前", "可以结合讲义里的重点再过一遍。")
        )
        repliesByDiscussion[d2.id] = mutableListOf(
            Reply("r3", d2.id, UserSummary("u1", "李同学"), "12 小时前", "笔记整理得很清楚，收藏了！")
        )
        repliesByDiscussion[d3.id] = mutableListOf()
        return mutableListOf(d1, d2, d3) // 列表顺序即最新在前
    }
}
