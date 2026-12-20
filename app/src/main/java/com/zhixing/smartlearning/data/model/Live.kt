package com.zhixing.smartlearning.data.model

/** 直播间聊天消息 */
data class LiveChatMessage(
    val id: String,
    val author: String,
    val content: String,
    val time: String,
    val isMine: Boolean = false,
    val isTeacher: Boolean = false
)

/** 学生端直播观看信息 */
data class LiveWatchInfo(
    val id: String,
    val title: String,
    val courseTitle: String,
    val teacher: String,
    val startTime: String,
    val status: LiveStatus,
    val playbackUrl: String,
    val messages: List<LiveChatMessage> = emptyList()
)
