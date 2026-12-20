package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.LiveChatMessage
import com.zhixing.smartlearning.data.model.LiveStatus
import com.zhixing.smartlearning.data.model.LiveWatchInfo
import kotlinx.coroutines.delay

/**
 * 学生端直播观看数据源（本地假数据）。
 * 使用公开 HLS 测试流调试，后续替换为后端云直播（阿里云 / 腾讯云直播）返回的播放地址。
 */
object MockLiveRepository {

    private const val FAKE_HLS_URL =
        "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"

    private val sessions = mapOf(
        "live-1" to LiveWatchInfo(
            id = "live-1",
            title = "Kotlin 协程实战直播",
            courseTitle = "Kotlin 从入门到实战",
            teacher = "张明",
            startTime = "今天 20:00",
            status = LiveStatus.LIVE,
            playbackUrl = FAKE_HLS_URL
        ),
        "live-2" to LiveWatchInfo(
            id = "live-2",
            title = "高数期末复习答疑",
            courseTitle = "高等数学（上）",
            teacher = "王强",
            startTime = "明天 19:30",
            status = LiveStatus.UPCOMING,
            playbackUrl = ""
        ),
        "live-3" to LiveWatchInfo(
            id = "live-3",
            title = "UI 设计案例分享",
            courseTitle = "UI 设计基础",
            teacher = "周悦",
            startTime = "12 月 12 日",
            status = LiveStatus.ENDED,
            playbackUrl = FAKE_HLS_URL
        )
    )

    private val messagesByLive = mutableMapOf(
        "live-1" to mutableListOf(
            LiveChatMessage("lc-1", "王同学", "老师，协程的异常处理怎么理解？", "19:05"),
            LiveChatMessage(
                "lc-2", "张明", "可以使用 try/catch 或 CoroutineExceptionHandler 捕获异常。", "19:06",
                isTeacher = true
            ),
            LiveChatMessage("lc-3", "李同学", "Flow 的 collectLatest 什么时候用？", "19:08")
        ),
        "live-2" to mutableListOf(),
        "live-3" to mutableListOf(
            LiveChatMessage("lc-4", "赵同学", "案例讲解很实用，谢谢老师！", "20:05")
        )
    )

    suspend fun getLiveWatch(liveId: String): LiveWatchInfo? {
        delay(400)
        val session = sessions[liveId] ?: return null
        return session.copy(
            messages = messagesByLive.getOrPut(liveId) { mutableListOf() }.toList()
        )
    }

    suspend fun sendChatMessage(liveId: String, content: String): LiveChatMessage {
        delay(250)
        val message = LiveChatMessage(
            id = "lc-${System.currentTimeMillis()}",
            author = "我",
            content = content.trim(),
            time = "刚刚",
            isMine = true
        )
        messagesByLive.getOrPut(liveId) { mutableListOf() }.add(message)
        return message
    }
}
