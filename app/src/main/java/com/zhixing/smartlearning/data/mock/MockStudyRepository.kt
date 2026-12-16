package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.ExamInfo
import com.zhixing.smartlearning.data.model.ExamQuestion
import com.zhixing.smartlearning.data.model.ExamStatus
import com.zhixing.smartlearning.data.model.LiveSession
import com.zhixing.smartlearning.data.model.LiveStatus
import com.zhixing.smartlearning.data.model.ScoreRecord
import com.zhixing.smartlearning.data.model.StudyOverview
import com.zhixing.smartlearning.data.model.WrongQuestion
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 学生端「学习」页数据源（本地假数据）。
 * 真实接入后替换为学习概览 / 我的课程进度 / 考试 / 成绩 / 错题 / 直播接口。
 */
object MockStudyRepository {

    private val exams = mutableListOf(
        ExamInfo(
            id = "exam-1",
            title = "Kotlin 基础单元测验",
            courseTitle = "Kotlin 从入门到实战",
            durationMinutes = 30,
            questionCount = 3,
            status = ExamStatus.AVAILABLE
        ),
        ExamInfo(
            id = "exam-2",
            title = "高等数学阶段测验",
            courseTitle = "高等数学（上）",
            durationMinutes = 45,
            questionCount = 3,
            status = ExamStatus.AVAILABLE
        ),
        ExamInfo(
            id = "exam-3",
            title = "英语四级模拟测试",
            courseTitle = "大学英语四级冲刺",
            durationMinutes = 60,
            questionCount = 3,
            status = ExamStatus.COMPLETED,
            score = 86
        )
    )

    private val scoreRecords = mutableListOf(
        ScoreRecord(
            id = "score-1",
            examTitle = "英语四级模拟测试",
            courseTitle = "大学英语四级冲刺",
            score = 86,
            totalScore = 100,
            submittedAt = "12 月 10 日",
            durationMinutes = 52
        ),
        ScoreRecord(
            id = "score-2",
            examTitle = "Kotlin 阶段测验",
            courseTitle = "Kotlin 从入门到实战",
            score = 92,
            totalScore = 100,
            submittedAt = "12 月 6 日",
            durationMinutes = 24
        ),
        ScoreRecord(
            id = "score-3",
            examTitle = "高数随堂测试",
            courseTitle = "高等数学（上）",
            score = 78,
            totalScore = 100,
            submittedAt = "12 月 2 日",
            durationMinutes = 18
        )
    )

    private val wrongQuestions = listOf(
        WrongQuestion(
            id = "wrong-1",
            courseTitle = "Kotlin 从入门到实战",
            knowledgeTag = "协程",
            stem = "suspend 关键字的作用是什么？",
            myAnswer = "标记函数为异步执行",
            correctAnswer = "标记函数为挂起函数，可在协程中暂停与恢复",
            analysis = "suspend 用于标记挂起函数，调用方必须处于协程或其他挂起函数中。"
        ),
        WrongQuestion(
            id = "wrong-2",
            courseTitle = "高等数学（上）",
            knowledgeTag = "极限计算",
            stem = "当 x→0 时，sin x / x 的极限等于？",
            myAnswer = "0",
            correctAnswer = "1",
            analysis = "重要极限之一：lim(x→0) sin x / x = 1。"
        ),
        WrongQuestion(
            id = "wrong-3",
            courseTitle = "大学英语四级冲刺",
            knowledgeTag = "定语从句",
            stem = "The book ___ I bought yesterday is very interesting.",
            myAnswer = "what",
            correctAnswer = "which / that",
            analysis = "先行词为物且在从句中作宾语，关系代词可用 which 或 that。"
        ),
        WrongQuestion(
            id = "wrong-4",
            courseTitle = "UI 设计基础",
            knowledgeTag = "配色原则",
            stem = "界面配色中的 60-30-10 原则中，10 代表什么颜色比例？",
            myAnswer = "主色",
            correctAnswer = "强调色",
            analysis = "60% 主色、30% 辅助色、10% 强调色，用于突出关键操作。"
        )
    )

    private val liveSessions = listOf(
        LiveSession(
            id = "live-1",
            title = "Kotlin 协程实战直播",
            courseTitle = "Kotlin 从入门到实战",
            teacher = "张明",
            startTime = "今天 20:00",
            status = LiveStatus.LIVE
        ),
        LiveSession(
            id = "live-2",
            title = "高数期末复习答疑",
            courseTitle = "高等数学（上）",
            teacher = "王强",
            startTime = "明天 19:30",
            status = LiveStatus.UPCOMING
        ),
        LiveSession(
            id = "live-3",
            title = "UI 设计案例分享",
            courseTitle = "UI 设计基础",
            teacher = "周悦",
            startTime = "12 月 12 日",
            status = LiveStatus.ENDED
        )
    )

    suspend fun getOverview(): StudyOverview {
        delay(400)
        val average = if (scoreRecords.isEmpty()) 0 else {
            scoreRecords.map { it.score }.average().roundToInt()
        }
        return StudyOverview(
            weeklyMinutes = 212,
            weeklyGoalMinutes = 300,
            streakDays = 6,
            completionRatePercent = 68,
            pendingExamCount = exams.count { it.status == ExamStatus.AVAILABLE },
            averageScore = average,
            wrongAnswerCount = wrongQuestions.size,
            liveNowCount = liveSessions.count { it.status == LiveStatus.LIVE }
        )
    }

    suspend fun getExams(): List<ExamInfo> {
        delay(300)
        return exams.toList()
    }

    suspend fun getExam(examId: String): ExamInfo? {
        delay(250)
        return exams.firstOrNull { it.id == examId }
    }

    suspend fun getExamQuestions(examId: String): List<ExamQuestion> {
        delay(250)
        return listOf(
            ExamQuestion(
                id = "$examId-q1",
                stem = "在 Kotlin 中，用于声明挂起函数的关键字是？",
                options = listOf("suspend", "async", "await", "yield"),
                correctIndex = 0,
                analysis = "suspend 用于标记挂起函数，只能在协程或另一个挂起函数中调用。"
            ),
            ExamQuestion(
                id = "$examId-q2",
                stem = "Jetpack Compose 中，用于创建可变状态对象的函数是？",
                options = listOf("mutableStateOf", "stateFlowOf", "liveDataOf", "rememberOnly"),
                correctIndex = 0,
                analysis = "mutableStateOf 创建可观察状态，通常配合 remember 使用。"
            ),
            ExamQuestion(
                id = "$examId-q3",
                stem = "在 Android 中执行网络请求等耗时操作，通常应运行在？",
                options = listOf("主线程", "UI 线程", "子线程 / IO 线程", "任意线程阻塞主线程均可"),
                correctIndex = 2,
                analysis = "耗时操作应放到子线程或 IO 调度器，避免阻塞主线程导致 ANR。"
            )
        )
    }

    suspend fun submitExam(examId: String, answers: List<Int>): ScoreRecord {
        delay(500)
        val questions = getExamQuestions(examId)
        val correctCount = questions.indices.count { index ->
            answers.getOrNull(index) == questions[index].correctIndex
        }
        val score = if (questions.isEmpty()) 0 else (correctCount * 100.0 / questions.size).roundToInt()
        val exam = exams.firstOrNull { it.id == examId }
        val record = ScoreRecord(
            id = "score-${System.currentTimeMillis()}",
            examTitle = exam?.title ?: "模拟考试",
            courseTitle = exam?.courseTitle ?: "",
            score = score,
            totalScore = 100,
            submittedAt = "刚刚",
            durationMinutes = exam?.durationMinutes ?: 30
        )
        scoreRecords.add(0, record)
        val index = exams.indexOfFirst { it.id == examId }
        if (index >= 0) {
            exams[index] = exams[index].copy(status = ExamStatus.COMPLETED, score = score)
        }
        return record
    }

    suspend fun getScoreRecords(): List<ScoreRecord> {
        delay(300)
        return scoreRecords.toList()
    }

    suspend fun getWrongQuestions(): List<WrongQuestion> {
        delay(300)
        return wrongQuestions
    }

    suspend fun getLiveSessions(): List<LiveSession> {
        delay(300)
        return liveSessions
    }
}
