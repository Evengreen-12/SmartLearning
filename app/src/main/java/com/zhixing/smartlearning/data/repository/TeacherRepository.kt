package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.model.QuestionType
import com.zhixing.smartlearning.data.model.CourseLevel
import com.zhixing.smartlearning.data.model.TeacherChapter
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.model.TeacherCourseStatus
import com.zhixing.smartlearning.data.model.TeacherDashboard
import com.zhixing.smartlearning.data.model.TeacherSchedule
import com.zhixing.smartlearning.data.model.TeacherDiscussion
import com.zhixing.smartlearning.data.model.TeacherDiscussionReply
import com.zhixing.smartlearning.data.model.TeacherDiscussionStatus
import com.zhixing.smartlearning.data.model.TeacherExam
import com.zhixing.smartlearning.data.model.TeacherExamAttempt
import com.zhixing.smartlearning.data.model.TeacherExamStatus
import com.zhixing.smartlearning.data.model.TeacherLesson
import com.zhixing.smartlearning.data.model.TeacherMaterial
import com.zhixing.smartlearning.data.model.TeacherProfile
import com.zhixing.smartlearning.data.model.TeacherQuestion
import com.zhixing.smartlearning.data.model.TeacherStudent
import com.zhixing.smartlearning.data.remote.TeacherCourseDto
import com.zhixing.smartlearning.data.remote.TeacherDiscussionDto
import com.zhixing.smartlearning.data.remote.TeacherExamQuestionRequest
import com.zhixing.smartlearning.data.remote.TeacherExamRequest
import com.zhixing.smartlearning.data.remote.TeacherGradeItem
import com.zhixing.smartlearning.data.remote.TeacherGradeRequest
import com.zhixing.smartlearning.data.remote.TeacherQuestionOptionDto
import com.zhixing.smartlearning.data.remote.TeacherQuestionOptionRequest
import com.zhixing.smartlearning.data.remote.TeacherQuestionRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId
import com.zhixing.smartlearning.data.remote.CreateReplyRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 教师端真实数据源：工作台、题库、考试、学情、讨论、资料。
 * 所有数据来自 Tomcat 后端 `/api/v1/teacher/...`，权限与课程归属由后端校验。
 */
object TeacherRepository {

    private val teacherApi get() = StudentServiceLocator.teacherApi
    private val studentApi get() = StudentServiceLocator.api

    private val _profile = MutableStateFlow<TeacherProfile?>(null)
    val profileFlow: StateFlow<TeacherProfile?> = _profile.asStateFlow()

    // ---------------- 教师资料 ----------------

    suspend fun loadProfile(forRefresh: Boolean = false): TeacherProfile {
        _profile.value?.let { if (!forRefresh) return it }
        val session = AuthServiceLocator.sessionManager.currentSession()
        val user = session?.user
        val name = user?.displayName?.takeIf { it.isNotBlank() } ?: user?.username ?: "教师"
        val profile = TeacherProfile(
            name = name,
            username = user?.username.orEmpty(),
            email = user?.email.orEmpty()
        )
        _profile.value = profile
        return profile
    }

    suspend fun updateProfile(name: String, email: String, avatarUri: String?): TeacherProfile {
        val current = _profile.value ?: loadProfile()
        val updated = current.copy(name = name.trim(), email = email.trim(), avatarUri = avatarUri)
        _profile.value = updated
        return updated
    }

    // ---------------- 工作台 ----------------

    suspend fun getDashboard(): TeacherDashboard {
        val dto = apiCall { teacherApi.dashboard() }
        return TeacherDashboard(
            teacherName = dto.teacherName?.takeIf { it.isNotBlank() } ?: "教师",
            courseCount = dto.courseCount,
            studentCount = dto.studentCount,
            examCount = dto.examCount,
            liveCount = dto.liveCount,
            recentCourses = dto.recentCourses.map { it.toTeacherCourse() },
            pendingDiscussions = dto.pendingDiscussions.map { it.toDiscussion() },
            pendingGrading = dto.pendingGrading,
            activeExamCount = dto.activeExamCount,
            upcomingLiveCount = dto.upcomingLiveCount,
            weeklyLearningCount = dto.weeklyLearningCount,
            schedules = dto.schedules.map {
                TeacherSchedule(
                    kind = it.kind,
                    id = it.id.toString(),
                    title = it.title,
                    courseTitle = it.courseTitle,
                    timeText = it.timeText,
                    status = it.status
                )
            }
        )
    }

    // ---------------- 题库 ----------------

    suspend fun getQuestions(): List<TeacherQuestion> {
        val courses = runCatching { getCourses() }.getOrDefault(emptyList()).associateBy { it.id }
        return apiCall { teacherApi.questions() }.items.map { dto ->
            val type = toQuestionType(dto.questionType)
            TeacherQuestion(
                id = dto.id.toString(),
                courseId = dto.courseId.toString(),
                courseTitle = dto.courseTitle ?: courses[dto.courseId.toString()]?.title.orEmpty(),
                type = type,
                stem = dto.stem.orEmpty(),
                options = dto.options.toDisplayOptions(type, dto.answerKey),
                answerKey = dto.answerKey.orEmpty(),
                explanation = dto.explanation.orEmpty(),
                knowledgeTag = dto.knowledgeTag.orEmpty(),
                enabled = dto.enabled
            )
        }
    }

    suspend fun saveQuestion(question: TeacherQuestion): TeacherQuestion {
        val body = TeacherQuestionRequest(
            courseId = question.courseId.toRemoteId(),
            questionType = toRemoteType(question.type),
            stem = question.stem,
            analysis = question.explanation,
            knowledgeTag = question.knowledgeTag,
            score = question.score,
            options = toOptionRequests(question),
            answerKey = question.answerKey
        )
        return if (question.id.isBlank()) {
            val id = apiCall { teacherApi.createQuestion(body) }.id
            question.copy(id = id.toString())
        } else {
            apiCall { teacherApi.updateQuestion(question.id.toRemoteId(), body) }
            question
        }
    }

    suspend fun deleteQuestion(questionId: String) {
        apiCall { teacherApi.deleteQuestion(questionId.toRemoteId()) }
    }

    suspend fun toggleQuestionEnabled(questionId: String) {
        val current = getQuestions().firstOrNull { it.id == questionId } ?: return
        apiCall { teacherApi.setQuestionEnabled(questionId.toRemoteId(), !current.enabled) }
    }

    // ---------------- 考试 ----------------

    suspend fun getExams(): List<TeacherExam> =
        apiCall { teacherApi.exams() }.items.map { dto ->
            TeacherExam(
                id = dto.id.toString(),
                title = dto.title.orEmpty(),
                courseId = dto.courseId.toString(),
                courseTitle = dto.courseTitle.orEmpty(),
                durationMinutes = dto.durationMinutes,
                totalScore = dto.totalScore,
                questionIds = dto.questionIds,
                status = if (dto.status == "published") TeacherExamStatus.PUBLISHED
                else TeacherExamStatus.DRAFT,
                resultReleased = dto.resultReleased,
                attempts = dto.attempts.map {
                    TeacherExamAttempt(
                        id = it.id.toString(),
                        studentName = it.studentName ?: "学生",
                        score = it.score ?: 0,
                        totalScore = dto.totalScore,
                        submittedAt = formatSubmittedAt(it.submittedAt),
                        durationMinutes = it.durationMinutes,
                        objectiveScore = it.objectiveScore ?: 0,
                        graded = it.graded
                    )
                }.toMutableList()
            )
        }

    suspend fun createExam(
        title: String,
        courseId: String,
        durationMinutes: Int,
        totalScore: Int,
        questionIds: List<String>,
        publishNow: Boolean
    ): TeacherExam {
        val questions = questionIds.map { id ->
            TeacherExamQuestionRequest(id.toRemoteId(), perQuestionScore(totalScore, questionIds.size))
        }
        val id = apiCall {
            teacherApi.createExam(
                TeacherExamRequest(
                    courseId = courseId.toRemoteId(),
                    title = title,
                    durationMinutes = durationMinutes,
                    totalScore = totalScore,
                    questions = questions
                )
            )
        }.id
        if (publishNow) {
            apiCall { teacherApi.publishExam(id) }
        }
        return getExams().first { it.id == id.toString() }
    }

    suspend fun publishExam(examId: String): Boolean {
        val exam = apiCall { teacherApi.exam(examId.toRemoteId()) }
        if (exam.questionIds.isEmpty()) return false
        apiCall { teacherApi.publishExam(examId.toRemoteId()) }
        return true
    }

    suspend fun unpublishExam(examId: String) {
        apiCall { teacherApi.unpublishExam(examId.toRemoteId()) }
    }

    /** 教师端批阅：拉取答卷（含主观题答案与客观题判定）。 */
    suspend fun getAttemptForGrading(attemptId: String) =
        apiCall { teacherApi.attemptForGrading(attemptId.toRemoteId()) }

    /** 保存主观题得分（按题目 ID 提交，后端映射到答卷记录），可选同时发布成绩。 */
    suspend fun gradeAttempt(
        attemptId: String,
        scores: List<Pair<String, Int>>,
        releaseResult: Boolean
    ) {
        apiCall {
            teacherApi.gradeAttempt(
                attemptId.toRemoteId(),
                TeacherGradeRequest(
                    answers = scores.map { TeacherGradeItem(it.first.toRemoteId(), it.second) },
                    releaseResult = releaseResult
                )
            )
        }
    }

    suspend fun releaseExamResult(examId: String) {
        apiCall { teacherApi.releaseExamResult(examId.toRemoteId()) }
    }

    // ---------------- 学生学习情况 ----------------

    suspend fun getStudents(courseId: String? = null): List<TeacherStudent> =
        apiCall { teacherApi.students(courseId?.toRemoteId()) }.items.map { dto ->
            TeacherStudent(
                id = dto.id.toString(),
                name = dto.name ?: dto.username.orEmpty(),
                username = dto.username.orEmpty(),
                courseId = dto.courseId.toString(),
                courseTitle = dto.courseTitle.orEmpty(),
                progressPercent = dto.progressPercent,
                lastStudyText = dto.lastStudyText.orEmpty(),
                averageScore = dto.averageScore,
                examCount = dto.examCount,
                completedLessons = dto.completedLessons,
                totalLessons = dto.totalLessons
            )
        }

    // ---------------- 讨论管理 ----------------

    suspend fun getDiscussions(): List<TeacherDiscussion> =
        apiCall { teacherApi.discussions() }.items.map { it.toDiscussion() }

    suspend fun getDiscussion(discussionId: String): TeacherDiscussion? =
        getDiscussions().firstOrNull { it.id == discussionId }

    suspend fun replyDiscussion(discussionId: String, content: String): TeacherDiscussion? {
        val discussion = getDiscussion(discussionId) ?: return null
        apiCall {
            studentApi.createReply(
                discussion.courseId.toRemoteId(),
                discussionId.toRemoteId(),
                CreateReplyRequest(content)
            )
        }
        return getDiscussion(discussionId)
    }

    /** 隐藏讨论：服务端以软删除实现，隐藏后学生端不再展示。 */
    suspend fun hideDiscussion(discussionId: String): TeacherDiscussion? {
        deleteDiscussion(discussionId)
        return null
    }

    suspend fun deleteDiscussion(discussionId: String) {
        val discussion = getDiscussion(discussionId) ?: return
        apiCall {
            studentApi.deleteDiscussion(
                discussion.courseId.toRemoteId(),
                discussionId.toRemoteId()
            )
        }
    }

    // ---------------- 课程 / 资料（复用真实课程仓库） ----------------

    suspend fun getCourses(): List<TeacherCourse> = TeacherCourseRepository.getCourses()

    suspend fun getCourse(courseId: String): TeacherCourse =
        TeacherCourseRepository.getCourse(courseId)

    suspend fun deleteMaterial(resourceId: String) {
        apiCall { teacherApi.deleteResource(resourceId.toRemoteId()) }
    }

    private fun perQuestionScore(totalScore: Int, count: Int): Int =
        if (count <= 0) totalScore else (totalScore / count).coerceAtLeast(1)

    // ---------------- 映射辅助 ----------------

    private fun TeacherCourseDto.toTeacherCourse(): TeacherCourse = TeacherCourse(
        id = id.toString(),
        title = title.orEmpty(),
        description = description.orEmpty(),
        category = category?.takeIf { it.isNotBlank() } ?: "未分类",
        level = CourseLevel.labelOf(level),
        status = when (status) {
            "published" -> TeacherCourseStatus.PUBLISHED
            "archived" -> TeacherCourseStatus.UNPUBLISHED
            else -> TeacherCourseStatus.DRAFT
        },
        studentCount = studentCount,
        updatedAt = updatedAt.orEmpty()
    )

    private fun TeacherDiscussionDto.toDiscussion(): TeacherDiscussion {
        val replyList = replies.map {
            TeacherDiscussionReply(
                id = it.id.toString(),
                author = it.author.orEmpty(),
                content = it.content.orEmpty(),
                createdAt = it.createdAt.orEmpty(),
                isTeacher = it.teacher
            )
        }.toMutableList()
        val status = when {
            this.status == "HIDDEN" -> TeacherDiscussionStatus.HIDDEN
            replyList.any { it.isTeacher } -> TeacherDiscussionStatus.REPLIED
            else -> TeacherDiscussionStatus.PENDING
        }
        return TeacherDiscussion(
            id = id.toString(),
            courseId = courseId.toString(),
            courseTitle = courseTitle.orEmpty(),
            author = author.orEmpty(),
            category = category.orEmpty(),
            createdAt = createdAt.orEmpty(),
            content = content.orEmpty(),
            status = status,
            replies = replyList
        )
    }

    private fun toQuestionType(remote: String?): QuestionType = when (remote) {
        "multiple" -> QuestionType.MULTIPLE
        "judge" -> QuestionType.JUDGE
        "blank" -> QuestionType.BLANK
        "short" -> QuestionType.SHORT
        else -> QuestionType.SINGLE
    }

    private fun toRemoteType(type: QuestionType): String = when (type) {
        QuestionType.SINGLE -> "single"
        QuestionType.MULTIPLE -> "multiple"
        QuestionType.JUDGE -> "judge"
        QuestionType.BLANK -> "blank"
        QuestionType.SHORT -> "short"
    }

    /** 服务端提交时间（UTC ISO-8601）→ 本地可读时间，例如「2026-12-21 16:10」。 */
    private fun formatSubmittedAt(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            val parser = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
            parser.timeZone = java.util.TimeZone.getTimeZone("UTC")
            val date = parser.parse(raw) ?: return raw
            val formatter = java.text.SimpleDateFormat(
                "yyyy-MM-dd HH:mm", java.util.Locale.getDefault()
            )
            formatter.timeZone = java.util.TimeZone.getDefault()
            formatter.format(date)
        } catch (e: Exception) {
            raw
        }
    }

    /**
     * 服务端选项 → 展示用选项文本。
     * 判断题无选项时补「正确/错误」；填空/简答的参考答案存于 answerKey，不作为选项展示。
     */
    private fun List<TeacherQuestionOptionDto>.toDisplayOptions(
        type: QuestionType,
        answerKey: String?
    ): List<String> {
        if (type == QuestionType.BLANK || type == QuestionType.SHORT) return emptyList()
        if (isEmpty()) return if (type == QuestionType.JUDGE) listOf("正确", "错误") else emptyList()
        return map { it.content.orEmpty() }
    }

    private fun toOptionRequests(question: TeacherQuestion): List<TeacherQuestionOptionRequest> {
        val keys = question.answerKey
            .split(',', '，')
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
        return when (question.type) {
            QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.JUDGE -> {
                val options = if (question.type == QuestionType.JUDGE && question.options.isEmpty()) {
                    listOf("正确", "错误")
                } else {
                    question.options
                }
                options.mapIndexed { index, text ->
                    val key = ('A' + index).toString()
                    val correct = if (question.type == QuestionType.JUDGE) {
                        keys.contains(key) || keys.contains(text.uppercase())
                    } else {
                        keys.contains(key)
                    }
                    TeacherQuestionOptionRequest(key, text, correct)
                }
            }

            QuestionType.BLANK, QuestionType.SHORT -> emptyList()
        }
    }
}

