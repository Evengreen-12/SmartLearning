package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.LiveChatMessage
import java.util.concurrent.atomic.AtomicLong

/**
 * 直播互动消息本地假数据仓库（按 roomId 保存，内存级）。
 * 注意：当前仅用于单机演示，跨设备实时弹幕后续需由后端/IM 服务提供。
 */
object MockLiveChatRepository {

    private val seq = AtomicLong(1)
    private val messagesByRoom = mutableMapOf<String, MutableList<LiveChatMessage>>()

    fun getMessages(roomId: String): List<LiveChatMessage> =
        messagesByRoom.getOrPut(roomId) { mutableListOf() }.toList()

    fun addMessage(
        roomId: String,
        author: String,
        content: String,
        isMine: Boolean = false,
        isTeacher: Boolean = false
    ): LiveChatMessage {
        val message = LiveChatMessage(
            id = "live-msg-${System.currentTimeMillis()}-${seq.getAndIncrement()}",
            author = author,
            content = content.trim(),
            time = "刚刚",
            isMine = isMine,
            isTeacher = isTeacher
        )
        messagesByRoom.getOrPut(roomId) { mutableListOf() }.add(message)
        return message
    }
}
