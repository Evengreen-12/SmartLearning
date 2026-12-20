package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.model.QuestionType
import com.zhixing.smartlearning.data.model.TeacherChapter
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.model.TeacherCourseStatus
import com.zhixing.smartlearning.data.model.TeacherDashboard
import com.zhixing.smartlearning.data.model.TeacherDiscussion
import com.zhixing.smartlearning.data.model.TeacherDiscussionReply
import com.zhixing.smartlearning.data.model.TeacherDiscussionStatus
import com.zhixing.smartlearning.data.model.TeacherExam
import com.zhixing.smartlearning.data.model.TeacherExamAttempt
import com.zhixing.smartlearning.data.model.TeacherExamStatus
import com.zhixing.smartlearning.data.model.TeacherLesson
import com.zhixing.smartlearning.data.model.TeacherLiveMessage
import com.zhixing.smartlearning.data.model.TeacherLiveSession
import com.zhixing.smartlearning.data.model.TeacherLiveStatus
import com.zhixing.smartlearning.data.model.TeacherMaterial
import com.zhixing.smartlearning.data.model.TeacherProfile
import com.zhixing.smartlearning.data.model.TeacherQuestion
import com.zhixing.smartlearning.data.model.TeacherStudent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 教师端数据源（本地假数据）。
 * 真实接入后替换为 /teacher/... 对应接口，权限与资源归属由后端校验。
 */
object MockTeacherRepository {

    private var seq = 100

    private val _profile = MutableStateFlow<TeacherProfile?>(null)
    val profileFlow: StateFlow<TeacherProfile?> = _profile.asStateFlow()

    private val courses = mutableListOf<TeacherCourse>()
    private val questions = mutableListOf<TeacherQuestion>()
    private val exams = mutableListOf<TeacherExam>()
    private val students = mutableListOf<TeacherStudent>()
    private val discussions = mutableListOf<TeacherDiscussion>()
    private val liveSessions = mutableListOf<TeacherLiveSession>()

    init {
        seed()
    }

    private fun seed() {
        val c2001 = TeacherCourse(
            id = "course-2001",
            title = "Android 应用开发实战",
            description = "从零掌握 Android 应用开发流程与 Jetpack Compose 实战。",
            category = "编程开发",
            level = "中级",
            status = TeacherCourseStatus.PUBLISHED,
            studentCount = 28,
            updatedAt = "今天 10:20",
            chapters = mutableListOf(
                TeacherChapter(
                    id = "c2001-ch1",
                    title = "第一章 Android 基础",
                    lessons = mutableListOf(
                        TeacherLesson(
                            id = "c2001-l1",
                            title = "1.1 开发环境搭建",
                            durationMinutes = 25,
                            materials = mutableListOf(
                                TeacherMaterial("m1", "第一章课件.pdf", "PDF", "2.4 MB", "https://example.com/m1.pdf"),
                                TeacherMaterial("m2", "示例代码.zip", "ZIP", "1.2 MB", "https://example.com/m2.zip")
                            )
                        ),
                        TeacherLesson(
                            id = "c2001-l2",
                            title = "1.2 Activity 生命周期",
                            durationMinutes = 35,
                            materials = mutableListOf(
                                TeacherMaterial("m3", "课程视频讲解.mp4", "MP4", "86 MB", "https://example.com/m3.mp4")
                            )
                        )
                    )
                ),
                TeacherChapter(
                    id = "c2001-ch2",
                    title = "第二章 Compose 布局",
                    lessons = mutableListOf(
                        TeacherLesson("c2001-l3", "2.1 基础布局", 30),
                        TeacherLesson("c2001-l4", "2.2 列表与状态", 40)
                    )
                )
            )
        )
        val c2002 = TeacherCourse(
            id = "course-2002",
            title = "Kotlin 协程进阶",
            description = "深入理解 suspend、结构化并发与 Flow 数据流。",
            category = "编程开发",
            level = "进阶",
            status = TeacherCourseStatus.PUBLISHED,
            studentCount = 19,
            updatedAt = "昨天 16:40",
            chapters = mutableListOf(
                TeacherChapter(
                    id = "c2002-ch1",
                    title = "第一章 协程基础",
                    lessons = mutableListOf(
                        TeacherLesson("c2002-l1", "1.1 suspend 入门", 22),
                        TeacherLesson("c2002-l2", "1.2 结构化并发", 28)
                    )
                ),
                TeacherChapter(
                    id = "c2002-ch2",
                    title = "第二章 Flow 实战",
                    lessons = mutableListOf(
                        TeacherLesson("c2002-l3", "2.1 Flow 基础", 26)
                    )
                )
            )
        )
        val c2003 = TeacherCourse(
            id = "course-2003",
            title = "移动 UI 设计基础",
            description = "学习移动端界面设计原则、配色与版式规范。",
            category = "设计",
            level = "入门",
            status = TeacherCourseStatus.DRAFT,
            studentCount = 0,
            updatedAt = "3 天前",
            chapters = mutableListOf(
                TeacherChapter(
                    id = "c2003-ch1",
                    title = "第一章 设计原则",
                    lessons = mutableListOf(TeacherLesson("c2003-l1", "1.1 配色与版式", 20))
                )
            )
        )
        val c2004 = TeacherCourse(
            id = "course-2004",
            title = "Android 性能优化",
            description = "定位卡顿与内存问题，掌握启动优化与渲染优化方法。",
            category = "编程开发",
            level = "进阶",
            status = TeacherCourseStatus.UNPUBLISHED,
            studentCount = 12,
            updatedAt = "上周",
            chapters = mutableListOf(
                TeacherChapter(
                    id = "c2004-ch1",
                    title = "第一章 性能分析",
                    lessons = mutableListOf(TeacherLesson("c2004-l1", "1.1 启动优化", 32))
                )
            )
        )
        courses.addAll(listOf(c2001, c2002, c2003, c2004))

        questions.addAll(
            listOf(
                TeacherQuestion(
                    id = "q-1",
                    courseId = c2001.id,
                    courseTitle = c2001.title,
                    type = QuestionType.SINGLE,
                    stem = "Android 中 Activity 生命周期最先执行的回调方法是？",
                    options = listOf("onCreate", "onStart", "onResume", "onDestroy"),
                    answerKey = "A",
                    explanation = "onCreate 是 Activity 生命周期的第一个回调方法。",
                    knowledgeTag = "Activity 生命周期"
                ),
                TeacherQuestion(
                    id = "q-2",
                    courseId = c2001.id,
                    courseTitle = c2001.title,
                    type = QuestionType.SINGLE,
                    stem = "Jetpack Compose 中用于创建可观察可变状态的函数是？",
                    options = listOf("mutableStateOf", "stateFlowOf", "liveDataOf", "rememberOnly"),
                    answerKey = "A",
                    explanation = "mutableStateOf 创建可观察状态，通常配合 remember 使用。",
                    knowledgeTag = "Compose 状态"
                ),
                TeacherQuestion(
                    id = "q-3",
                    courseId = c2001.id,
                    courseTitle = c2001.title,
                    type = QuestionType.MULTIPLE,
                    stem = "以下哪些属于 Android 四大组件？",
                    options = listOf("Activity", "Service", "BroadcastReceiver", "ContentProvider"),
                    answerKey = "A,B,C,D",
                    explanation = "Android 四大组件包括 Activity、Service、BroadcastReceiver 与 ContentProvider。",
                    knowledgeTag = "Android 组件"
                ),
                TeacherQuestion(
                    id = "q-4",
                    courseId = c2002.id,
                    courseTitle = c2002.title,
                    type = QuestionType.SINGLE,
                    stem = "Kotlin 中 suspend 关键字的作用是？",
                    options = listOf("标记挂起函数", "声明常量", "创建线程", "定义注解"),
                    answerKey = "A",
                    explanation = "suspend 用于标记挂起函数，可在协程中暂停与恢复。",
                    knowledgeTag = "协程基础"
                ),
                TeacherQuestion(
                    id = "q-5",
                    courseId = c2003.id,
                    courseTitle = c2003.title,
                    type = QuestionType.JUDGE,
                    stem = "界面配色应遵循 60-30-10 原则。",
                    options = listOf("正确", "错误"),
                    answerKey = "正确",
                    explanation = "60% 主色、30% 辅助色、10% 强调色是常用配色比例。",
                    knowledgeTag = "配色原则"
                )
            )
        )

        exams.addAll(
            listOf(
                TeacherExam(
                    id = "exam-2001",
                    title = "Android 基础测试",
                    courseId = c2001.id,
                    courseTitle = c2001.title,
                    durationMinutes = 30,
                    totalScore = 100,
                    questionIds = listOf("q-1", "q-2", "q-3"),
                    status = TeacherExamStatus.PUBLISHED,
                    attempts = mutableListOf(
                        TeacherExamAttempt("att-1", "李同学", 86, 100, "12 月 12 日 10:20", 24),
                        TeacherExamAttempt("att-2", "王同学", 92, 100, "12 月 12 日 09:45", 28),
                        TeacherExamAttempt("att-3", "张同学", 78, 100, "12 月 11 日 16:10", 30)
                    )
                ),
                TeacherExam(
                    id = "exam-2002",
                    title = "Kotlin 协程小测",
                    courseId = c2002.id,
                    courseTitle = c2002.title,
                    durationMinutes = 20,
                    totalScore = 100,
                    questionIds = listOf("q-4"),
                    status = TeacherExamStatus.DRAFT
                )
            )
        )

        students.addAll(
            listOf(
                TeacherStudent("stu-1", "李同学", "student_li", c2001.id, c2001.title, 82, "今天 09:20", 86, 2, 4, 6),
                TeacherStudent("stu-2", "王同学", "student_wang", c2001.id, c2001.title, 65, "昨天 20:15", 92, 2, 3, 6),
                TeacherStudent("stu-3", "张同学", "student_zhang", c2001.id, c2001.title, 45, "2 天前", 78, 2, 2, 6),
                TeacherStudent("stu-4", "赵同学", "student_zhao", c2001.id, c2001.title, 28, "3 天前", 74, 1, 1, 6),
                TeacherStudent("stu-5", "陈同学", "student_chen", c2002.id, c2002.title, 70, "今天 11:05", 88, 1, 2, 4),
                TeacherStudent("stu-6", "刘同学", "student_liu", c2002.id, c2002.title, 35, "4 天前", 80, 1, 1, 4)
            )
        )

        discussions.addAll(
            listOf(
                TeacherDiscussion(
                    id = "td-1",
                    courseId = c2001.id,
                    courseTitle = c2001.title,
                    author = "李同学",
                    category = "提问",
                    createdAt = "2 小时前",
                    content = "Activity 生命周期中 onStart 和 onResume 有什么区别？",
                    status = TeacherDiscussionStatus.PENDING
                ),
                TeacherDiscussion(
                    id = "td-2",
                    courseId = c2001.id,
                    courseTitle = c2001.title,
                    author = "王同学",
                    category = "讨论",
                    createdAt = "5 小时前",
                    content = "Compose 的 remember 和 rememberSaveable 应该怎么选择？",
                    status = TeacherDiscussionStatus.PENDING
                ),
                TeacherDiscussion(
                    id = "td-3",
                    courseId = c2002.id,
                    courseTitle = c2002.title,
                    author = "陈同学",
                    category = "提问",
                    createdAt = "昨天",
                    content = "结构化并发中 supervisorScope 的使用场景是什么？",
                    status = TeacherDiscussionStatus.REPLIED,
                    replies = mutableListOf(
                        TeacherDiscussionReply("tr-1", "陈同学", "同问，希望老师解答", "昨天 14:20"),
                        TeacherDiscussionReply("tr-2", "演示教师", "supervisorScope 中单个子协程失败不会取消其他子协程，适合并行任务互不影响的场景。", "昨天 15:00", isTeacher = true)
                    )
                ),
                TeacherDiscussion(
                    id = "td-4",
                    courseId = c2001.id,
                    courseTitle = c2001.title,
                    author = "张同学",
                    category = "分享",
                    createdAt = "2 天前",
                    content = "整理了一份 Compose 常用组件速查表，欢迎大家补充。",
                    status = TeacherDiscussionStatus.REPLIED,
                    replies = mutableListOf(
                        TeacherDiscussionReply("tr-3", "演示教师", "整理得很清晰，感谢分享！", "2 天前", isTeacher = true)
                    )
                )
            )
        )

        liveSessions.addAll(
            listOf(
                TeacherLiveSession(
                    id = "live-2001",
                    title = "Android 应用开发实战直播答疑",
                    courseId = c2001.id,
                    courseTitle = c2001.title,
                    startTime = "今天 20:00",
                    status = TeacherLiveStatus.UPCOMING,
                    pushUrl = "rtmp://live.example.com/app/push-2001?key=teacher-only-key",
                    playbackUrl = "https://live.example.com/play/2001.m3u8"
                ),
                TeacherLiveSession(
                    id = "live-2002",
                    title = "Kotlin 协程实战直播",
                    courseId = c2002.id,
                    courseTitle = c2002.title,
                    startTime = "今天 19:00",
                    status = TeacherLiveStatus.LIVE,
                    pushUrl = "rtmp://live.example.com/app/push-2002?key=teacher-only-key",
                    playbackUrl = "https://live.example.com/play/2002.m3u8",
                    messages = mutableListOf(
                        TeacherLiveMessage("lm-1", "陈同学", "老师，Flow 的 collect 和 collectLatest 有什么区别？", "19:12"),
                        TeacherLiveMessage("lm-2", "演示教师", "collectLatest 会在新值到来时取消上一个收集任务，适合搜索联想等场景。", "19:14", isTeacher = true)
                    )
                ),
                TeacherLiveSession(
                    id = "live-2003",
                    title = "移动 UI 设计案例分享",
                    courseId = c2003.id,
                    courseTitle = c2003.title,
                    startTime = "昨天 19:30",
                    status = TeacherLiveStatus.ENDED,
                    pushUrl = "rtmp://live.example.com/app/push-2003?key=teacher-only-key",
                    playbackUrl = "https://live.example.com/play/2003.m3u8",
                    messages = mutableListOf(
                        TeacherLiveMessage("lm-3", "赵同学", "案例讲解很实用，谢谢老师！", "20:05")
                    )
                )
            )
        )
    }

    private fun nextId(prefix: String): String = "$prefix-${seq++}"

    // ---------------- 教师资料 ----------------

    suspend fun loadProfile(forRefresh: Boolean = false): TeacherProfile {
        delay(300)
        _profile.value?.let { return it }
        val user = AuthServiceLocator.sessionManager.currentSession()?.user
        val name = user?.displayName?.takeIf { it.isNotBlank() } ?: user?.username ?: "教师"
        val profile = TeacherProfile(
            name = name,
            username = user?.username ?: "teacher",
            email = user?.email?.takeIf { it.isNotBlank() } ?: "teacher@example.com"
        )
        _profile.value = profile
        return profile
    }

    suspend fun updateProfile(name: String, email: String, avatarUri: String?): TeacherProfile {
        delay(400)
        val current = _profile.value ?: loadProfile()
        val updated = current.copy(
            name = name.trim(),
            email = email.trim(),
            avatarUri = avatarUri
        )
        _profile.value = updated
        return updated
    }

    // ---------------- 工作台 ----------------

    suspend fun getDashboard(): TeacherDashboard {
        delay(400)
        val profile = loadProfile()
        return TeacherDashboard(
            teacherName = profile.name,
            courseCount = courses.size,
            studentCount = students.map { it.id }.distinct().size,
            examCount = exams.size,
            liveCount = liveSessions.size,
            recentCourses = courses.take(3).toList(),
            pendingDiscussions = discussions.filter { it.status == TeacherDiscussionStatus.PENDING }.toList()
        )
    }

    // ---------------- 课程管理 ----------------

    suspend fun getCourses(): List<TeacherCourse> {
        delay(300)
        return courses.toList()
    }

    suspend fun getCourse(courseId: String): TeacherCourse? {
        delay(200)
        return courses.firstOrNull { it.id == courseId }
    }

    suspend fun createCourse(
        title: String,
        description: String,
        category: String,
        level: String,
        publishNow: Boolean
    ): TeacherCourse {
        delay(350)
        val course = TeacherCourse(
            id = nextId("course"),
            title = title.trim(),
            description = description.trim(),
            category = category,
            level = level,
            status = if (publishNow) TeacherCourseStatus.PUBLISHED else TeacherCourseStatus.DRAFT,
            studentCount = 0,
            updatedAt = "刚刚",
            chapters = mutableListOf(
                TeacherChapter(
                    id = nextId("chapter"),
                    title = "第一章 课程导学",
                    lessons = mutableListOf(
                        TeacherLesson(id = nextId("lesson"), title = "1.1 课程介绍", durationMinutes = 15)
                    )
                )
            )
        )
        courses.add(0, course)
        return course
    }

    suspend fun updateCourse(
        courseId: String,
        title: String,
        description: String,
        category: String,
        level: String
    ): TeacherCourse? {
        delay(300)
        val index = courses.indexOfFirst { it.id == courseId }
        if (index < 0) return null
        val updated = courses[index].copy(
            title = title.trim(),
            description = description.trim(),
            category = category,
            level = level,
            updatedAt = "刚刚"
        )
        courses[index] = updated
        questions.replaceAll { if (it.courseId == courseId) it.copy(courseTitle = updated.title) else it }
        exams.replaceAll { if (it.courseId == courseId) it.copy(courseTitle = updated.title) else it }
        return updated
    }

    suspend fun publishCourse(courseId: String) {
        delay(300)
        val index = courses.indexOfFirst { it.id == courseId }
        if (index >= 0) {
            courses[index] = courses[index].copy(status = TeacherCourseStatus.PUBLISHED, updatedAt = "刚刚")
        }
    }

    suspend fun unpublishCourse(courseId: String) {
        delay(300)
        val index = courses.indexOfFirst { it.id == courseId }
        if (index >= 0) {
            courses[index] = courses[index].copy(status = TeacherCourseStatus.UNPUBLISHED, updatedAt = "刚刚")
        }
    }

    // ---------------- 章节与课时 ----------------

    suspend fun addChapter(courseId: String, title: String) {
        delay(200)
        val course = courses.firstOrNull { it.id == courseId } ?: return
        course.chapters.add(TeacherChapter(id = nextId("chapter"), title = title.trim()))
    }

    suspend fun renameChapter(courseId: String, chapterId: String, title: String) {
        delay(200)
        val course = courses.firstOrNull { it.id == courseId } ?: return
        val index = course.chapters.indexOfFirst { it.id == chapterId }
        if (index >= 0) {
            course.chapters[index] = course.chapters[index].copy(title = title.trim())
        }
    }

    suspend fun deleteChapter(courseId: String, chapterId: String) {
        delay(200)
        courses.firstOrNull { it.id == courseId }?.chapters?.removeAll { it.id == chapterId }
    }

    suspend fun moveChapter(courseId: String, chapterId: String, up: Boolean) {
        delay(150)
        val chapters = courses.firstOrNull { it.id == courseId }?.chapters ?: return
        val index = chapters.indexOfFirst { it.id == chapterId }
        val target = if (up) index - 1 else index + 1
        if (index >= 0 && target in chapters.indices) {
            val item = chapters.removeAt(index)
            chapters.add(target, item)
        }
    }

    suspend fun addLesson(courseId: String, chapterId: String, title: String, durationMinutes: Int) {
        delay(200)
        val chapter = courses.firstOrNull { it.id == courseId }?.chapters?.firstOrNull { it.id == chapterId } ?: return
        chapter.lessons.add(
            TeacherLesson(id = nextId("lesson"), title = title.trim(), durationMinutes = durationMinutes)
        )
    }

    suspend fun updateLesson(courseId: String, chapterId: String, lessonId: String, title: String, durationMinutes: Int) {
        delay(200)
        val chapter = courses.firstOrNull { it.id == courseId }?.chapters?.firstOrNull { it.id == chapterId } ?: return
        val index = chapter.lessons.indexOfFirst { it.id == lessonId }
        if (index >= 0) {
            chapter.lessons[index] = chapter.lessons[index].copy(title = title.trim(), durationMinutes = durationMinutes)
        }
    }

    suspend fun deleteLesson(courseId: String, chapterId: String, lessonId: String) {
        delay(200)
        val chapter = courses.firstOrNull { it.id == courseId }?.chapters?.firstOrNull { it.id == chapterId } ?: return
        chapter.lessons.removeAll { it.id == lessonId }
    }

    suspend fun moveLesson(courseId: String, chapterId: String, lessonId: String, up: Boolean) {
        delay(150)
        val lessons = courses.firstOrNull { it.id == courseId }?.chapters?.firstOrNull { it.id == chapterId }?.lessons ?: return
        val index = lessons.indexOfFirst { it.id == lessonId }
        val target = if (up) index - 1 else index + 1
        if (index >= 0 && target in lessons.indices) {
            val item = lessons.removeAt(index)
            lessons.add(target, item)
        }
    }

    suspend fun getLessonMaterials(courseId: String, chapterId: String, lessonId: String): List<TeacherMaterial> {
        delay(200)
        val chapter = courses.firstOrNull { it.id == courseId }?.chapters?.firstOrNull { it.id == chapterId }
        return chapter?.lessons?.firstOrNull { it.id == lessonId }?.materials?.toList().orEmpty()
    }

    suspend fun addMaterial(
        courseId: String,
        chapterId: String,
        lessonId: String,
        name: String,
        type: String,
        sizeText: String
    ): TeacherMaterial? {
        delay(300)
        val chapter = courses.firstOrNull { it.id == courseId }?.chapters?.firstOrNull { it.id == chapterId } ?: return null
        val lesson = chapter.lessons.firstOrNull { it.id == lessonId } ?: return null
        val material = TeacherMaterial(
            id = nextId("material"),
            name = name,
            type = type,
            sizeText = sizeText,
            url = "https://files.example.com/${nextId("file")}",
            uploadStatus = "已上传"
        )
        lesson.materials.add(material)
        return material
    }

    // ---------------- 题库 ----------------

    suspend fun getQuestions(): List<TeacherQuestion> {
        delay(300)
        return questions.toList()
    }

    suspend fun saveQuestion(question: TeacherQuestion): TeacherQuestion {
        delay(300)
        val index = questions.indexOfFirst { it.id == question.id }
        return if (index >= 0) {
            val saved = question.copy(enabled = questions[index].enabled)
            questions[index] = saved
            saved
        } else {
            val saved = question.copy(id = nextId("q"), enabled = true)
            questions.add(0, saved)
            saved
        }
    }

    suspend fun deleteQuestion(questionId: String) {
        delay(200)
        questions.removeAll { it.id == questionId }
        exams.replaceAll { exam ->
            if (questionId in exam.questionIds) exam.copy(questionIds = exam.questionIds - questionId) else exam
        }
    }

    suspend fun toggleQuestionEnabled(questionId: String) {
        delay(150)
        val index = questions.indexOfFirst { it.id == questionId }
        if (index >= 0) {
            questions[index] = questions[index].copy(enabled = !questions[index].enabled)
        }
    }

    // ---------------- 考试管理 ----------------

    suspend fun getExams(): List<TeacherExam> {
        delay(300)
        return exams.toList()
    }

    suspend fun createExam(
        title: String,
        courseId: String,
        durationMinutes: Int,
        totalScore: Int,
        questionIds: List<String>,
        publishNow: Boolean
    ): TeacherExam {
        delay(350)
        val course = courses.firstOrNull { it.id == courseId }
        val exam = TeacherExam(
            id = nextId("exam"),
            title = title.trim(),
            courseId = courseId,
            courseTitle = course?.title ?: "课程",
            durationMinutes = durationMinutes,
            totalScore = totalScore,
            questionIds = questionIds,
            status = if (publishNow) TeacherExamStatus.PUBLISHED else TeacherExamStatus.DRAFT,
            attempts = mutableListOf()
        )
        exams.add(0, exam)
        return exam
    }

    suspend fun publishExam(examId: String): Boolean {
        delay(250)
        val index = exams.indexOfFirst { it.id == examId }
        if (index < 0) return false
        val exam = exams[index]
        if (exam.questionIds.isEmpty()) return false
        exams[index] = exam.copy(status = TeacherExamStatus.PUBLISHED)
        return true
    }

    suspend fun unpublishExam(examId: String) {
        delay(250)
        val index = exams.indexOfFirst { it.id == examId }
        if (index >= 0) exams[index] = exams[index].copy(status = TeacherExamStatus.DRAFT)
    }

    // ---------------- 学生学习情况 ----------------

    suspend fun getStudents(courseId: String? = null): List<TeacherStudent> {
        delay(300)
        return if (courseId == null) students.toList() else students.filter { it.courseId == courseId }
    }

    // ---------------- 讨论管理 ----------------

    suspend fun getDiscussions(): List<TeacherDiscussion> {
        delay(300)
        return discussions.toList()
    }

    suspend fun getDiscussion(discussionId: String): TeacherDiscussion? {
        delay(200)
        return discussions.firstOrNull { it.id == discussionId }
    }

    suspend fun replyDiscussion(discussionId: String, content: String): TeacherDiscussion? {
        delay(250)
        val discussion = discussions.firstOrNull { it.id == discussionId } ?: return null
        discussion.replies.add(
            TeacherDiscussionReply(
                id = nextId("tr"),
                author = loadProfile().name,
                content = content.trim(),
                createdAt = "刚刚",
                isTeacher = true
            )
        )
        val index = discussions.indexOfFirst { it.id == discussionId }
        val updated = discussion.copy(status = TeacherDiscussionStatus.REPLIED)
        discussions[index] = updated
        return updated
    }

    suspend fun hideDiscussion(discussionId: String): TeacherDiscussion? {
        delay(250)
        val index = discussions.indexOfFirst { it.id == discussionId }
        if (index < 0) return null
        val updated = discussions[index].copy(status = TeacherDiscussionStatus.HIDDEN)
        discussions[index] = updated
        return updated
    }

    suspend fun deleteDiscussion(discussionId: String) {
        delay(250)
        discussions.removeAll { it.id == discussionId }
    }

    // ---------------- 直播管理 ----------------

    suspend fun getLiveSessions(): List<TeacherLiveSession> {
        delay(300)
        return liveSessions.toList()
    }

    suspend fun getLiveSession(liveId: String): TeacherLiveSession? {
        delay(250)
        return liveSessions.firstOrNull { it.id == liveId }
    }

    /** 模拟向后端云直播服务请求推流地址。 */
    suspend fun requestPushStream(liveId: String) {
        delay(650)
        val session = liveSessions.firstOrNull { it.id == liveId }
            ?: throw IllegalStateException("直播间不存在或获取推流地址失败")
        if (session.pushUrl.isBlank()) {
            throw IllegalStateException("未获取到推流地址，请稍后重试")
        }
    }

    suspend fun createLiveSession(title: String, courseId: String, startTime: String): TeacherLiveSession {
        delay(300)
        val course = courses.firstOrNull { it.id == courseId }
        val id = nextId("live")
        val session = TeacherLiveSession(
            id = id,
            title = title.trim(),
            courseId = courseId,
            courseTitle = course?.title ?: "课程",
            startTime = startTime.trim(),
            status = TeacherLiveStatus.UPCOMING,
            pushUrl = "rtmp://live.example.com/app/$id?key=teacher-only-key",
            playbackUrl = "https://live.example.com/play/$id.m3u8"
        )
        liveSessions.add(0, session)
        return session
    }

    suspend fun startLive(liveId: String) {
        delay(250)
        val index = liveSessions.indexOfFirst { it.id == liveId }
        if (index >= 0) {
            liveSessions[index] = liveSessions[index].copy(status = TeacherLiveStatus.LIVE)
        }
    }

    suspend fun endLive(liveId: String) {
        delay(250)
        val index = liveSessions.indexOfFirst { it.id == liveId }
        if (index >= 0) {
            liveSessions[index] = liveSessions[index].copy(status = TeacherLiveStatus.ENDED)
        }
    }

    suspend fun sendLiveMessage(liveId: String, content: String): TeacherLiveSession? {
        delay(200)
        val index = liveSessions.indexOfFirst { it.id == liveId }
        if (index < 0) return null
        val session = liveSessions[index]
        session.messages.add(
            TeacherLiveMessage(
                id = nextId("lm"),
                author = loadProfile().name,
                content = content.trim(),
                time = "刚刚",
                isTeacher = true
            )
        )
        return session
    }
}
