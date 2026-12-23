package com.zhixing.smartlearning.data.live

import com.google.gson.Gson
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.network.AuthHeaderInterceptor
import com.zhixing.smartlearning.data.settings.ServerConfig
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 直播后端数据仓库：复用认证后端的 access_token（AuthHeaderInterceptor）。
 * Base URL 来自 [ServerConfig.liveBaseUrl]（默认 http://10.0.2.2:8081/，可在登录页「服务器设置」中修改）。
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

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: LiveApi? = null

    /** 地址变更后自动重建（配置存于 [ServerConfig]，切换后无需重启进程）。 */
    private val api: LiveApi
        get() {
            val baseUrl = ServerConfig.liveBaseUrl
            cachedApi?.let { if (cachedBaseUrl == baseUrl) return it }
            synchronized(this) {
                cachedApi?.let { if (cachedBaseUrl == baseUrl) return it }
                val built = buildApi(baseUrl)
                cachedBaseUrl = baseUrl
                cachedApi = built
                return built
            }
        }

    private fun buildApi(baseUrl: String): LiveApi {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(AuthHeaderInterceptor(AuthServiceLocator.sessionManager))
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(LiveApi::class.java)
    }

    /** 服务器地址变更后释放缓存实例。 */
    fun reset() {
        synchronized(this) {
            cachedApi = null
            cachedBaseUrl = null
        }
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

    /** 当前在线学生人数。 */
    suspend fun getOnline(roomId: String): Result<LiveOnlineDto> =
        safeCall { api.getOnline(roomId) }

    /** 学生申请连麦（幂等：已有待审批记录时直接返回该记录）。 */
    suspend fun applyCohost(roomId: String): Result<LiveCohostDto> =
        safeCall { api.applyCohost(roomId) }

    suspend fun getCohostList(roomId: String): Result<List<LiveCohostDto>> =
        safeCall { api.getCohostList(roomId) }

    suspend fun approveCohost(roomId: String, requestId: Long): Result<LiveCohostDto> =
        safeCall { api.approveCohost(roomId, requestId) }

    suspend fun rejectCohost(roomId: String, requestId: Long): Result<LiveCohostDto> =
        safeCall { api.rejectCohost(roomId, requestId) }

    suspend fun endCohost(roomId: String, requestId: Long): Result<LiveCohostDto> =
        safeCall { api.endCohost(roomId, requestId) }

    /** 建立直播间弹幕 WebSocket 连接（自动重连，需在页面销毁时调用 close()）。 */
    fun openChatSocket(roomId: String, listener: LiveChatSocket.Listener): LiveChatSocket {
        val socket = LiveChatSocket(
            url = LiveChatSocket.buildUrl(ServerConfig.liveBaseUrl, roomId),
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
