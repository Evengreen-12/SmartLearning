package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.model.ExamAttempt
import com.zhixing.smartlearning.data.model.ExamDetail
import com.zhixing.smartlearning.data.model.ExamInfo
import com.zhixing.smartlearning.data.model.ExamResult
import com.zhixing.smartlearning.data.model.ExamSubmitResult
import com.zhixing.smartlearning.data.model.LiveSession
import com.zhixing.smartlearning.data.model.ScoreRecord
import com.zhixing.smartlearning.data.model.StudyOverview
import com.zhixing.smartlearning.data.model.WrongQuestion
import com.zhixing.smartlearning.data.model.RiskEventInfo
import com.zhixing.smartlearning.data.remote.SaveAnswersRequest
import com.zhixing.smartlearning.data.remote.SavedAnswerDto
import com.zhixing.smartlearning.data.remote.RiskEventDto
import com.zhixing.smartlearning.data.remote.RiskEventsRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** 学习中心：概览聚合、考试作答、成绩、错题与直播。 */
object StudyRepository {

    private val api get() = StudentServiceLocator.api

    /** 学习概览由多个真实接口聚合：学情周报、足迹、考试、错题、直播。 */
    suspend fun getOverview(): StudyOverview = coroutineScope {
        val periodDeferred = async { apiCall { api.analyticsOverview("WEEK") } }
        val footprintDeferred = async { apiCall { api.analyticsFootprint(null) } }
        val examsDeferred = async { apiCall { api.exams() } }
        val wrongDeferred = async { apiCall { api.wrongQuestions() } }
        val liveDeferred = async { apiCall { api.liveSessions() } }

        val period = periodDeferred.await()
        val footprint = footprintDeferred.await()
        val exams = examsDeferred.await().items
        val wrong = wrongDeferred.await().items
        val live = liveDeferred.await().items

        StudyOverview(
            weeklyMinutes = period.studyMinutes,
            weeklyGoalMinutes = WEEKLY_GOAL_MINUTES,
            streakDays = consecutiveDays(footprint.dayCells.map { it.totalMinutes }),
            completionRatePercent = if (period.tasksTotal > 0) {
                period.tasksCompleted * 100 / period.tasksTotal
            } else {
                0
            },
            pendingExamCount = exams.count { it.status != "completed" },
            averageScore = period.averageScore,
            wrongAnswerCount = wrong.size,
            liveNowCount = live.count { it.status == "live" }
        )
    }

    /** 从最近一天向前统计连续有学习记录的天数。 */
    private fun consecutiveDays(dailyMinutes: List<Int>): Int {
        var streak = 0
        for (minutes in dailyMinutes.asReversed()) {
            if (minutes <= 0) break
            streak++
        }
        return streak
    }

    suspend fun getExams(courseId: String? = null): List<ExamInfo> =
        apiCall { api.exams(courseId?.toRemoteId()) }.items.map { it.toExamInfo() }

    suspend fun getScoreRecords(): List<ScoreRecord> =
        apiCall { api.scores() }.items.map { it.toScoreRecord() }

    suspend fun getWrongQuestions(): List<WrongQuestion> =
        apiCall { api.wrongQuestions() }.items.map { it.toWrongQuestion() }

    /** 错题 AI 错因分析（缓存优先），返回分析文案。 */
    suspend fun getWrongAnalysis(questionId: String): String =
        apiCall { api.aiWrongAnalysis(questionId.toRemoteId()) }.content.orEmpty()

    suspend fun getLiveSessions(): List<LiveSession> =
        apiCall { api.liveSessions() }.items.map { it.toLiveSession() }

    /** 开始 / 恢复答卷：后端发现进行中的答卷时直接返回原答卷。 */
    suspend fun startExam(examId: String): ExamAttempt =
        apiCall { api.startExam(examId.toRemoteId()) }.toAttempt()

    /** 保存答案（服务端校验题型与选项合法性）。 */
    suspend fun saveAnswers(attemptId: String, answers: Map<String, String>) {
        if (answers.isEmpty()) return
        apiCall {
            api.saveAnswers(
                attemptId.toRemoteId(),
                SaveAnswersRequest(
                    answers = answers.map { (questionId, answer) ->
                        SavedAnswerDto(questionId.toRemoteId(), answer)
                    }
                )
            )
        }
    }

    /** 交卷：客观题由服务端即时判分，主观题进入教师批阅。 */
    suspend fun submitExam(attemptId: String): ExamSubmitResult =
        apiCall { api.submitAttempt(attemptId.toRemoteId()) }.toSubmitResult()

    /** 答卷结果：正式卷未发布成绩时后端返回 40014，页面按「待发布」处理。 */
    suspend fun getExamResult(attemptId: String): ExamResult =
        apiCall { api.attemptResult(attemptId.toRemoteId()) }.toResult()

    /** 考试详情（考前确认页使用）。 */
    suspend fun getExamDetail(examId: String): ExamDetail =
        apiCall { api.examDetail(examId.toRemoteId()) }.toExamDetail()

    /**
     * 上报考中风控事件（切后台 / 多窗口 / 分屏）。fire-and-forget：
     * 失败静默丢弃，不打断答题，下一批事件会随调用继续上报。
     */
    suspend fun reportRiskEvents(attemptId: String, events: List<RiskEventInfo>) {
        if (events.isEmpty()) return
        runCatching {
            apiCall {
                api.reportRiskEvents(
                    attemptId.toRemoteId(),
                    RiskEventsRequest(events.map {
                        RiskEventDto(it.eventType, it.occurredAt, it.detail)
                    })
                )
            }
        }
    }

    private const val WEEKLY_GOAL_MINUTES = 300
}
