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
}
