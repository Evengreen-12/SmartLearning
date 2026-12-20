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
