package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.AnalyticsPeriod
import com.zhixing.smartlearning.data.model.ChapterProgress
import com.zhixing.smartlearning.data.model.CourseAnalyticsData
import com.zhixing.smartlearning.data.model.CourseDurationShare
import com.zhixing.smartlearning.data.model.CourseProgressItem
import com.zhixing.smartlearning.data.model.CourseTaskItem
import com.zhixing.smartlearning.data.model.CourseTaskStatus
import com.zhixing.smartlearning.data.model.DailyDurationPoint
import com.zhixing.smartlearning.data.model.FootprintBarPoint
import com.zhixing.smartlearning.data.model.FootprintData
import com.zhixing.smartlearning.data.model.FootprintDay
import com.zhixing.smartlearning.data.model.FootprintMonth
import com.zhixing.smartlearning.data.model.KnowledgeMastery
import com.zhixing.smartlearning.data.model.PeriodSummary
import com.zhixing.smartlearning.data.model.ScoreTrendPoint
import com.zhixing.smartlearning.data.model.StudySessionRecord
import com.zhixing.smartlearning.data.model.UnfinishedLesson
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * 学情分析数据源（本地假数据）。
 * 真实接入后由后端按用户与时间段聚合学习、任务、成绩、考勤数据。
 */
object MockAnalyticsRepository {

    val courseOptions = listOf(
        "course-1001" to "Kotlin 从入门到实战",
        "course-1003" to "高等数学（上）",
        "course-1005" to "大学英语四级冲刺",
        "course-1007" to "UI 设计基础"
    )

    private val lessonOptions = mapOf(
        "course-1001" to listOf(
            "course-1001-c1-l2" to "1.2 环境准备",
            "course-1001-c1-l3" to "1.3 快速上手"
        ),
        "course-1003" to listOf(
            "course-1003-c2-l3" to "2.3 常见问题",
            "course-1003-c1-l1" to "1.1 课程介绍与学习路线"
        ),
        "course-1005" to listOf("course-1005-c1-l1" to "1.1 课程介绍与学习路线"),
        "course-1007" to listOf("course-1007-c1-l2" to "1.2 环境准备")
    )

    private val sessions: List<StudySessionRecord> by lazy { buildSessions() }

    private fun buildSessions(): List<StudySessionRecord> {
        val today = LocalDate.now()
        val result = mutableListOf<StudySessionRecord>()
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        for (offset in 0..34) {
            // 每周固定一天无学习记录，用于区分「无记录」
            if (offset % 7 == 4) continue
            val date = today.minusDays(offset.toLong())
            val seed = date.toEpochDay().toInt()
            val courseIndex = Math.floorMod(seed, courseOptions.size)
            val (courseId, courseTitle) = courseOptions[courseIndex]
            val lessons = lessonOptions[courseId].orEmpty()
            if (lessons.isEmpty()) continue
            val (lessonId, lessonTitle) = lessons[Math.floorMod(seed, lessons.size)]

            // 个别日期存在打开记录但有效时长为 0，用于区分「零时长」
            val minutes = when {
                offset == 9 -> 0
                offset == 0 -> 45
                else -> 25 + Math.floorMod(seed * 7, 45)
            }
            val start = LocalTime.of(20, 0)
            val end = start.plusMinutes(minutes.toLong().coerceAtLeast(1))
            result.add(
                StudySessionRecord(
                    id = "session-$offset-1",
                    dateKey = date.toString(),
                    dateLabel = "${date.monthValue}/${date.dayOfMonth}",
                    courseId = courseId,
                    courseTitle = courseTitle,
                    lessonId = lessonId,
                    lessonTitle = lessonTitle,
                    durationMinutes = minutes,
                    timeRange = "${start.format(timeFormatter)} - ${end.format(timeFormatter)}"
                )
            )
            if (offset % 3 == 0 && minutes > 0) {
                val secondCourseIndex = (courseIndex + 1) % courseOptions.size
                val (secondCourseId, secondCourseTitle) = courseOptions[secondCourseIndex]
                val secondLessons = lessonOptions[secondCourseId].orEmpty()
                if (secondLessons.isNotEmpty()) {
                    val (secondLessonId, secondLessonTitle) =
                        secondLessons[Math.floorMod(seed + 1, secondLessons.size)]
                    val secondMinutes = 15 + Math.floorMod(seed * 3, 20)
                    val secondStart = LocalTime.of(21, 10)
                    val secondEnd = secondStart.plusMinutes(secondMinutes.toLong())
                    result.add(
                        StudySessionRecord(
                            id = "session-$offset-2",
                            dateKey = date.toString(),
                            dateLabel = "${date.monthValue}/${date.dayOfMonth}",
                            courseId = secondCourseId,
                            courseTitle = secondCourseTitle,
                            lessonId = secondLessonId,
                            lessonTitle = secondLessonTitle,
                            durationMinutes = secondMinutes,
                            timeRange = "${secondStart.format(timeFormatter)} - ${secondEnd.format(timeFormatter)}"
                        )
                    )
                }
            }
        }
        return result.sortedByDescending { it.dateKey }
    }

    suspend fun getOverview(period: AnalyticsPeriod): PeriodSummary {
        delay(450)
        val today = LocalDate.now()
        val startDate: LocalDate? = when (period) {
            AnalyticsPeriod.TODAY -> today
            AnalyticsPeriod.WEEK -> today.minusDays(6)
            AnalyticsPeriod.MONTH -> today.minusDays(29)
            AnalyticsPeriod.ALL -> null
        }
        val selected = sessions.filter { record ->
            startDate == null || !LocalDate.parse(record.dateKey).isBefore(startDate)
        }

        val studyMinutes = selected.sumOf { it.durationMinutes }
        val activeDays = selected
            .filter { it.durationMinutes > 0 }
            .map { it.dateKey }
            .distinct()
            .size

        val (tasksCompleted, tasksTotal) = when (period) {
            AnalyticsPeriod.TODAY -> 1 to 2
            AnalyticsPeriod.WEEK -> 5 to 7
            AnalyticsPeriod.MONTH -> 12 to 16
            AnalyticsPeriod.ALL -> 24 to 30
        }
        val (attendancePresent, attendanceTotal) = when (period) {
            AnalyticsPeriod.TODAY -> 1 to 1
            AnalyticsPeriod.WEEK -> 5 to 5
            AnalyticsPeriod.MONTH -> 18 to 20
            AnalyticsPeriod.ALL -> 36 to 40
        }
        val averageScore = when (period) {
            AnalyticsPeriod.TODAY -> 88
            AnalyticsPeriod.WEEK -> 85
            AnalyticsPeriod.MONTH -> 82
            AnalyticsPeriod.ALL -> 80
        }

        val dailyDurations = when (period) {
            AnalyticsPeriod.TODAY -> listOf(
                DailyDurationPoint("今天", selected.sumOf { it.durationMinutes })
            )

            AnalyticsPeriod.WEEK -> {
                val labels = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
                (6 downTo 0).map { offset ->
                    val date = today.minusDays(offset.toLong())
                    val minutes = sessions
                        .filter { it.dateKey == date.toString() }
                        .sumOf { it.durationMinutes }
                    DailyDurationPoint(dayLabel(date.dayOfWeek, labels), minutes)
                }
            }

            AnalyticsPeriod.MONTH -> (29 downTo 0).map { offset ->
                val date = today.minusDays(offset.toLong())
                val minutes = sessions
                    .filter { it.dateKey == date.toString() }
                    .sumOf { it.durationMinutes }
                DailyDurationPoint("${date.monthValue}/${date.dayOfMonth}", minutes)
            }

            AnalyticsPeriod.ALL -> (11 downTo 0).map { weekOffset ->
                val end = today.minusDays(weekOffset * 7L)
                val start = end.minusDays(6)
                val minutes = sessions.filter { record ->
                    val date = LocalDate.parse(record.dateKey)
                    !date.isBefore(start) && !date.isAfter(end)
                }.sumOf { it.durationMinutes }
                DailyDurationPoint("${start.monthValue}/${start.dayOfMonth}", minutes)
            }
        }

        val courseProgress = MockMyCoursesRepository.getMyCourses()
            .filter { it.status == com.zhixing.smartlearning.data.model.MyCourseStatus.LEARNING }
            .map { item ->
                CourseProgressItem(
                    courseId = item.course.id,
                    courseTitle = item.course.title,
                    progressPercent = (item.progress * 100).roundToInt(),
                    lastStudiedText = item.lastStudyText
                )
            }

        return PeriodSummary(
            period = period,
            studyMinutes = studyMinutes,
            activeDays = activeDays,
            tasksCompleted = tasksCompleted,
            tasksTotal = tasksTotal,
            attendancePresent = attendancePresent,
            attendanceTotal = attendanceTotal,
            averageScore = averageScore,
            dailyDurations = dailyDurations,
            courseProgress = courseProgress,
            wrongCount = 4,
            hasEnoughData = activeDays > 0
        )
    }

    private fun dayLabel(day: DayOfWeek, labels: List<String>): String = labels[day.value - 1]

    suspend fun getFootprint(courseId: String?): FootprintData {
        delay(400)
        val filtered = if (courseId == null) {
            sessions
        } else {
            sessions.filter { it.courseId == courseId }
        }
        val today = LocalDate.now()

        val dayCells = (34 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val records = filtered.filter { it.dateKey == date.toString() }
            FootprintDay(
                dateKey = date.toString(),
                dateLabel = "${date.monthValue}/${date.dayOfMonth}",
                recordCount = records.size,
                totalMinutes = records.sumOf { it.durationMinutes }
            )
        }

        val monthCells = (11 downTo 0).map { offset ->
            val ym = YearMonth.now().minusMonths(offset.toLong())
            val records = filtered.filter { record ->
                val date = LocalDate.parse(record.dateKey)
                YearMonth.from(date) == ym
            }
            FootprintMonth(
                monthKey = ym.toString(),
                label = "${ym.monthValue}月",
                recordCount = records.size,
                totalMinutes = records.sumOf { it.durationMinutes }
            )
        }

        val dailyBars = (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val records = filtered.filter { it.dateKey == date.toString() }
            val label = when (offset) {
                0 -> "今天"
                1 -> "昨天"
                else -> "${date.monthValue}/${date.dayOfMonth}"
            }
            FootprintBarPoint(
                label = label,
                rangeLabel = "${date.monthValue}月${date.dayOfMonth}日",
                minutes = records.sumOf { it.durationMinutes },
                dateKeys = listOf(date.toString())
            )
        }

        val weeklyBars = (7 downTo 0).map { weekOffset ->
            val end = today.minusDays(weekOffset * 7L)
            val start = end.minusDays(6)
            val dates = generateSequence(start) { current ->
                if (current.isBefore(end)) current.plusDays(1) else null
            }.toList()
            val keys = dates.map { it.toString() }
            val minutes = filtered.filter { it.dateKey in keys }.sumOf { it.durationMinutes }
            val label = when (weekOffset) {
                0 -> "本周"
                1 -> "上周"
                else -> "${weekOffset}周前"
            }
            FootprintBarPoint(
                label = label,
                rangeLabel = "${start.monthValue}/${start.dayOfMonth}-${end.monthValue}/${end.dayOfMonth}",
                minutes = minutes,
                dateKeys = keys
            )
        }

        val courseShares = courseOptions.mapNotNull { (id, title) ->
            val minutes = filtered.filter { it.courseId == id }.sumOf { it.durationMinutes }
            if (minutes > 0) CourseDurationShare(id, title, minutes) else null
        }.sortedByDescending { it.minutes }

        return FootprintData(
            totalMinutes = filtered.sumOf { it.durationMinutes },
            activeDays = filtered.filter { it.durationMinutes > 0 }.map { it.dateKey }.distinct().size,
            dayCells = dayCells,
            monthCells = monthCells,
            dailyBars = dailyBars,
            weeklyBars = weeklyBars,
            courseShares = courseShares,
            sessions = filtered.sortedByDescending { it.dateKey },
            courseOptions = courseOptions
        )
    }

    suspend fun getCourseAnalytics(
        courseId: String,
        period: AnalyticsPeriod
    ): CourseAnalyticsData {
        delay(400)
        val course = MockCourseRepository.findCourse(courseId)
        val courseTitle = course?.title ?: "课程学情"
        val teacher = course?.teacher ?: "未知教师"
        val rawChapters = MockCourseContentRepository.getChapters(courseId)

        val chapters = rawChapters.mapIndexed { index, chapter ->
            val total = chapter.lessons.size
            val completed = when (index) {
                0 -> (total - 1).coerceAtLeast(0)
                1 -> (total / 2).coerceAtLeast(0)
                else -> 0
            }.coerceAtMost(total)
            ChapterProgress(
                chapterId = chapter.id,
                title = chapter.title,
                completedLessons = completed,
                totalLessons = total,
                firstLessonId = chapter.lessons.firstOrNull()?.id.orEmpty()
            )
        }
        val completedLessons = chapters.sumOf { it.completedLessons }
        val totalLessons = chapters.sumOf { it.totalLessons }
        val overall = if (totalLessons > 0) completedLessons * 100 / totalLessons else 0

        val tasks = listOf(
            CourseTaskItem(
                id = "$courseId-task-1",
                title = "完成《$courseTitle》课后作业",
                status = CourseTaskStatus.IN_PROGRESS,
                deadlineText = "3 天后截止"
            ),
            CourseTaskItem(
                id = "$courseId-task-2",
                title = "观看第 1 章课程视频",
                status = CourseTaskStatus.COMPLETED,
                deadlineText = "已完成"
            ),
            CourseTaskItem(
                id = "$courseId-task-3",
                title = "《$courseTitle》阶段测验",
                status = CourseTaskStatus.NOT_STARTED,
                deadlineText = "本周日 14:00 开始"
            )
        )

        val studyMinutes = when (period) {
            AnalyticsPeriod.TODAY -> 45
            AnalyticsPeriod.WEEK -> 186
            AnalyticsPeriod.MONTH -> 520
            AnalyticsPeriod.ALL -> 1280
        }
        val scoreTrend = when (period) {
            AnalyticsPeriod.TODAY -> listOf(ScoreTrendPoint("今天", 88))
            AnalyticsPeriod.WEEK -> listOf(
                ScoreTrendPoint("周一", 82),
                ScoreTrendPoint("周二", 86),
                ScoreTrendPoint("周三", 84),
                ScoreTrendPoint("周四", 90),
                ScoreTrendPoint("周五", 88),
                ScoreTrendPoint("周六", 92),
                ScoreTrendPoint("周日", 95)
            )

            AnalyticsPeriod.MONTH -> listOf(
                ScoreTrendPoint("第 1 周", 80),
                ScoreTrendPoint("第 2 周", 84),
                ScoreTrendPoint("第 3 周", 88),
                ScoreTrendPoint("第 4 周", 90)
            )

            AnalyticsPeriod.ALL -> listOf(
                ScoreTrendPoint("9 月", 78),
                ScoreTrendPoint("10 月", 82),
                ScoreTrendPoint("11 月", 85),
                ScoreTrendPoint("12 月", 90)
            )
        }

        val unfinished = listOfNotNull(
            rawChapters.getOrNull(0)?.lessons?.getOrNull(1)?.let { lesson ->
                UnfinishedLesson(
                    lessonId = lesson.id,
                    chapterTitle = rawChapters[0].title,
                    lessonTitle = lesson.title,
                    progressPercent = 40
                )
            },
            rawChapters.getOrNull(1)?.lessons?.getOrNull(0)?.let { lesson ->
                UnfinishedLesson(
                    lessonId = lesson.id,
                    chapterTitle = rawChapters[1].title,
                    lessonTitle = lesson.title,
                    progressPercent = 20
                )
            }
        )

        val knowledgeMastery = listOf(
            KnowledgeMastery(tag = "协程", accuracyPercent = 62, wrongCount = 2),
            KnowledgeMastery(tag = "Lambda", accuracyPercent = 80, wrongCount = 1),
            KnowledgeMastery(tag = "集合", accuracyPercent = 75, wrongCount = 1)
        )

        return CourseAnalyticsData(
            courseId = courseId,
            courseTitle = courseTitle,
            teacher = teacher,
            period = period,
            overallProgressPercent = overall,
            chapters = chapters,
            tasks = tasks,
            studyMinutes = studyMinutes,
            attendanceRatePercent = 92,
            scoreTrend = scoreTrend,
            unfinishedLessons = unfinished,
            knowledgeMastery = knowledgeMastery
        )
    }
}
