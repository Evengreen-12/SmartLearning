package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.model.Announcement
import com.zhixing.smartlearning.data.model.AnalyticsPeriod
import com.zhixing.smartlearning.data.model.Chapter
import com.zhixing.smartlearning.data.model.ChapterProgress
import com.zhixing.smartlearning.data.model.ContinueLearningItem
import com.zhixing.smartlearning.data.model.Course
import com.zhixing.smartlearning.data.model.CourseAnalyticsData
import com.zhixing.smartlearning.data.model.CourseDetail
import com.zhixing.smartlearning.data.model.CourseDurationShare
import com.zhixing.smartlearning.data.model.CourseProgressItem
import com.zhixing.smartlearning.data.model.CourseSubscriptionStatus
import com.zhixing.smartlearning.data.model.CourseTaskItem
import com.zhixing.smartlearning.data.model.CourseTaskStatus
import com.zhixing.smartlearning.data.model.DailyDurationPoint
import com.zhixing.smartlearning.data.model.Discussion
import com.zhixing.smartlearning.data.model.ExamAttempt
import com.zhixing.smartlearning.data.model.ExamDetail
import com.zhixing.smartlearning.data.model.ExamInfo
import com.zhixing.smartlearning.data.model.ExamQuestion
import com.zhixing.smartlearning.data.model.ExamQuestionType
import com.zhixing.smartlearning.data.model.ExamResult
import com.zhixing.smartlearning.data.model.ExamResultQuestion
import com.zhixing.smartlearning.data.model.ExamStatus
import com.zhixing.smartlearning.data.model.ExamSubmitResult
import com.zhixing.smartlearning.data.model.FavoriteItem
import com.zhixing.smartlearning.data.model.FootprintBarPoint
import com.zhixing.smartlearning.data.model.FootprintData
import com.zhixing.smartlearning.data.model.FootprintDay
import com.zhixing.smartlearning.data.model.FootprintMonth
import com.zhixing.smartlearning.data.model.KnowledgeMastery
import com.zhixing.smartlearning.data.model.LearningRecord
import com.zhixing.smartlearning.data.model.Lesson
import com.zhixing.smartlearning.data.model.LessonDetail
import com.zhixing.smartlearning.data.model.LessonMaterial
import com.zhixing.smartlearning.data.model.LessonProgress
import com.zhixing.smartlearning.data.model.LiveSession
import com.zhixing.smartlearning.data.model.LiveStatus
import com.zhixing.smartlearning.data.model.NoteItem
import com.zhixing.smartlearning.data.model.PeriodSummary
import com.zhixing.smartlearning.data.model.PostItem
import com.zhixing.smartlearning.data.model.Reply
import com.zhixing.smartlearning.data.model.ScoreRecord
import com.zhixing.smartlearning.data.model.ScoreTrendPoint
import com.zhixing.smartlearning.data.model.StudentHomeData
import com.zhixing.smartlearning.data.model.StudentProfile
import com.zhixing.smartlearning.data.model.StudySessionRecord
import com.zhixing.smartlearning.data.model.StudyStats
import com.zhixing.smartlearning.data.model.StudyTodo
import com.zhixing.smartlearning.data.model.TodoType
import com.zhixing.smartlearning.data.model.UnfinishedLesson
import com.zhixing.smartlearning.data.model.UserSummary
import com.zhixing.smartlearning.data.model.WrongQuestion
import com.zhixing.smartlearning.data.remote.AnnouncementDto
import com.zhixing.smartlearning.data.remote.AttemptResultDto
import com.zhixing.smartlearning.data.remote.AttemptStartDto
import com.zhixing.smartlearning.data.remote.AuthorDto
import com.zhixing.smartlearning.data.remote.ChapterDto
import com.zhixing.smartlearning.data.remote.CourseAnalyticsDto
import com.zhixing.smartlearning.data.remote.CourseDetailDto
import com.zhixing.smartlearning.data.remote.CourseDto
import com.zhixing.smartlearning.data.remote.CourseProgressDto
import com.zhixing.smartlearning.data.remote.DiscussionDto
import com.zhixing.smartlearning.data.remote.ExamDto
import com.zhixing.smartlearning.data.remote.FavoriteDto
import com.zhixing.smartlearning.data.remote.FootprintDto
import com.zhixing.smartlearning.data.remote.HomeDto
import com.zhixing.smartlearning.data.remote.LearningRecordDto
import com.zhixing.smartlearning.data.remote.LessonBriefDto
import com.zhixing.smartlearning.data.remote.LessonDetailDto
import com.zhixing.smartlearning.data.remote.LiveSessionDto
import com.zhixing.smartlearning.data.remote.MaterialDto
import com.zhixing.smartlearning.data.remote.MyCourseDto
import com.zhixing.smartlearning.data.remote.NoteDto
import com.zhixing.smartlearning.data.remote.PeriodSummaryDto
import com.zhixing.smartlearning.data.remote.PostDto
import com.zhixing.smartlearning.data.remote.ProfileDto
import com.zhixing.smartlearning.data.remote.ProgressDto
import com.zhixing.smartlearning.data.remote.QuestionDto
import com.zhixing.smartlearning.data.remote.RecommendationDto
import com.zhixing.smartlearning.data.remote.ReplyDto
import com.zhixing.smartlearning.data.remote.ResultQuestionDto
import com.zhixing.smartlearning.data.remote.ScoreRecordDto
import com.zhixing.smartlearning.data.remote.SubmitResultDto
import com.zhixing.smartlearning.data.remote.TaskItemDto
import com.zhixing.smartlearning.data.remote.TodoDto
import com.zhixing.smartlearning.data.remote.WrongQuestionDto
import com.zhixing.smartlearning.data.settings.ServerConfig

/** DTO → 领域模型映射。所有可选文本统一回退为空串，避免 UI 展示 null。 */

internal fun CourseDto.toCourse(): Course = Course(
    id = id.toString(),
    title = title.orEmpty(),
    coverUrl = ServerConfig.absoluteUrl(coverUrl),
    description = description.orEmpty(),
    teacher = teacher.orEmpty(),
    category = category.orEmpty(),
    status = if (status == "subscribed") {
        CourseSubscriptionStatus.SUBSCRIBED
    } else {
        CourseSubscriptionStatus.NOT_SUBSCRIBED
    },
    courseType = courseType ?: "free",
    price = price ?: "0",
    buyStatus = buyStatus,
    subscribeStatus = subscribeStatus
)

internal fun RecommendationDto.toCourse(): Course = Course(
    id = id.toString(),
    title = title.orEmpty(),
    coverUrl = ServerConfig.absoluteUrl(coverUrl),
    description = description.orEmpty(),
    teacher = teacher.orEmpty(),
    category = category.orEmpty(),
    status = CourseSubscriptionStatus.NOT_SUBSCRIBED,
    reason = reason
)

internal fun MyCourseDto.toCourse(): Course = Course(
    id = id.toString(),
    title = title.orEmpty(),
    coverUrl = ServerConfig.absoluteUrl(coverUrl),
    description = description.orEmpty(),
    teacher = teacher.orEmpty(),
    category = category.orEmpty(),
    status = CourseSubscriptionStatus.SUBSCRIBED
)

internal fun CourseDetailDto.toDetail(): CourseDetail = CourseDetail(
    id = id.toString(),
    title = title.orEmpty(),
    coverUrl = ServerConfig.absoluteUrl(coverUrl),
    description = description.orEmpty(),
    teacher = teacher.orEmpty(),
    objectives = objectives,
    difficulty = difficulty.orEmpty(),
    category = category.orEmpty(),
    targetAudience = targetAudience.orEmpty(),
    subscribed = subscribed,
    courseType = courseType ?: "free",
    price = price ?: "0",
    buyStatus = buyStatus
)

internal fun LessonBriefDto.toLesson(): Lesson = Lesson(
    id = id.toString(),
    title = title.orEmpty(),
    durationSeconds = durationSeconds,
    completed = completed
)

internal fun ChapterDto.toChapter(): Chapter = Chapter(
    id = id.toString(),
    title = title.orEmpty(),
    lessons = lessons.map { it.toLesson() }
)

internal fun MaterialDto.toMaterial(): LessonMaterial = LessonMaterial(
    id = id.toString(),
    name = name.orEmpty(),
    url = url.orEmpty(),
    fileType = fileType.orEmpty(),
    required = required,
    completed = completed
)

internal fun LessonDetailDto.toDetail(): LessonDetail = LessonDetail(
    id = id.toString(),
    title = title.orEmpty(),
    // 托管视频返回相对流地址（/api/v1/videos/{id}/stream），此处拼成完整播放地址
    videoUrl = resolvePlayableUrl(videoUrl.orEmpty()),
    durationSeconds = durationSeconds,
    description = description.orEmpty(),
    materials = materials.map { it.toMaterial() },
    courseId = courseId.toString(),
    courseTitle = courseTitle.orEmpty(),
    chapterTitle = chapterTitle.orEmpty(),
    positionSeconds = positionSeconds,
    watchedSeconds = watchedSeconds,
    completed = completed,
    prevLessonId = prevLessonId?.toString(),
    nextLessonId = nextLessonId?.toString(),
    videoId = videoId?.toString(),
    chapterId = chapterId.toString()
)

internal fun ProgressDto.toProgress(): LessonProgress = LessonProgress(
    positionSeconds = positionSeconds,
    watchedSeconds = watchedSeconds,
    durationSeconds = durationSeconds,
    completed = completed
)

/** 把后端返回的相对流地址拼接为完整可播放 URL；外链保持不变。 */
internal fun resolvePlayableUrl(url: String): String {
    if (url.isBlank()) return url
    if (url.startsWith("http://") || url.startsWith("https://")) return url
    return com.zhixing.smartlearning.data.settings.ServerConfig.apiBaseUrl.trimEnd('/') +
        "/" + url.trimStart('/')
}

internal fun ExamDto.toExamInfo(): ExamInfo = ExamInfo(
    id = id.toString(),
    title = title.orEmpty(),
    courseTitle = courseTitle.orEmpty(),
    durationMinutes = durationMinutes,
    questionCount = questionCount,
    status = when (status) {
        "in_progress" -> ExamStatus.IN_PROGRESS
        "completed" -> ExamStatus.COMPLETED
        else -> ExamStatus.AVAILABLE
    },
    score = score,
    examType = examType ?: "practice",
    attemptsUsed = attemptsUsed,
    maxAttempts = maxAttempts
)

internal fun com.zhixing.smartlearning.data.remote.ExamDetailDto.toExamDetail(): ExamDetail =
    ExamDetail(
        id = id.toString(),
        title = title.orEmpty(),
        courseTitle = courseTitle.orEmpty(),
        description = description,
        durationMinutes = durationMinutes,
        questionCount = questionCount,
        totalScore = totalScore,
        passScore = passScore,
        maxAttempts = maxAttempts,
        attemptsUsed = attemptsUsed,
        examType = examType ?: "practice",
        resultReleased = resultReleased
    )

internal fun QuestionDto.toQuestion(savedAnswer: String): ExamQuestion = ExamQuestion(
    id = id.toString(),
    stem = stem.orEmpty(),
    options = options.map { it.content.orEmpty() },
    type = ExamQuestionType.fromWireValue(questionType),
    optionKeys = options.map { it.key.orEmpty() },
    score = score,
    savedAnswer = savedAnswer
)

internal fun AttemptStartDto.toAttempt(): ExamAttempt = ExamAttempt(
    attemptId = attemptId.toString(),
    examId = examId.toString(),
    examTitle = examTitle.orEmpty(),
    durationMinutes = durationMinutes,
    deadlineAt = deadlineAt,
    serverTime = serverTime,
    questions = questions.map { it.toQuestion(savedAnswers[it.id.toString()].orEmpty()) }
)

internal fun SubmitResultDto.toSubmitResult(): ExamSubmitResult = ExamSubmitResult(
    attemptId = attemptId.toString(),
    status = status.orEmpty(),
    objectiveScore = objectiveScore,
    totalScore = totalScore,
    graded = graded,
    submittedAt = submittedAt
)

internal fun ResultQuestionDto.toResultQuestion(): ExamResultQuestion = ExamResultQuestion(
    questionId = questionId.toString(),
    questionType = questionType ?: "single",
    stem = stem.orEmpty(),
    score = score,
    myAnswer = myAnswer,
    correctAnswer = correctAnswer,
    correct = correct,
    analysis = analysis,
    myScore = myScore,
    graded = graded
)

internal fun AttemptResultDto.toResult(): ExamResult = ExamResult(
    attemptId = attemptId.toString(),
    examTitle = examTitle.orEmpty(),
    courseTitle = courseTitle.orEmpty(),
    totalScore = totalScore,
    passScore = passScore,
    score = score,
    objectiveScore = objectiveScore,
    subjectiveScore = subjectiveScore,
    graded = graded,
    resultReleased = resultReleased,
    questions = questions.map { it.toResultQuestion() }
)

internal fun ScoreRecordDto.toScoreRecord(): ScoreRecord = ScoreRecord(
    id = attemptId.toString(),
    examTitle = examTitle.orEmpty(),
    courseTitle = courseTitle.orEmpty(),
    score = score,
    totalScore = totalScore,
    submittedAt = submittedAt.orEmpty(),
    durationMinutes = durationMinutes
)

internal fun WrongQuestionDto.toWrongQuestion(): WrongQuestion = WrongQuestion(
    id = questionId.toString(),
    courseTitle = courseTitle.orEmpty(),
    knowledgeTag = knowledgeTag.orEmpty(),
    stem = stem.orEmpty(),
    myAnswer = myAnswer.orEmpty(),
    correctAnswer = correctAnswer.orEmpty(),
    analysis = analysis.orEmpty()
)

internal fun AnnouncementDto.toAnnouncement(): Announcement = Announcement(
    id = id.toString(),
    title = title.orEmpty(),
    publishedAt = publishedAt.orEmpty(),
    content = content.orEmpty()
)

internal fun TodoDto.toTodo(): StudyTodo = StudyTodo(
    id = id.toString(),
    title = title.orEmpty(),
    type = when (type?.uppercase()) {
        "EXAM" -> TodoType.EXAM
        "ASSIGNMENT" -> TodoType.ASSIGNMENT
        else -> TodoType.VIDEO
    },
    courseTitle = courseTitle.orEmpty(),
    deadlineText = deadlineText.orEmpty(),
    deadlineAtMillis = deadlineAtMillis,
    urgent = urgent,
    description = description.orEmpty(),
    courseId = courseId?.toString(),
    lessonId = lessonId?.toString()
)

internal fun HomeDto.toHomeData(): StudentHomeData = StudentHomeData(
    unreadCount = unreadCount,
    stats = StudyStats(
        todayStudyMinutes = stats?.todayStudyMinutes ?: 0,
        pendingTaskCount = stats?.pendingTaskCount ?: 0,
        courseCount = stats?.courseCount ?: 0
    ),
    continueLearning = continueLearning?.let {
        ContinueLearningItem(
            courseId = it.courseId.toString(),
            courseTitle = it.courseTitle.orEmpty(),
            chapterTitle = it.chapterTitle.orEmpty(),
            lessonId = it.lessonId.toString(),
            lessonTitle = it.lessonTitle.orEmpty(),
            progress = it.progress.toFloat().coerceIn(0f, 1f),
            lastPositionSeconds = it.lastPositionSeconds
        )
    },
    todos = todos.map { it.toTodo() },
    announcements = announcements.map { it.toAnnouncement() },
    recommendations = recommendations.map { it.toCourse() }
)

internal fun String?.toAnalyticsPeriod(): AnalyticsPeriod =
    when (this?.uppercase()) {
        "TODAY" -> AnalyticsPeriod.TODAY
        "MONTH" -> AnalyticsPeriod.MONTH
        "ALL" -> AnalyticsPeriod.ALL
        else -> AnalyticsPeriod.WEEK
    }

internal fun PeriodSummaryDto.toPeriodSummary(): PeriodSummary = PeriodSummary(
    period = period.toAnalyticsPeriod(),
    studyMinutes = studyMinutes,
    activeDays = activeDays,
    tasksCompleted = tasksCompleted,
    tasksTotal = tasksTotal,
    attendancePresent = attendancePresent,
    attendanceTotal = attendanceTotal,
    averageScore = averageScore,
    dailyDurations = dailyDurations.map {
        DailyDurationPoint(it.label.orEmpty(), it.minutes)
    },
    courseProgress = courseProgress.map { it.toCourseProgress() },
    wrongCount = wrongCount,
    hasEnoughData = hasEnoughData
)

private fun CourseProgressDto.toCourseProgress(): CourseProgressItem = CourseProgressItem(
    courseId = courseId.toString(),
    courseTitle = courseTitle.orEmpty(),
    progressPercent = progressPercent,
    lastStudiedText = lastStudiedText.orEmpty()
)

internal fun FootprintDto.toFootprint(): FootprintData = FootprintData(
    totalMinutes = totalMinutes,
    activeDays = activeDays,
    dayCells = dayCells.map {
        FootprintDay(
            dateKey = it.dateKey.orEmpty(),
            dateLabel = it.dateLabel.orEmpty(),
            recordCount = it.recordCount,
            totalMinutes = it.totalMinutes
        )
    },
    monthCells = monthCells.map {
        FootprintMonth(
            monthKey = it.monthKey.orEmpty(),
            label = it.label.orEmpty(),
            recordCount = it.recordCount,
            totalMinutes = it.totalMinutes
        )
    },
    dailyBars = dailyBars.map {
        FootprintBarPoint(
            label = it.label.orEmpty(),
            rangeLabel = it.rangeLabel.orEmpty(),
            minutes = it.minutes,
            dateKeys = it.dateKeys
        )
    },
    weeklyBars = weeklyBars.map {
        FootprintBarPoint(
            label = it.label.orEmpty(),
            rangeLabel = it.rangeLabel.orEmpty(),
            minutes = it.minutes,
            dateKeys = it.dateKeys
        )
    },
    courseShares = courseShares.map {
        CourseDurationShare(
            courseId = it.courseId.toString(),
            courseTitle = it.courseTitle.orEmpty(),
            minutes = it.minutes
        )
    },
    sessions = sessions.map {
        StudySessionRecord(
            id = it.id.toString(),
            dateKey = it.dateKey.orEmpty(),
            dateLabel = it.dateLabel.orEmpty(),
            courseId = it.courseId.toString(),
            courseTitle = it.courseTitle.orEmpty(),
            lessonId = it.lessonId.toString(),
            lessonTitle = it.lessonTitle.orEmpty(),
            durationMinutes = it.durationMinutes,
            timeRange = it.timeRange.orEmpty()
        )
    },
    courseOptions = courseOptions.map { it.id.toString() to it.title.orEmpty() }
)

internal fun CourseAnalyticsDto.toCourseAnalytics(): CourseAnalyticsData = CourseAnalyticsData(
    courseId = courseId.toString(),
    courseTitle = courseTitle.orEmpty(),
    teacher = teacher.orEmpty(),
    period = period.toAnalyticsPeriod(),
    overallProgressPercent = overallProgressPercent,
    chapters = chapters.map {
        ChapterProgress(
            chapterId = it.chapterId.toString(),
            title = it.title.orEmpty(),
            completedLessons = it.completedLessons,
            totalLessons = it.totalLessons,
            firstLessonId = it.firstLessonId.toString()
        )
    },
    tasks = tasks.map { it.toTaskItem() },
    studyMinutes = studyMinutes,
    attendanceRatePercent = attendanceRatePercent,
    scoreTrend = scoreTrend.map { ScoreTrendPoint(it.label.orEmpty(), it.score) },
    unfinishedLessons = unfinishedLessons.map {
        UnfinishedLesson(
            lessonId = it.lessonId.toString(),
            chapterTitle = it.chapterTitle.orEmpty(),
            lessonTitle = it.lessonTitle.orEmpty(),
            progressPercent = it.progressPercent
        )
    },
    knowledgeMastery = knowledgeMastery.map {
        KnowledgeMastery(
            tag = it.tag.orEmpty(),
            accuracyPercent = it.accuracyPercent,
            wrongCount = it.wrongCount
        )
    }
)

private fun TaskItemDto.toTaskItem(): CourseTaskItem = CourseTaskItem(
    id = id.toString(),
    title = title.orEmpty(),
    status = when (status?.uppercase()) {
        "COMPLETED" -> CourseTaskStatus.COMPLETED
        "IN_PROGRESS" -> CourseTaskStatus.IN_PROGRESS
        else -> CourseTaskStatus.NOT_STARTED
    },
    deadlineText = deadlineText.orEmpty()
)

internal fun AuthorDto?.toUserSummary(): UserSummary = UserSummary(
    id = this?.id?.toString().orEmpty(),
    name = this?.name.orEmpty(),
    avatarUrl = this?.avatarUrl
)

internal fun DiscussionDto.toDiscussion(): Discussion = Discussion(
    id = id.toString(),
    courseId = courseId.toString(),
    author = author.toUserSummary(),
    createdAt = createdAt.orEmpty(),
    content = content.orEmpty(),
    replyCount = replyCount,
    likeCount = likeCount,
    category = category ?: "讨论"
)

internal fun ReplyDto.toReply(): Reply = Reply(
    id = id.toString(),
    discussionId = discussionId.toString(),
    author = author.toUserSummary(),
    createdAt = createdAt.orEmpty(),
    content = content.orEmpty(),
    likeCount = likeCount
)

internal fun LiveSessionDto.toLiveSession(): LiveSession = LiveSession(
    id = id.toString(),
    title = title.orEmpty(),
    courseTitle = courseTitle.orEmpty(),
    teacher = teacher.orEmpty(),
    startTime = startTime.orEmpty(),
    status = when (status) {
        "live" -> LiveStatus.LIVE
        "ended" -> LiveStatus.ENDED
        else -> LiveStatus.UPCOMING
    },
    courseId = courseId.toString(),
    streamUrl = streamUrl
)

internal fun ProfileDto.toStudentProfile(): StudentProfile = StudentProfile(
    nickname = nickname.orEmpty(),
    realName = realName.orEmpty(),
    school = school.orEmpty(),
    major = major.orEmpty(),
    studentNumber = studentNumber.orEmpty(),
    email = email.orEmpty(),
    roleLabel = roleLabel.orEmpty(),
    avatarUri = avatarUrl
)

internal fun FavoriteDto.toFavorite(): FavoriteItem = FavoriteItem(
    id = id.toString(),
    courseId = courseId.toString(),
    courseTitle = courseTitle.orEmpty(),
    title = title.orEmpty(),
    summary = summary.orEmpty(),
    updatedAt = updatedAt.orEmpty(),
    withdrawn = withdrawn
)

internal fun NoteDto.toNote(): NoteItem = NoteItem(
    id = id.toString(),
    courseId = courseId.toString(),
    courseTitle = courseTitle.orEmpty(),
    lessonId = lessonId?.toString(),
    lessonTitle = lessonTitle,
    content = content.orEmpty(),
    updatedAt = updatedAt.orEmpty(),
    withdrawn = withdrawn
)

internal fun PostDto.toPost(): PostItem = PostItem(
    id = id.toString(),
    courseId = courseId.toString(),
    courseTitle = courseTitle.orEmpty(),
    title = title.orEmpty(),
    summary = summary.orEmpty(),
    content = content.orEmpty(),
    updatedAt = updatedAt.orEmpty(),
    withdrawn = withdrawn
)

internal fun LearningRecordDto.toLearningRecord(): LearningRecord = LearningRecord(
    id = id.toString(),
    courseTitle = courseTitle.orEmpty(),
    lessonTitle = lessonTitle.orEmpty(),
    studiedAt = studiedAt.orEmpty()
)

