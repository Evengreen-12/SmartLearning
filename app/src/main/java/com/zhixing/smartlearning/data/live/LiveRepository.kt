package com.zhixing.smartlearning.data.live

import com.google.gson.Gson
import com.zhixing.smartlearning.BuildConfig
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.network.AuthHeaderInterceptor
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 直播后端数据仓库：复用认证后端的 access_token（AuthHeaderInterceptor）。
 * Base URL 来自 BuildConfig.LIVE_API_BASE_URL（默认 http://10.0.2.2:8081/）。
 */
object LiveRepository {

    private val gson = Gson()

    private val chatClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .writeTimeout(0, TimeUnit.SECONDS)
            .addInterceptor(AuthHeaderInterceptor(AuthServiceLocator.sessionManager))
            .build()
    }

    private val api: LiveApi by lazy {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(AuthHeaderInterceptor(AuthServiceLocator.sessionManager))
            .build()
        Retrofit.Builder()
            .baseUrl(BuildConfig.LIVE_API_BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(LiveApi::class.java)
    }

    suspend fun getRooms(courseId: String? = null): Result<List<LiveRoomDto>> =
        safeCall { api.getRooms(courseId) }

    suspend fun createRoom(courseId: String, title: String): Result<LiveRoomDto> =
        safeCall { api.createRoom(CreateLiveRoomRequestDto(courseId, title)) }

    suspend fun getRoom(roomId: String): Result<LiveRoomDto> =
        safeCall { api.getRoom(roomId) }

    suspend fun startRoom(roomId: String): Result<LiveRoomDto> =
        safeCall { api.startRoom(roomId) }

    suspend fun endRoom(roomId: String): Result<LiveRoomDto> =
        safeCall { api.endRoom(roomId) }

    suspend fun getToken(roomId: String, streamId: String? = null): Result<ZegoTokenDto> =
        safeCall { api.getToken(roomId, streamId) }

    suspend fun getLiveMessages(roomId: String, afterId: Long? = null, limit: Int = 100): Result<List<LiveMessageDto>> =
        safeCall { api.getMessages(roomId, afterId, limit) }

    suspend fun sendLiveMessage(roomId: String, content: String): Result<LiveMessageDto> =
        safeCall { api.sendMessage(roomId, SendLiveMessageRequestDto(content)) }

    /** 建立直播间弹幕 WebSocket 连接（自动重连，需在页面销毁时调用 close()）。 */
    fun openChatSocket(roomId: String, listener: LiveChatSocket.Listener): LiveChatSocket {
        val socket = LiveChatSocket(
            url = LiveChatSocket.buildUrl(BuildConfig.LIVE_API_BASE_URL, roomId),
            client = chatClient,
            gson = gson,
            listener = listener
        )
        socket.connect()
        return socket
    }

    private suspend fun <T> safeCall(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(mapError(e)))
        }
    }

    private fun mapError(e: Exception): String = when (e) {
        is HttpException -> {
            val raw = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
            val parsed = raw?.let { runCatching { gson.fromJson(it, LiveErrorDto::class.java) }.getOrNull() }
            parsed?.message?.takeIf { it.isNotBlank() } ?: when (e.code()) {
                401 -> "登录状态已失效，请重新登录"
                403 -> "无权限访问直播服务"
                404 -> "直播间不存在"
                else -> "直播服务请求失败（${e.code()}）"
            }
        }

        is IOException -> "无法连接直播服务器，请检查网络后重试"
        else -> e.message?.takeIf { it.isNotBlank() } ?: "直播服务请求失败"
    }
}
