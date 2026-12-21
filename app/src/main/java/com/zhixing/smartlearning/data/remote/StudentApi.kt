package com.zhixing.smartlearning.data.remote

import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * 学生端业务 REST 接口，路径与 `BusinessApiServlet` 路由一一对应。
 * Base URL 形如 `http://10.0.2.2:8080/`（以 `/` 结尾），因此这里使用相对路径。
 */
interface StudentApi {

    // ---------------- 课程广场 ----------------
    @GET("api/v1/course-categories")
    suspend fun courseCategories(): CategoryListDto

    @GET("api/v1/courses")
    suspend fun courses(
        @Query("keyword") keyword: String? = null,
        @Query("category_id") categoryId: Long? = null,
        @Query("sort") sort: String? = null,
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 6
    ): CoursePageDto

    @GET("api/v1/courses/recommendations")
    suspend fun recommendations(@Query("limit") limit: Int = 4): RecommendationListDto

    @GET("api/v1/courses/{id}")
    suspend fun courseDetail(@Path("id") courseId: Long): CourseDetailDto

    @GET("api/v1/courses/{id}/chapters")
    suspend fun courseChapters(@Path("id") courseId: Long): ChapterListDto

    @GET("api/v1/courses/{id}/enrollment")
    suspend fun enrollment(@Path("id") courseId: Long): EnrollmentDto

    @POST("api/v1/courses/{id}/enroll")
    suspend fun enroll(@Path("id") courseId: Long): EnrollmentDto

    // ---- 电商化：订阅 / 下单 / 支付 / 订单 / 评价 ----
    @POST("api/v1/courses/{id}/subscribe")
    suspend fun subscribe(@Path("id") courseId: Long): MessageDto

    @DELETE("api/v1/courses/{id}/subscribe")
    suspend fun unsubscribe(@Path("id") courseId: Long): MessageDto

    @POST("api/v1/courses/{id}/order")
    suspend fun createOrder(@Path("id") courseId: Long): CreateOrderDto

    @POST("api/v1/orders/pay")
    suspend fun payOrder(@Body body: PayOrderRequest): MessageDto

    @GET("api/v1/orders")
    suspend fun orders(): OrderListDto

    @GET("api/v1/courses/{id}/reviews")
    suspend fun reviews(@Path("id") courseId: Long): ReviewListDto

    @POST("api/v1/courses/{id}/reviews")
    suspend fun submitReview(@Path("id") courseId: Long, @Body body: ReviewRequest): MessageDto

    @GET("api/v1/my/courses")
    suspend fun myCourses(): MyCourseListDto

    // ---------------- 视频学习 ----------------
    @GET("api/v1/lessons/{id}")
    suspend fun lesson(@Path("id") lessonId: Long): LessonDetailDto

    @GET("api/v1/lessons/{id}/progress")
    suspend fun lessonProgress(@Path("id") lessonId: Long): ProgressDto

    @POST("api/v1/lessons/{id}/progress")
    suspend fun reportProgress(
        @Path("id") lessonId: Long,
        @Body body: ProgressReportRequest
    ): ProgressDto

    // ---------------- 首页 / 待办 / 公告 ----------------
    @GET("api/v1/home")
    suspend fun home(): HomeDto

    @GET("api/v1/todos/{todoId}")
    suspend fun todo(@Path("todoId") todoId: String): TodoDto

    @GET("api/v1/announcements")
    suspend fun announcements(): AnnouncementListDto

    @GET("api/v1/announcements/{id}")
    suspend fun announcement(@Path("id") announcementId: Long): AnnouncementDto

    // ---------------- 考试 ----------------
    @GET("api/v1/exams")
    suspend fun exams(@Query("course_id") courseId: Long? = null): ExamListDto

    @GET("api/v1/exams/{id}")
    suspend fun examDetail(@Path("id") examId: Long): ExamDetailDto

    @POST("api/v1/exams/{id}/start")
    suspend fun startExam(@Path("id") examId: Long): AttemptStartDto

    @GET("api/v1/exam-attempts/{id}")
    suspend fun resumeAttempt(@Path("id") attemptId: Long): AttemptStartDto

    @PUT("api/v1/exam-attempts/{id}/answers")
    suspend fun saveAnswers(
        @Path("id") attemptId: Long,
        @Body body: SaveAnswersRequest
    ): SaveAnswersResponse

    @POST("api/v1/exam-attempts/{id}/submit")
    suspend fun submitAttempt(@Path("id") attemptId: Long): SubmitResultDto

    /** 考中风控事件上报（切后台 / 多窗口 / 分屏），仅记录不做拦截。 */
    @POST("api/v1/exam-attempts/{id}/risk-events")
    suspend fun reportRiskEvents(
        @Path("id") attemptId: Long,
        @Body body: RiskEventsRequest
    ): RiskEventsResponse

    @GET("api/v1/exam-attempts/{id}/result")
    suspend fun attemptResult(@Path("id") attemptId: Long): AttemptResultDto

    @GET("api/v1/scores")
    suspend fun scores(): ScoreListDto

    @GET("api/v1/wrong-questions")
    suspend fun wrongQuestions(): WrongQuestionListDto

    // ---------------- 讨论 ----------------
    @GET("api/v1/discussions")
    suspend fun discussions(
        @Query("course_id") courseId: Long,
        @Query("category") category: String? = null,
        @Query("keyword") keyword: String? = null,
        @Query("sort") sort: String? = null
    ): DiscussionListDto

    @POST("api/v1/discussions")
    suspend fun createDiscussion(@Body body: CreateDiscussionRequest): DiscussionDto

    @GET("api/v1/discussions/{id}")
    suspend fun discussion(
        @Query("course_id") courseId: Long,
        @Path("id") discussionId: Long
    ): DiscussionDto

    @GET("api/v1/discussions/{id}/replies")
    suspend fun replies(
        @Query("course_id") courseId: Long,
        @Path("id") discussionId: Long
    ): ReplyListDto

    @POST("api/v1/discussions/{id}/replies")
    suspend fun createReply(
        @Query("course_id") courseId: Long,
        @Path("id") discussionId: Long,
        @Body body: CreateReplyRequest
    ): ReplyDto

    @POST("api/v1/discussions/{id}/like")
    suspend fun likeDiscussion(
        @Query("course_id") courseId: Long,
        @Path("id") discussionId: Long
    ): LikeDto

    @DELETE("api/v1/discussions/{id}")
    suspend fun deleteDiscussion(
        @Query("course_id") courseId: Long,
        @Path("id") discussionId: Long
    ): MessageDto

    // ---------------- 直播 ----------------
    @GET("api/v1/live-sessions")
    suspend fun liveSessions(@Query("course_id") courseId: Long? = null): LiveSessionListDto

    // ---------------- AI 助教 ----------------
    @POST("api/v1/ai/chat")
    suspend fun aiChat(@Body body: AiChatRequest): AiChatResponse

    @GET("api/v1/ai/conversations/{id}")
    suspend fun aiConversation(@Path("id") conversationId: Long): AiConversationDto

    /** 章节整体 AI 总结（缓存优先） */
    @GET("api/v1/ai/chapters/{id}/summary")
    suspend fun aiChapterSummary(@Path("id") chapterId: Long): AiChapterSummaryDto

    /** 视频时间段 AI 知识点（按播放位置匹配字幕分片，缓存优先） */
    @GET("api/v1/ai/videos/{id}/knowledge")
    suspend fun aiVideoKnowledge(
        @Path("id") videoId: Long,
        @Query("position") positionSeconds: Int
    ): AiVideoKnowledgeDto

    /** 错题 AI 错因分析（缓存优先） */
    @GET("api/v1/ai/wrong-questions/{id}/analysis")
    suspend fun aiWrongAnalysis(@Path("id") questionId: Long): AiWrongAnalysisDto

    // ---- 种草笔记 / 推荐流 ----
    @POST("api/v1/notes")
    suspend fun publishNote(@Body body: NotePublishRequest): StudyNoteDto

    @GET("api/v1/notes")
    suspend fun noteList(@Query("limit") limit: Int = 20): StudyNoteListDto

    @GET("api/v1/notes/{id}")
    suspend fun noteDetail(@Path("id") noteId: Long): StudyNoteDetailDto

    @POST("api/v1/notes/{id}/like")
    suspend fun likeNote(@Path("id") noteId: Long): StudyNoteLikeDto

    @DELETE("api/v1/notes/{id}/like")
    suspend fun unlikeNote(@Path("id") noteId: Long): StudyNoteLikeDto

    @POST("api/v1/notes/{id}/comments")
    suspend fun commentNote(@Path("id") noteId: Long, @Body body: StudyNoteCommentRequest): StudyNoteCommentDto

    @GET("api/v1/feed/recommend")
    suspend fun recommendFeed(): RecommendFeedDto

    // ---------------- 个人中心 ----------------
    @GET("api/v1/profile")
    suspend fun profile(): ProfileDto

    @PUT("api/v1/profile")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): ProfileDto

    @GET("api/v1/profile/interests")
    suspend fun interests(): CategoryListDto

    @PUT("api/v1/profile/interests")
    suspend fun updateInterests(@Body body: UpdateInterestsRequest): CategoryListDto

    // ---------------- 学习资产 ----------------
    @GET("api/v1/assets/favorites")
    suspend fun favorites(): FavoriteListDto

    @DELETE("api/v1/assets/favorites/{id}")
    suspend fun deleteFavorite(@Path("id") favoriteId: Long): MessageDto

    @GET("api/v1/assets/notes")
    suspend fun notes(): NoteListDto

    @POST("api/v1/assets/notes")
    suspend fun createNote(@Body body: SaveNoteRequest): NoteDto

    @PUT("api/v1/assets/notes/{id}")
    suspend fun updateNote(@Path("id") noteId: Long, @Body body: SaveNoteRequest): NoteDto

    @DELETE("api/v1/assets/notes/{id}")
    suspend fun deleteNote(@Path("id") noteId: Long): MessageDto

    @GET("api/v1/assets/posts")
    suspend fun posts(): PostListDto

    @GET("api/v1/assets/posts/{id}")
    suspend fun post(@Path("id") postId: Long): PostDto

    @GET("api/v1/assets/learning-records")
    suspend fun learningRecords(): LearningRecordListDto

    // ---------------- 学情 ----------------
    @GET("api/v1/analytics/overview")
    suspend fun analyticsOverview(@Query("period") period: String): PeriodSummaryDto

    @GET("api/v1/analytics/footprint")
    suspend fun analyticsFootprint(@Query("course_id") courseId: Long? = null): FootprintDto

    @GET("api/v1/analytics/courses/{id}")
    suspend fun courseAnalytics(
        @Path("id") courseId: Long,
        @Query("period") period: String
    ): CourseAnalyticsDto

    // ---------------- 课程资料下载 ----------------
    @Streaming
    @GET("api/v1/resources/{id}/download")
    suspend fun downloadResource(@Path("id") resourceId: Long): ResponseBody
}
