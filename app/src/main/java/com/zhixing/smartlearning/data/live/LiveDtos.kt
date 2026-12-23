package com.zhixing.smartlearning.data.live

import com.google.gson.annotations.SerializedName

data class CreateLiveRoomRequestDto(
    @SerializedName("courseId") val courseId: String,
    @SerializedName("title") val title: String
)

data class LiveRoomDto(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("roomId") val roomId: String = "",
    @SerializedName("courseId") val courseId: String = "",
    @SerializedName("courseTitle") val courseTitle: String? = null,
    @SerializedName("teacherId") val teacherId: Long? = null,
    @SerializedName("title") val title: String = "",
    @SerializedName("status") val status: Int = 0,
    @SerializedName("statusText") val statusText: String? = null,
    @SerializedName("streamId") val streamId: String = "",
    @SerializedName("createTime") val createTime: String? = null,
    @SerializedName("startTime") val startTime: String? = null,
    @SerializedName("endTime") val endTime: String? = null
) {
    val effectiveStreamId: String
        get() = streamId.ifBlank { "stream_$roomId" }
}

data class ZegoTokenDto(
    @SerializedName("appId") val appId: Long = 0,
    @SerializedName("roomId") val roomId: String = "",
    @SerializedName("userId") val userId: String = "",
    @SerializedName("token") val token: String = "",
    @SerializedName("effectiveSeconds") val effectiveSeconds: Int = 0,
    @SerializedName("expireAtEpochSeconds") val expireAtEpochSeconds: Long = 0,
    @SerializedName("canPublish") val canPublish: Boolean = false
)

data class LiveErrorDto(
    @SerializedName("code") val code: Int? = null,
    @SerializedName("message") val message: String? = null
)


data class SendLiveMessageRequestDto(
    @SerializedName("content") val content: String
)

data class LiveMessageDto(
    /** 事件类型：CHAT 普通聊天 / ONLINE 在线人数 / COHOST 连麦状态。 */
    @SerializedName("type") val type: String? = null,
    @SerializedName("id") val id: Long = 0,
    @SerializedName("roomId") val roomId: String = "",
    @SerializedName("userId") val userId: Long = 0,
    @SerializedName("author") val author: String = "",
    @SerializedName("role") val role: String = "student",
    @SerializedName("content") val content: String = "",
    @SerializedName("createTime") val createTime: String? = null
) {
    val isTeacher: Boolean get() = role == "teacher"
}

/** 直播间在线人数事件（按学生去重统计）。 */
data class LiveOnlineDto(
    @SerializedName("type") val type: String = "ONLINE",
    @SerializedName("roomId") val roomId: String = "",
    @SerializedName("online") val online: Int = 0
)

/** 连麦申请 / 审批事件。status: pending / approved / rejected / ended。 */
data class LiveCohostDto(
    @SerializedName("type") val type: String = "COHOST",
    /** apply / approved / rejected / ended / sync。 */
    @SerializedName("action") val action: String = "",
    @SerializedName("requestId") val requestId: Long = 0,
    @SerializedName("roomId") val roomId: String = "",
    @SerializedName("userId") val userId: Long = 0,
    @SerializedName("userName") val userName: String = "",
    @SerializedName("streamId") val streamId: String = "",
    @SerializedName("status") val status: String = "",
    @SerializedName("createTime") val createTime: String? = null,
    @SerializedName("updateTime") val updateTime: String? = null
) {
    val isPending: Boolean get() = status == "pending"
    val isApproved: Boolean get() = status == "approved"
}
