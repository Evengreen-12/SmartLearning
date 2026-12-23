package com.zhixing.smartlearning.data.live

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** 直播后端（server-live）REST 接口，Base URL 末尾带 "/"。 */
interface LiveApi {

    @GET("api/v1/live/rooms")
    suspend fun getRooms(@Query("courseId") courseId: String? = null): List<LiveRoomDto>

    @POST("api/v1/live/rooms")
    suspend fun createRoom(@Body body: CreateLiveRoomRequestDto): LiveRoomDto

    @GET("api/v1/live/rooms/{roomId}")
    suspend fun getRoom(@Path("roomId") roomId: String): LiveRoomDto

    @POST("api/v1/live/rooms/{roomId}/start")
    suspend fun startRoom(@Path("roomId") roomId: String): LiveRoomDto

    @POST("api/v1/live/rooms/{roomId}/end")
    suspend fun endRoom(@Path("roomId") roomId: String): LiveRoomDto

    @POST("api/v1/live/rooms/{roomId}/token")
    suspend fun getToken(
        @Path("roomId") roomId: String,
        @Query("streamId") streamId: String? = null
    ): ZegoTokenDto

    @GET("api/v1/live/rooms/{roomId}/messages")
    suspend fun getMessages(
        @Path("roomId") roomId: String,
        @Query("afterId") afterId: Long? = null,
        @Query("limit") limit: Int = 100
    ): List<LiveMessageDto>

    @POST("api/v1/live/rooms/{roomId}/messages")
    suspend fun sendMessage(
        @Path("roomId") roomId: String,
        @Body body: SendLiveMessageRequestDto
    ): LiveMessageDto

    /** 当前在线学生人数（去重）。 */
    @GET("api/v1/live/rooms/{roomId}/online")
    suspend fun getOnline(@Path("roomId") roomId: String): LiveOnlineDto

    /** 学生申请连麦（重复申请幂等返回已有 pending 记录）。 */
    @POST("api/v1/live/rooms/{roomId}/cohost/apply")
    suspend fun applyCohost(@Path("roomId") roomId: String): LiveCohostDto

    /** 连麦列表：教师看 pending + approved，学生看自己的记录。 */
    @GET("api/v1/live/rooms/{roomId}/cohost")
    suspend fun getCohostList(@Path("roomId") roomId: String): List<LiveCohostDto>

    @POST("api/v1/live/rooms/{roomId}/cohost/{requestId}/approve")
    suspend fun approveCohost(
        @Path("roomId") roomId: String,
        @Path("requestId") requestId: Long
    ): LiveCohostDto

    @POST("api/v1/live/rooms/{roomId}/cohost/{requestId}/reject")
    suspend fun rejectCohost(
        @Path("roomId") roomId: String,
        @Path("requestId") requestId: Long
    ): LiveCohostDto

    /** 结束连麦：教师或学生本人均可。 */
    @POST("api/v1/live/rooms/{roomId}/cohost/{requestId}/end")
    suspend fun endCohost(
        @Path("roomId") roomId: String,
        @Path("requestId") requestId: Long
    ): LiveCohostDto
}
