package com.zhixing.smartlearning.data.remote

import com.google.gson.annotations.SerializedName

/**
 * 学生端业务接口 DTO，与 server-java 的 `dto/business` 一一对应。
 * 后端统一输出 snake_case，这里逐字段显式映射，不依赖全局命名策略。
 */

// ---------------- 课程 ----------------
data class CategoryDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String
)

data class CategoryListDto(
    @SerializedName("items") val items: List<CategoryDto> = emptyList()
)

data class CourseDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("cover_url") val coverUrl: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("teacher") val teacher: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("course_type") val courseType: String? = "free",
    @SerializedName("price") val price: String? = "0",
    @SerializedName("buy_status") val buyStatus: Boolean = false,
    @SerializedName("subscribe_status") val subscribeStatus: Boolean = false
)

data class CoursePageDto(
    @SerializedName("items") val items: List<CourseDto> = emptyList(),
    @SerializedName("has_more") val hasMore: Boolean = false,
    @SerializedName("page") val page: Int = 1,
    @SerializedName("total") val total: Int = 0
)

data class CourseDetailDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("cover_url") val coverUrl: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("teacher") val teacher: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("objectives") val objectives: List<String> = emptyList(),
    @SerializedName("difficulty") val difficulty: String? = null,
    @SerializedName("target_audience") val targetAudience: String? = null,
    @SerializedName("subscribed") val subscribed: Boolean = false,
    @SerializedName("course_type") val courseType: String? = "free",
    @SerializedName("price") val price: String? = "0",
    @SerializedName("buy_status") val buyStatus: Boolean = false
)

data class LessonBriefDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("duration_seconds") val durationSeconds: Int = 0,
    @SerializedName("completed") val completed: Boolean = false
)

data class ChapterDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("lessons") val lessons: List<LessonBriefDto> = emptyList()
)

data class ChapterListDto(
    @SerializedName("items") val items: List<ChapterDto> = emptyList()
)

data class EnrollmentDto(
    @SerializedName("status") val status: String? = null
)

data class MyCourseDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("cover_url") val coverUrl: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("teacher") val teacher: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("progress") val progress: Double = 0.0,
    @SerializedName("last_study_text") val lastStudyText: String? = null
)

data class MyCourseListDto(
    @SerializedName("items") val items: List<MyCourseDto> = emptyList()
)

data class RecommendationDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("cover_url") val coverUrl: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("teacher") val teacher: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("reason") val reason: String? = null
)

data class MaterialDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("file_type") val fileType: String? = null,
    @SerializedName("required") val required: Boolean = false,
    @SerializedName("completed") val completed: Boolean = false
)

data class LessonDetailDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long = 0,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("chapter_title") val chapterTitle: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("video_url") val videoUrl: String? = null,
    @SerializedName("duration_seconds") val durationSeconds: Int = 0,
    @SerializedName("description") val description: String? = null,
    @SerializedName("materials") val materials: List<MaterialDto> = emptyList(),
    @SerializedName("position_seconds") val positionSeconds: Int = 0,
    @SerializedName("watched_seconds") val watchedSeconds: Int = 0,
    @SerializedName("completed") val completed: Boolean = false,
    @SerializedName("prev_lesson_id") val prevLessonId: Long? = null,
    @SerializedName("next_lesson_id") val nextLessonId: Long? = null,
    @SerializedName("video_id") val videoId: Long? = null,
    @SerializedName("chapter_id") val chapterId: Long = 0
)

/** 章节整体 AI 总结 */
data class AiChapterSummaryDto(
    @SerializedName("chapter_id") val chapterId: Long,
    @SerializedName("content") val content: String? = null,
    @SerializedName("cached") val cached: Boolean = false
)

/** 视频时间段 AI 知识点 */
data class AiVideoKnowledgeDto(
    @SerializedName("video_id") val videoId: Long,
    @SerializedName("position_seconds") val positionSeconds: Int = 0,
    @SerializedName("segment_start") val segmentStart: Int = 0,
    @SerializedName("segment_end") val segmentEnd: Int = 0,
    @SerializedName("content") val content: String? = null,
    @SerializedName("cached") val cached: Boolean = false
)

/** 错题 AI 错因分析 */
data class AiWrongAnalysisDto(
    @SerializedName("question_id") val questionId: Long,
    @SerializedName("content") val content: String? = null,
    @SerializedName("cached") val cached: Boolean = false
)

data class ProgressDto(
    @SerializedName("position_seconds") val positionSeconds: Int = 0,
    @SerializedName("watched_seconds") val watchedSeconds: Int = 0,
    @SerializedName("duration_seconds") val durationSeconds: Int = 0,
    @SerializedName("completed") val completed: Boolean = false
)

data class WatchSegmentDto(
    @SerializedName("start_second") val startSecond: Int,
    @SerializedName("end_second") val endSecond: Int
)

data class ProgressReportRequest(
    @SerializedName("position_seconds") val positionSeconds: Int,
    @SerializedName("watched_seconds") val watchedSeconds: Int,
    @SerializedName("duration_seconds") val durationSeconds: Int,
    @SerializedName("segments") val segments: List<WatchSegmentDto>
)

data class MessageDto(
    @SerializedName("message") val message: String? = null
)

// ---------------- 考试 ----------------
data class ExamDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("question_count") val questionCount: Int = 0,
    @SerializedName("status") val status: String? = null,
    @SerializedName("score") val score: Int? = null,
    @SerializedName("exam_type") val examType: String? = null,
    @SerializedName("attempts_used") val attemptsUsed: Int = 0,
    @SerializedName("max_attempts") val maxAttempts: Int = 0
)

data class ExamListDto(
    @SerializedName("items") val items: List<ExamDto> = emptyList()
)

data class ExamDetailDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("question_count") val questionCount: Int = 0,
    @SerializedName("total_score") val totalScore: Int = 0,
    @SerializedName("pass_score") val passScore: Int = 0,
    @SerializedName("max_attempts") val maxAttempts: Int = 0,
    @SerializedName("attempts_used") val attemptsUsed: Int = 0,
    @SerializedName("exam_type") val examType: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("result_released") val resultReleased: Boolean = false,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("end_at") val endAt: String? = null
)

data class OptionDto(
    @SerializedName("key") val key: String? = null,
    @SerializedName("content") val content: String? = null
)

data class QuestionDto(
    @SerializedName("id") val id: Long,
    @SerializedName("question_type") val questionType: String? = null,
    @SerializedName("stem") val stem: String? = null,
    @SerializedName("score") val score: Int = 0,
    @SerializedName("options") val options: List<OptionDto> = emptyList()
)

data class AttemptStartDto(
    @SerializedName("attempt_id") val attemptId: Long,
    @SerializedName("exam_id") val examId: Long = 0,
    @SerializedName("exam_title") val examTitle: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("started_at") val startedAt: String? = null,
    @SerializedName("deadline_at") val deadlineAt: String? = null,
    @SerializedName("server_time") val serverTime: String? = null,
    @SerializedName("questions") val questions: List<QuestionDto> = emptyList(),
    @SerializedName("saved_answers") val savedAnswers: Map<String, String> = emptyMap()
)

data class SavedAnswerDto(
    @SerializedName("question_id") val questionId: Long,
    @SerializedName("answer") val answer: String
)

data class SaveAnswersRequest(
    @SerializedName("answers") val answers: List<SavedAnswerDto>
)

data class SaveAnswersResponse(
    @SerializedName("saved") val saved: Int = 0,
    @SerializedName("saved_at") val savedAt: String? = null
)

/** 考中风控事件（切后台 / 多窗口 / 分屏），occurred_at 为 UTC ISO 时间。 */
data class RiskEventDto(
    @SerializedName("event_type") val eventType: String,
    @SerializedName("occurred_at") val occurredAt: String? = null,
    @SerializedName("detail") val detail: String? = null
)

data class RiskEventsRequest(
    @SerializedName("events") val events: List<RiskEventDto>
)

data class RiskEventsResponse(
    @SerializedName("saved") val saved: Int = 0
)

data class SubmitResultDto(
    @SerializedName("attempt_id") val attemptId: Long,
    @SerializedName("status") val status: String? = null,
    @SerializedName("objective_score") val objectiveScore: Int = 0,
    @SerializedName("total_score") val totalScore: Int? = null,
    @SerializedName("graded") val graded: Boolean = false,
    @SerializedName("submitted_at") val submittedAt: String? = null
)

data class ResultQuestionDto(
    @SerializedName("question_id") val questionId: Long,
    @SerializedName("question_type") val questionType: String? = null,
    @SerializedName("stem") val stem: String? = null,
    @SerializedName("score") val score: Int = 0,
    @SerializedName("my_answer") val myAnswer: String? = null,
    @SerializedName("correct_answer") val correctAnswer: String? = null,
    @SerializedName("correct") val correct: Boolean? = null,
    @SerializedName("analysis") val analysis: String? = null,
    @SerializedName("my_score") val myScore: Int? = null,
    @SerializedName("graded") val graded: Boolean = false
)

data class AttemptResultDto(
    @SerializedName("attempt_id") val attemptId: Long,
    @SerializedName("exam_title") val examTitle: String? = null,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("total_score") val totalScore: Int = 0,
    @SerializedName("pass_score") val passScore: Int = 0,
    @SerializedName("score") val score: Int? = null,
    @SerializedName("objective_score") val objectiveScore: Int = 0,
    @SerializedName("subjective_score") val subjectiveScore: Int? = null,
    @SerializedName("graded") val graded: Boolean = false,
    @SerializedName("submitted_at") val submittedAt: String? = null,
    @SerializedName("result_released") val resultReleased: Boolean = false,
    @SerializedName("questions") val questions: List<ResultQuestionDto> = emptyList()
)

data class ScoreRecordDto(
    @SerializedName("attempt_id") val attemptId: Long,
    @SerializedName("exam_title") val examTitle: String? = null,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("score") val score: Int? = null,
    @SerializedName("total_score") val totalScore: Int = 0,
    @SerializedName("submitted_at") val submittedAt: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0
)

data class ScoreListDto(
    @SerializedName("items") val items: List<ScoreRecordDto> = emptyList()
)

data class WrongQuestionDto(
    @SerializedName("question_id") val questionId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("knowledge_tag") val knowledgeTag: String? = null,
    @SerializedName("stem") val stem: String? = null,
    @SerializedName("my_answer") val myAnswer: String? = null,
    @SerializedName("correct_answer") val correctAnswer: String? = null,
    @SerializedName("analysis") val analysis: String? = null
)

data class WrongQuestionListDto(
    @SerializedName("items") val items: List<WrongQuestionDto> = emptyList()
)

// ---------------- 讨论 / 公告 ----------------
data class AuthorDto(
    @SerializedName("id") val id: Long,
    @SerializedName("name") val name: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null
)

data class DiscussionDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long = 0,
    @SerializedName("author") val author: AuthorDto? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("reply_count") val replyCount: Int = 0,
    @SerializedName("like_count") val likeCount: Int = 0,
    @SerializedName("category") val category: String? = null,
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("mine") val mine: Boolean = false
)

data class DiscussionListDto(
    @SerializedName("items") val items: List<DiscussionDto> = emptyList()
)

data class CreateDiscussionRequest(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("content") val content: String,
    @SerializedName("category") val category: String
)

data class ReplyDto(
    @SerializedName("id") val id: Long,
    @SerializedName("discussion_id") val discussionId: Long = 0,
    @SerializedName("author") val author: AuthorDto? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("like_count") val likeCount: Int = 0,
    @SerializedName("mine") val mine: Boolean = false
)

data class ReplyListDto(
    @SerializedName("items") val items: List<ReplyDto> = emptyList()
)

data class CreateReplyRequest(
    @SerializedName("content") val content: String
)

data class AnnouncementDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("published_at") val publishedAt: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("course_id") val courseId: Long? = null,
    @SerializedName("course_title") val courseTitle: String? = null
)

data class AnnouncementListDto(
    @SerializedName("items") val items: List<AnnouncementDto> = emptyList()
)

// ---------------- 首页 / 学情 ----------------
data class StatsDto(
    @SerializedName("today_study_minutes") val todayStudyMinutes: Int = 0,
    @SerializedName("pending_task_count") val pendingTaskCount: Int = 0,
    @SerializedName("course_count") val courseCount: Int = 0
)

data class ContinueLearningDto(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("chapter_title") val chapterTitle: String? = null,
    @SerializedName("lesson_id") val lessonId: Long,
    @SerializedName("lesson_title") val lessonTitle: String? = null,
    @SerializedName("progress") val progress: Double = 0.0,
    @SerializedName("last_position_seconds") val lastPositionSeconds: Int = 0
)

data class TodoDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("deadline_text") val deadlineText: String? = null,
    @SerializedName("deadline_at_millis") val deadlineAtMillis: Long = 0,
    @SerializedName("urgent") val urgent: Boolean = false,
    @SerializedName("description") val description: String? = null,
    @SerializedName("course_id") val courseId: Long? = null,
    @SerializedName("lesson_id") val lessonId: Long? = null
)

data class HomeDto(
    @SerializedName("unread_count") val unreadCount: Int = 0,
    @SerializedName("stats") val stats: StatsDto? = null,
    @SerializedName("continue_learning") val continueLearning: ContinueLearningDto? = null,
    @SerializedName("todos") val todos: List<TodoDto> = emptyList(),
    @SerializedName("announcements") val announcements: List<AnnouncementDto> = emptyList(),
    @SerializedName("recommendations") val recommendations: List<RecommendationDto> = emptyList()
)

data class DailyPointDto(
    @SerializedName("label") val label: String? = null,
    @SerializedName("minutes") val minutes: Int = 0
)

data class CourseProgressDto(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("progress_percent") val progressPercent: Int = 0,
    @SerializedName("last_studied_text") val lastStudiedText: String? = null
)

data class PeriodSummaryDto(
    @SerializedName("period") val period: String? = null,
    @SerializedName("study_minutes") val studyMinutes: Int = 0,
    @SerializedName("active_days") val activeDays: Int = 0,
    @SerializedName("tasks_completed") val tasksCompleted: Int = 0,
    @SerializedName("tasks_total") val tasksTotal: Int = 0,
    @SerializedName("attendance_present") val attendancePresent: Int = 0,
    @SerializedName("attendance_total") val attendanceTotal: Int = 0,
    @SerializedName("average_score") val averageScore: Int = 0,
    @SerializedName("daily_durations") val dailyDurations: List<DailyPointDto> = emptyList(),
    @SerializedName("course_progress") val courseProgress: List<CourseProgressDto> = emptyList(),
    @SerializedName("wrong_count") val wrongCount: Int = 0,
    @SerializedName("has_enough_data") val hasEnoughData: Boolean = false
)

data class DayCellDto(
    @SerializedName("date_key") val dateKey: String? = null,
    @SerializedName("date_label") val dateLabel: String? = null,
    @SerializedName("record_count") val recordCount: Int = 0,
    @SerializedName("total_minutes") val totalMinutes: Int = 0
)

data class MonthCellDto(
    @SerializedName("month_key") val monthKey: String? = null,
    @SerializedName("label") val label: String? = null,
    @SerializedName("record_count") val recordCount: Int = 0,
    @SerializedName("total_minutes") val totalMinutes: Int = 0
)

data class BarPointDto(
    @SerializedName("label") val label: String? = null,
    @SerializedName("range_label") val rangeLabel: String? = null,
    @SerializedName("minutes") val minutes: Int = 0,
    @SerializedName("date_keys") val dateKeys: List<String> = emptyList()
)

data class CourseShareDto(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("minutes") val minutes: Int = 0
)

data class SessionRecordDto(
    @SerializedName("id") val id: Long,
    @SerializedName("date_key") val dateKey: String? = null,
    @SerializedName("date_label") val dateLabel: String? = null,
    @SerializedName("course_id") val courseId: Long = 0,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("lesson_id") val lessonId: Long = 0,
    @SerializedName("lesson_title") val lessonTitle: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("time_range") val timeRange: String? = null
)

data class CourseOptionDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null
)

data class FootprintDto(
    @SerializedName("total_minutes") val totalMinutes: Int = 0,
    @SerializedName("active_days") val activeDays: Int = 0,
    @SerializedName("day_cells") val dayCells: List<DayCellDto> = emptyList(),
    @SerializedName("month_cells") val monthCells: List<MonthCellDto> = emptyList(),
    @SerializedName("daily_bars") val dailyBars: List<BarPointDto> = emptyList(),
    @SerializedName("weekly_bars") val weeklyBars: List<BarPointDto> = emptyList(),
    @SerializedName("course_shares") val courseShares: List<CourseShareDto> = emptyList(),
    @SerializedName("sessions") val sessions: List<SessionRecordDto> = emptyList(),
    @SerializedName("course_options") val courseOptions: List<CourseOptionDto> = emptyList()
)

data class ChapterProgressDto(
    @SerializedName("chapter_id") val chapterId: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("completed_lessons") val completedLessons: Int = 0,
    @SerializedName("total_lessons") val totalLessons: Int = 0,
    @SerializedName("first_lesson_id") val firstLessonId: Long = 0
)

data class TaskItemDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("deadline_text") val deadlineText: String? = null
)

data class ScoreTrendDto(
    @SerializedName("label") val label: String? = null,
    @SerializedName("score") val score: Int = 0
)

data class KnowledgeMasteryDto(
    @SerializedName("tag") val tag: String? = null,
    @SerializedName("accuracy_percent") val accuracyPercent: Int = 0,
    @SerializedName("wrong_count") val wrongCount: Int = 0
)

data class UnfinishedLessonDto(
    @SerializedName("lesson_id") val lessonId: Long,
    @SerializedName("chapter_title") val chapterTitle: String? = null,
    @SerializedName("lesson_title") val lessonTitle: String? = null,
    @SerializedName("progress_percent") val progressPercent: Int = 0
)

data class CourseAnalyticsDto(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("teacher") val teacher: String? = null,
    @SerializedName("period") val period: String? = null,
    @SerializedName("overall_progress_percent") val overallProgressPercent: Int = 0,
    @SerializedName("chapters") val chapters: List<ChapterProgressDto> = emptyList(),
    @SerializedName("tasks") val tasks: List<TaskItemDto> = emptyList(),
    @SerializedName("study_minutes") val studyMinutes: Int = 0,
    @SerializedName("attendance_rate_percent") val attendanceRatePercent: Int = 0,
    @SerializedName("score_trend") val scoreTrend: List<ScoreTrendDto> = emptyList(),
    @SerializedName("unfinished_lessons") val unfinishedLessons: List<UnfinishedLessonDto> = emptyList(),
    @SerializedName("knowledge_mastery") val knowledgeMastery: List<KnowledgeMasteryDto> = emptyList()
)

// ---------------- 个人中心 / 资产 ----------------
data class ProfileDto(
    @SerializedName("nickname") val nickname: String? = null,
    @SerializedName("real_name") val realName: String? = null,
    @SerializedName("school") val school: String? = null,
    @SerializedName("major") val major: String? = null,
    @SerializedName("student_number") val studentNumber: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("role_label") val roleLabel: String? = null,
    @SerializedName("avatar_url") val avatarUrl: String? = null
)

data class UpdateProfileRequest(
    @SerializedName("nickname") val nickname: String,
    @SerializedName("real_name") val realName: String,
    @SerializedName("school") val school: String,
    @SerializedName("major") val major: String,
    @SerializedName("student_number") val studentNumber: String,
    @SerializedName("avatar_url") val avatarUrl: String?
)

data class FavoriteDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("summary") val summary: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("withdrawn") val withdrawn: Boolean = false
)

data class FavoriteListDto(
    @SerializedName("items") val items: List<FavoriteDto> = emptyList()
)

/** 新增收藏请求；title / summary 留空时由服务端补课程标题与简介。 */
data class AddFavoriteRequest(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("summary") val summary: String? = null
)

data class NoteDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("lesson_id") val lessonId: Long? = null,
    @SerializedName("lesson_title") val lessonTitle: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("withdrawn") val withdrawn: Boolean = false
)

data class NoteListDto(
    @SerializedName("items") val items: List<NoteDto> = emptyList()
)

data class SaveNoteRequest(
    @SerializedName("course_id") val courseId: Long?,
    @SerializedName("lesson_id") val lessonId: Long?,
    @SerializedName("content") val content: String
)

data class PostDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("summary") val summary: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("withdrawn") val withdrawn: Boolean = false
)

data class PostListDto(
    @SerializedName("items") val items: List<PostDto> = emptyList()
)

data class LearningRecordDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("lesson_title") val lessonTitle: String? = null,
    @SerializedName("studied_at") val studiedAt: String? = null
)

data class LearningRecordListDto(
    @SerializedName("items") val items: List<LearningRecordDto> = emptyList()
)

// ---------------- 直播 ----------------
data class LiveSessionDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("teacher") val teacher: String? = null,
    @SerializedName("start_time") val startTime: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("stream_url") val streamUrl: String? = null,
    @SerializedName("scheduled_start") val scheduledStart: String? = null
)

data class LiveSessionListDto(
    @SerializedName("items") val items: List<LiveSessionDto> = emptyList()
)

// ---------------- AI 助教 ----------------
data class AiChatRequest(
    @SerializedName("course_id") val courseId: Long?,
    @SerializedName("lesson_id") val lessonId: Long?,
    @SerializedName("conversation_id") val conversationId: Long?,
    @SerializedName("message") val message: String
)

data class AiChatResponse(
    @SerializedName("conversation_id") val conversationId: Long,
    @SerializedName("answer") val answer: String? = null,
    @SerializedName("degraded") val degraded: Boolean = false
)

// ---------------- 电商化：订单 / 评价 / 笔记 ----------------
data class CreateOrderDto(
    @SerializedName("order_id") val orderId: Long,
    @SerializedName("order_no") val orderNo: String,
    @SerializedName("price") val price: String
)

data class PayOrderRequest(
    @SerializedName("order_no") val orderNo: String
)

data class OrderDto(
    @SerializedName("id") val id: Long,
    @SerializedName("order_no") val orderNo: String,
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("cover_img") val coverImg: String? = null,
    @SerializedName("price") val price: String? = null,
    @SerializedName("order_status") val orderStatus: String? = null,
    @SerializedName("order_time") val orderTime: String? = null
)

data class OrderListDto(
    @SerializedName("items") val items: List<OrderDto> = emptyList()
)

data class ReviewRequest(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("star_score") val starScore: Int,
    @SerializedName("content") val content: String,
    @SerializedName("img_url") val imgUrl: String? = null
)

data class ReviewDto(
    @SerializedName("id") val id: Long,
    @SerializedName("student_name") val studentName: String? = null,
    @SerializedName("star_score") val starScore: Int,
    @SerializedName("content") val content: String? = null,
    @SerializedName("img_url") val imgUrl: String? = null,
    @SerializedName("create_time") val createTime: String? = null
)

data class ReviewListDto(
    @SerializedName("items") val items: List<ReviewDto> = emptyList()
)

data class NotePublishRequest(
    @SerializedName("course_id") val courseId: Long?,
    @SerializedName("content") val content: String,
    @SerializedName("img_url") val imgUrl: String? = null
)

data class StudyNoteDto(
    @SerializedName("id") val id: Long,
    @SerializedName("student_name") val studentName: String? = null,
    @SerializedName("course_id") val courseId: Long? = null,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("img_url") val imgUrl: String? = null,
    @SerializedName("like_count") val likeCount: Int = 0,
    @SerializedName("liked") val liked: Boolean = false,
    @SerializedName("create_time") val createTime: String? = null
)

data class StudyNoteListDto(
    @SerializedName("items") val items: List<StudyNoteDto> = emptyList()
)

data class StudyNoteCommentRequest(
    @SerializedName("content") val content: String,
    @SerializedName("img_url") val imgUrl: String? = null
)

data class StudyNoteCommentDto(
    @SerializedName("id") val id: Long,
    @SerializedName("student_name") val studentName: String? = null,
    @SerializedName("content") val content: String? = null,
    @SerializedName("img_url") val imgUrl: String? = null,
    @SerializedName("create_time") val createTime: String? = null
)

data class StudyNoteDetailDto(
    @SerializedName("note") val note: StudyNoteDto,
    @SerializedName("comments") val comments: List<StudyNoteCommentDto> = emptyList()
)

data class StudyNoteLikeDto(
    @SerializedName("liked") val liked: Boolean,
    @SerializedName("like_count") val likeCount: Int
)

data class RecommendFeedItemDto(
    @SerializedName("type") val type: String,
    @SerializedName("course") val course: CourseDto? = null,
    @SerializedName("note") val note: StudyNoteDto? = null,
    @SerializedName("reason") val reason: String? = null
)

data class RecommendFeedDto(
    @SerializedName("items") val items: List<RecommendFeedItemDto> = emptyList()
)


data class StudentCheckinDto(
    @SerializedName("id") val id: Long,
    @SerializedName("course_id") val courseId: Long = 0,
    @SerializedName("course_title") val courseTitle: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("end_at") val endAt: String? = null,
    @SerializedName("active") val active: Boolean = false,
    @SerializedName("checked") val checked: Boolean = false,
    @SerializedName("checked_at") val checkedAt: String? = null
)

data class StudentCheckinListDto(
    @SerializedName("items") val items: List<StudentCheckinDto> = emptyList()
)