package com.zhixing.smartlearning.data.remote

import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** 教师端业务接口，对应 server-java 的 `/api/v1/teacher/...` 路由。 */
interface TeacherApi {

    @GET("api/v1/teacher/courses")
    suspend fun courses(): TeacherCourseListDto

    @GET("api/v1/teacher/courses/{id}")
    suspend fun courseDetail(@Path("id") courseId: Long): TeacherCourseDetailDto

    @POST("api/v1/teacher/courses")
    suspend fun createCourse(@Body body: TeacherCourseRequest): IdDto

    @PUT("api/v1/teacher/courses/{id}")
    suspend fun updateCourse(@Path("id") courseId: Long, @Body body: TeacherCourseRequest): MessageDto

    @POST("api/v1/teacher/courses/{id}/publish")
    suspend fun publishCourse(@Path("id") courseId: Long): MessageDto

    @POST("api/v1/teacher/courses/{id}/unpublish")
    suspend fun unpublishCourse(@Path("id") courseId: Long): MessageDto

    @DELETE("api/v1/teacher/courses/{id}")
    suspend fun deleteCourse(@Path("id") courseId: Long): MessageDto

    @Multipart
    @POST("api/v1/teacher/courses/{id}/cover")
    suspend fun uploadCourseCover(@Path("id") courseId: Long, @Part file: MultipartBody.Part): MessageDto

    // ---- 章节 / 课时 ----
    @POST("api/v1/teacher/courses/{id}/chapters")
    suspend fun createChapter(@Path("id") courseId: Long, @Body body: ChapterRequest): IdDto

    @PUT("api/v1/teacher/chapters/{id}")
    suspend fun updateChapter(@Path("id") chapterId: Long, @Body body: ChapterRequest): MessageDto

    @DELETE("api/v1/teacher/chapters/{id}")
    suspend fun deleteChapter(@Path("id") chapterId: Long): MessageDto

    @POST("api/v1/teacher/chapters/{id}/move")
    suspend fun moveChapter(@Path("id") chapterId: Long, @Body body: MoveRequest): MessageDto

    @POST("api/v1/teacher/chapters/{id}/lessons")
    suspend fun createLesson(@Path("id") chapterId: Long, @Body body: TeacherLessonRequest): IdDto

    @PUT("api/v1/teacher/lessons/{id}")
    suspend fun updateLesson(@Path("id") lessonId: Long, @Body body: TeacherLessonRequest): MessageDto

    @DELETE("api/v1/teacher/lessons/{id}")
    suspend fun deleteLesson(@Path("id") lessonId: Long): MessageDto

    @POST("api/v1/teacher/lessons/{id}/move")
    suspend fun moveLesson(@Path("id") lessonId: Long, @Body body: MoveRequest): MessageDto

    // ---- 课时视频 ----
    @Multipart
    @POST("api/v1/teacher/lessons/{id}/videos/upload")
    suspend fun uploadLessonVideo(
        @Path("id") lessonId: Long,
        @Query("duration_seconds") durationSeconds: Int?,
        @Part file: MultipartBody.Part
    ): TeacherVideoDto

    /** 课时已绑定的托管视频（用于教师端预览）。 */
    @GET("api/v1/teacher/lessons/{id}/videos")
    suspend fun lessonVideos(@Path("id") lessonId: Long): TeacherVideoListDto

    // ---- 资料 ----
    @Multipart
    @POST("api/v1/teacher/resources/upload")
    suspend fun uploadResource(
        @Part("course_id") courseId: RequestBody,
        @Part("lesson_id") lessonId: RequestBody,
        @Part("title") title: RequestBody,
        @Part file: MultipartBody.Part
    ): IdDto

    @DELETE("api/v1/teacher/resources/{id}")
    suspend fun deleteResource(@Path("id") resourceId: Long): MessageDto

    // ---- 工作台 ----
    @GET("api/v1/teacher/dashboard")
    suspend fun dashboard(): TeacherDashboardDto

    // ---- 题库 ----
    @GET("api/v1/teacher/questions")
    suspend fun questions(@Query("course_id") courseId: Long? = null): TeacherQuestionListDto

    @POST("api/v1/teacher/questions")
    suspend fun createQuestion(@Body body: TeacherQuestionRequest): IdDto

    @PUT("api/v1/teacher/questions/{id}")
    suspend fun updateQuestion(@Path("id") questionId: Long, @Body body: TeacherQuestionRequest): IdDto

    @DELETE("api/v1/teacher/questions/{id}")
    suspend fun deleteQuestion(@Path("id") questionId: Long): MessageDto

    @POST("api/v1/teacher/questions/{id}/enabled")
    suspend fun setQuestionEnabled(
        @Path("id") questionId: Long,
        @Query("enabled") enabled: Boolean
    ): MessageDto

    // ---- 考试 ----
    @GET("api/v1/teacher/exams")
    suspend fun exams(): TeacherExamListDto

    @GET("api/v1/teacher/exams/{id}")
    suspend fun exam(@Path("id") examId: Long): TeacherExamDto

    @POST("api/v1/teacher/exams")
    suspend fun createExam(@Body body: TeacherExamRequest): IdDto

    @POST("api/v1/teacher/exams/{id}/unpublish")
    suspend fun unpublishExam(@Path("id") examId: Long): MessageDto

    @POST("api/v1/teacher/exams/{id}/publish")
    suspend fun publishExam(@Path("id") examId: Long): MessageDto

    @POST("api/v1/teacher/exams/{id}/release")
    suspend fun releaseExamResult(@Path("id") examId: Long): MessageDto

    @GET("api/v1/teacher/attempts/{id}")
    suspend fun attemptForGrading(@Path("id") attemptId: Long): AttemptResultDto

    @POST("api/v1/teacher/attempts/{id}/grade")
    suspend fun gradeAttempt(
        @Path("id") attemptId: Long,
        @Body body: TeacherGradeRequest
    ): MessageDto

    // ---- 学生学习情况 ----
    @GET("api/v1/teacher/students")
    suspend fun students(@Query("course_id") courseId: Long? = null): TeacherStudentListDto

    // ---- 讨论管理 ----
    @GET("api/v1/teacher/discussions")
    suspend fun discussions(@Query("course_id") courseId: Long? = null): TeacherDiscussionListDto

    // ---- 公告管理 ----
    @GET("api/v1/teacher/announcements")
    suspend fun teacherAnnouncements(): TeacherAnnouncementListDto

    @POST("api/v1/teacher/announcements")
    suspend fun createAnnouncement(@Body body: TeacherAnnouncementRequest): IdDto

    @POST("api/v1/teacher/announcements/{id}")
    suspend fun updateAnnouncement(
        @Path("id") announcementId: Long,
        @Body body: TeacherAnnouncementRequest
    ): MessageDto

    @DELETE("api/v1/teacher/announcements/{id}")
    suspend fun deleteAnnouncement(@Path("id") announcementId: Long): MessageDto

    // ---- 课堂签到 ----
    @GET("api/v1/teacher/checkins")
    suspend fun checkins(@Query("course_id") courseId: Long? = null): TeacherCheckinListDto

    @POST("api/v1/teacher/checkins")
    suspend fun createCheckin(@Body body: CheckinCreateRequest): IdDto

    @GET("api/v1/teacher/checkins/{id}")
    suspend fun checkinDetail(@Path("id") sessionId: Long): TeacherCheckinDetailDto

    @DELETE("api/v1/teacher/checkins/{id}")
    suspend fun deleteCheckin(@Path("id") sessionId: Long): MessageDto
}

data class TeacherCourseDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("category_id") val categoryId: Long? = null,
    @SerializedName("level") val level: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("student_count") val studentCount: Int = 0,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("cover_img") val coverImg: String? = null
)

data class TeacherCourseListDto(
    @SerializedName("items") val items: List<TeacherCourseDto> = emptyList()
)

data class TeacherCourseRequest(
    @SerializedName("title") val title: String,
    @SerializedName("summary") val summary: String,
    @SerializedName("category_id") val categoryId: Long? = null,
    @SerializedName("difficulty") val difficulty: String? = null,
    @SerializedName("cover_url") val coverUrl: String? = null
)

data class TeacherCourseDetailDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("category_id") val categoryId: Long? = null,
    @SerializedName("level") val level: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("student_count") val studentCount: Int = 0,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("cover_img") val coverImg: String? = null,
    @SerializedName("chapters") val chapters: List<TeacherChapterDto> = emptyList()
)

data class TeacherChapterDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("lessons") val lessons: List<TeacherLessonDto> = emptyList()
)

data class TeacherLessonDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("description") val description: String? = null,
    @SerializedName("video_url") val videoUrl: String? = null,
    @SerializedName("materials") val materials: List<TeacherMaterialDto> = emptyList()
)

data class TeacherVideoListDto(
    @SerializedName("items") val items: List<TeacherVideoDto> = emptyList()
)

data class TeacherVideoDto(    @SerializedName("id") val id: Long,
    @SerializedName("lesson_id") val lessonId: Long = 0,
    @SerializedName("course_id") val courseId: Long = 0,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("file_size") val fileSize: Long = 0,
    @SerializedName("duration_seconds") val durationSeconds: Int = 0,
    @SerializedName("status") val status: String? = null,
    @SerializedName("play_url") val streamUrl: String? = null
)

data class TeacherMaterialDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("file_type") val fileType: String? = null,
    @SerializedName("size_bytes") val sizeBytes: Long = 0,
    @SerializedName("file_url") val fileUrl: String? = null
)

data class ChapterRequest(
    @SerializedName("title") val title: String
)

data class TeacherLessonRequest(
    @SerializedName("title") val title: String,
    @SerializedName("duration_seconds") val durationSeconds: Int,
    @SerializedName("description") val description: String? = null
)

data class MoveRequest(
    @SerializedName("direction") val direction: String
)

data class IdDto(
    @SerializedName("id") val id: Long
)

// ======================= 教师端查询 / 管理 DTO =======================

data class TeacherDashboardDto(
    @SerializedName("teacher_name") val teacherName: String? = null,
    @SerializedName("course_count") val courseCount: Int = 0,
    @SerializedName("published_count") val publishedCount: Int = 0,
    @SerializedName("student_count") val studentCount: Int = 0,
    @SerializedName("exam_count") val examCount: Int = 0,
    @SerializedName("live_count") val liveCount: Int = 0,
    @SerializedName("pending_discussion_count") val pendingDiscussionCount: Int = 0,
    @SerializedName("recent_courses") val recentCourses: List<TeacherCourseDto> = emptyList(),
    @SerializedName("pending_discussions") val pendingDiscussions: List<TeacherDiscussionDto> = emptyList(),
    @SerializedName("pending_grading") val pendingGrading: Int = 0,
    @SerializedName("active_exam_count") val activeExamCount: Int = 0,
    @SerializedName("upcoming_live_count") val upcomingLiveCount: Int = 0,
    @SerializedName("weekly_learning_count") val weeklyLearningCount: Int = 0,
    @SerializedName("schedules") val schedules: List<TeacherScheduleDto> = emptyList()
)

data class TeacherScheduleDto(
    @SerializedName("kind") val kind: String = "",
    @SerializedName("id") val id: Long = 0,
    @SerializedName("title") val title: String = "",
    @SerializedName("course_title") val courseTitle: String = "",
    @SerializedName("time_text") val timeText: String = "",
    @SerializedName("status") val status: String = ""
)

data class TeacherQuestionOptionDto(
    @SerializedName("key") val key: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("correct") val correct: Boolean = false
)

data class TeacherQuestionDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("question_type") val questionType: String? = null,
    @SerializedName("stem") val stem: String? = null,
    @SerializedName("options") val options: List<TeacherQuestionOptionDto> = emptyList(),
    @SerializedName("answer_key") val answerKey: String? = null,
    @SerializedName("explanation") val explanation: String? = null,
    @SerializedName("knowledge_tag") val knowledgeTag: String? = null,
    @SerializedName("score") val score: Int = 5,
    @SerializedName("enabled") val enabled: Boolean = true
)

data class TeacherQuestionListDto(
    @SerializedName("items") val items: List<TeacherQuestionDto> = emptyList()
)

data class TeacherQuestionOptionRequest(
    @SerializedName("key") val key: String,
    @SerializedName("content") val content: String,
    @SerializedName("correct") val correct: Boolean
)

data class TeacherQuestionRequest(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("question_type") val questionType: String,
    @SerializedName("stem") val stem: String,
    @SerializedName("analysis") val analysis: String? = null,
    @SerializedName("knowledge_tag") val knowledgeTag: String? = null,
    @SerializedName("score") val score: Int = 5,
    @SerializedName("answer_key") val answerKey: String? = null,
    @SerializedName("options") val options: List<TeacherQuestionOptionRequest> = emptyList()
)

data class TeacherExamAttemptDto(
    @SerializedName("id") val id: Long,
    @SerializedName("exam_id") val examId: Long,
    @SerializedName("student_id") val studentId: Long,
    @SerializedName("student_name") val studentName: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("score") val score: Int? = null,
    @SerializedName("objective_score") val objectiveScore: Int? = null,
    @SerializedName("subjective_score") val subjectiveScore: Int? = null,
    @SerializedName("graded") val graded: Boolean = false,
    @SerializedName("submitted_at") val submittedAt: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0
)

data class TeacherExamDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("exam_type") val examType: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("total_score") val totalScore: Int = 0,
    @SerializedName("pass_score") val passScore: Int = 0,
    @SerializedName("max_attempts") val maxAttempts: Int = 1,
    @SerializedName("status") val status: String? = null,
    @SerializedName("result_released") val resultReleased: Boolean = false,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("end_at") val endAt: String? = null,
    @SerializedName("question_count") val questionCount: Int = 0,
    @SerializedName("question_ids") val questionIds: List<String> = emptyList(),
    @SerializedName("attempts") val attempts: List<TeacherExamAttemptDto> = emptyList()
)

data class TeacherExamListDto(
    @SerializedName("items") val items: List<TeacherExamDto> = emptyList()
)

data class TeacherExamQuestionRequest(
    @SerializedName("question_id") val questionId: Long,
    @SerializedName("score") val score: Int,
    @SerializedName("sort_order") val sortOrder: Int? = null
)

data class TeacherExamRequest(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String? = null,
    @SerializedName("exam_type") val examType: String = "formal",
    @SerializedName("duration_minutes") val durationMinutes: Int = 30,
    @SerializedName("total_score") val totalScore: Int = 100,
    @SerializedName("pass_score") val passScore: Int = 60,
    @SerializedName("max_attempts") val maxAttempts: Int = 1,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("end_at") val endAt: String? = null,
    @SerializedName("questions") val questions: List<TeacherExamQuestionRequest> = emptyList()
)

data class TeacherStudentDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String? = null,
    @SerializedName("username") val username: String? = null,
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("progress_percent") val progressPercent: Int = 0,
    @SerializedName("last_study_text") val lastStudyText: String? = null,
    @SerializedName("average_score") val averageScore: Int = 0,
    @SerializedName("exam_count") val examCount: Int = 0,
    @SerializedName("completed_lessons") val completedLessons: Int = 0,
    @SerializedName("total_lessons") val totalLessons: Int = 0
)

data class TeacherStudentListDto(
    @SerializedName("items") val items: List<TeacherStudentDto> = emptyList()
)

data class TeacherDiscussionReplyDto(
    @SerializedName("id") val id: Long,
    @SerializedName("author") val author: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("teacher") val teacher: Boolean = false
)

data class TeacherDiscussionDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("author") val author: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("replies") val replies: List<TeacherDiscussionReplyDto> = emptyList()
)

data class TeacherDiscussionListDto(
    @SerializedName("items") val items: List<TeacherDiscussionDto> = emptyList()
)

data class TeacherGradeItem(
    @SerializedName("question_id") val questionId: Long,
    @SerializedName("score") val score: Int
)

data class TeacherGradeRequest(
    @SerializedName("answers") val answers: List<TeacherGradeItem>,
    @SerializedName("release_result") val releaseResult: Boolean = false
)

data class TeacherAnnouncementDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long? = null,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("published_at") val publishedAt: String? = null
)

data class TeacherAnnouncementListDto(
    @SerializedName("items") val items: List<TeacherAnnouncementDto> = emptyList()
)

data class TeacherAnnouncementRequest(
    @SerializedName("course_id") val courseId: Long? = null,
    @SerializedName("title") val title: String,
    @SerializedName("content") val content: String
)

data class TeacherCheckinDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long = 0,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("end_at") val endAt: String? = null,
    @SerializedName("active") val active: Boolean = false,
    @SerializedName("total_students") val totalStudents: Int = 0,
    @SerializedName("checked_count") val checkedCount: Int = 0
)

data class TeacherCheckinListDto(
    @SerializedName("items") val items: List<TeacherCheckinDto> = emptyList()
)

data class TeacherCheckinRecordDto(
    @SerializedName("student_id") val studentId: Long,
    @SerializedName("student_name") val studentName: String? = null,
    @SerializedName("username") val username: String? = null,
    @SerializedName("checked_at") val checkedAt: String? = null
)

data class TeacherCheckinDetailDto(
    @SerializedName("session") val session: TeacherCheckinDto,
    @SerializedName("records") val records: List<TeacherCheckinRecordDto> = emptyList()
)

data class CheckinCreateRequest(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("title") val title: String,
    @SerializedName("duration_minutes") val durationMinutes: Int
)
