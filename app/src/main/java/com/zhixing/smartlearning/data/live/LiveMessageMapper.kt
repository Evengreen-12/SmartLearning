package com.zhixing.smartlearning.data.live

import com.zhixing.smartlearning.data.model.LiveChatMessage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val chatTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** 后端 UTC ISO 时间转为本地 HH:mm 展示。 */
fun formatLiveChatTime(createTime: String?): String {
    if (createTime.isNullOrBlank()) return "刚刚"
    return runCatching {
        Instant.parse(createTime).atZone(ZoneId.systemDefault()).format(chatTimeFormatter)
    }.getOrDefault("刚刚")
}

fun LiveMessageDto.toChatMessage(currentUserId: Long?): LiveChatMessage {
    return LiveChatMessage(
        id = id.toString(),
        author = author,
        content = content,
        time = formatLiveChatTime(createTime),
        isMine = currentUserId != null && userId == currentUserId,
        isTeacher = isTeacher
    )
}
