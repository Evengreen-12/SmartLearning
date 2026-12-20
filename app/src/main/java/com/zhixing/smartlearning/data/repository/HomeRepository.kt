package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.model.Announcement
import com.zhixing.smartlearning.data.model.Discussion
import com.zhixing.smartlearning.data.model.DiscussionSort
import com.zhixing.smartlearning.data.model.Reply
import com.zhixing.smartlearning.data.model.StudentHomeData
import com.zhixing.smartlearning.data.model.StudyTodo
import com.zhixing.smartlearning.data.model.TodoType
import com.zhixing.smartlearning.data.remote.CreateDiscussionRequest
import com.zhixing.smartlearning.data.remote.CreateReplyRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.apiCallOrNull
import com.zhixing.smartlearning.data.remote.toRemoteId

/** 学生端首页：聚合统计、继续学习、待办、公告与推荐。 */
object HomeRepository {

    private val api get() = StudentServiceLocator.api

    suspend fun getHomeData(): StudentHomeData =
        apiCall { api.home() }.toHomeData()

    /**
     * 待办列表：后端首页聚合返回的待办（按截止时间升序，最多 5 条），
     * 与首页展示保持同一数据源。
     */
    suspend fun getTodos(): List<StudyTodo> = getHomeData().todos

    suspend fun getTodo(taskId: String): StudyTodo? =
        apiCallOrNull { api.todo(taskId) }?.toTodo()

    /**
     * 课程相关任务：当前后端仅提供考试类任务，
     * 这里按课程过滤考试并以「待办」结构返回，不伪造作业数据。
     */
    suspend fun getCourseTasks(courseId: String): List<StudyTodo> =
        apiCall { api.exams(courseId.toRemoteId()) }.items.map { exam ->
            StudyTodo(
                id = exam.id.toString(),
                title = exam.title.orEmpty(),
                type = TodoType.EXAM,
                courseTitle = exam.courseTitle.orEmpty(),
                deadlineText = if (exam.status == "completed") "已完成" else "待参加",
                deadlineAtMillis = 0L,
                urgent = false,
                description = "在线考试，限时 ${exam.durationMinutes} 分钟。",
                courseId = courseId
            )
        }

    suspend fun getAnnouncements(): List<Announcement> =
        apiCall { api.announcements() }.items.map { it.toAnnouncement() }

    suspend fun getAnnouncement(announcementId: String): Announcement? =
        apiCallOrNull { api.announcement(announcementId.toRemoteId()) }?.toAnnouncement()
}

/** 课程讨论：列表、发帖、回复。课程成员身份与删除权限由后端校验。 */
object DiscussionRepository {

    const val ALL_CATEGORY = "全部"
    val categories = listOf(ALL_CATEGORY, "提问", "分享", "讨论")

    private val api get() = StudentServiceLocator.api

    suspend fun getDiscussions(
        courseId: String,
        category: String,
        sort: DiscussionSort
    ): List<Discussion> = apiCall {
        api.discussions(
            courseId = courseId.toRemoteId(),
            category = category.takeIf { it != ALL_CATEGORY },
            sort = sort.wireValue
        )
    }.items.map { it.toDiscussion() }

    suspend fun createDiscussion(
        courseId: String,
        content: String,
        category: String
    ): Discussion = apiCall {
        api.createDiscussion(
            CreateDiscussionRequest(
                courseId = courseId.toRemoteId(),
                content = content.trim(),
                category = if (category == ALL_CATEGORY) "讨论" else category
            )
        )
    }.toDiscussion()

    suspend fun getDiscussion(courseId: String, discussionId: String): Discussion? =
        apiCallOrNull {
            api.discussion(courseId.toRemoteId(), discussionId.toRemoteId())
        }?.toDiscussion()

    suspend fun getReplies(courseId: String, discussionId: String): List<Reply> =
        apiCall {
            api.replies(courseId.toRemoteId(), discussionId.toRemoteId())
        }.items.map { it.toReply() }

    suspend fun createReply(
        courseId: String,
        discussionId: String,
        content: String
    ): Reply = apiCall {
        api.createReply(
            courseId.toRemoteId(),
            discussionId.toRemoteId(),
            CreateReplyRequest(content.trim())
        )
    }.toReply()
}
