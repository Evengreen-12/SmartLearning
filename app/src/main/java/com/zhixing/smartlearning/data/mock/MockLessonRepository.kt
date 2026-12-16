package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.LessonDetail
import com.zhixing.smartlearning.data.model.LessonMaterial
import kotlinx.coroutines.delay

/** 视频页数据源（本地模拟）。真实接入见各方法注释。 */
object MockLessonRepository {

    // 演示用公开样例视频；接入后应使用 GET /lesson 返回的 video_url
    private const val SAMPLE_VIDEO_URL =
        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"

    // 模拟服务端学习进度（秒），最终以服务端为准
    private val serverProgress = mutableMapOf(
        "course-1001-c1-l1" to 30L,
        "course-1001-c1-l2" to 120L
    )

    /** GET /lesson：返回 video_url、duration、materials */
    suspend fun getLesson(lessonId: String): LessonDetail {
        delay(400)
        return LessonDetail(
            id = lessonId,
            title = "课时内容",
            videoUrl = SAMPLE_VIDEO_URL,
            durationSeconds = 596,
            description = "本节课将带你梳理知识要点，并配合示例加深理解。观看过程中可随时暂停、拖动进度或切换倍速。",
            materials = listOf(
                LessonMaterial("m1", "本节课讲义.pdf", "https://example.com/material1.pdf"),
                LessonMaterial("m2", "课堂练习.docx", "https://example.com/material2.docx")
            )
        )
    }

    /** GET /progress：获取服务端保存的学习进度（秒） */
    suspend fun getProgress(lessonId: String): Long {
        delay(300)
        return serverProgress[lessonId] ?: 0L
    }

    /** POST /progress：上报播放进度（position_seconds、watched_seconds、completed） */
    suspend fun reportProgress(
        lessonId: String,
        positionSeconds: Long,
        watchedSeconds: Long,
        completed: Boolean
    ) {
        delay(150)
        serverProgress[lessonId] = positionSeconds
        // 真实接口：POST /progress，服务端负责校验与落库
    }
}
