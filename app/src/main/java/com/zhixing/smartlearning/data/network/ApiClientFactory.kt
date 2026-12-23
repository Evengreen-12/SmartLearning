package com.zhixing.smartlearning.data.network

import com.google.gson.Gson
import com.zhixing.smartlearning.data.auth.remote.AuthApi
import com.zhixing.smartlearning.data.auth.remote.TokenResponseDto
import com.zhixing.smartlearning.data.session.SessionManager
import com.zhixing.smartlearning.data.settings.ServerConfig
import okhttp3.Authenticator
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * 构建带超时与鉴权拦截器的 Retrofit [AuthApi]。
 *
 * Base URL 通过 [baseUrl] 参数传入（生产默认值来自 BuildConfig），
 * 保证只在单一位置配置，不在多处硬编码。
 *
 * 所有业务接口共用同一套 OkHttp 配置：请求自动携带 `Authorization`；
 * 遇到 401 时用 Refresh Token 单飞续期并重试原请求一次，
 * 续期失败则维持 401，由调用方按会话失效处理。
 */
object ApiClientFactory {

    fun build(baseUrl: String, sessionManager: SessionManager): AuthApi =
        buildService(baseUrl, sessionManager, AuthApi::class.java)

    /** 通用 Retrofit 构建：所有业务接口共用同一套超时、鉴权与令牌续期配置。 */
    fun <T> buildService(
        baseUrl: String,
        sessionManager: SessionManager,
        service: Class<T>
    ): T {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            // 运行期服务器地址热切换：即使客户端是在旧地址下创建的，
            // 每个请求也会被改写到当前地址，避免切换后仍请求旧服务器。
            .addInterceptor(DynamicBaseUrlInterceptor(baseUrl))
            .addInterceptor(AuthHeaderInterceptor(sessionManager))
            .authenticator(TokenRefreshAuthenticator(sessionManager))
            .build()
            
// Retrofit 把 AiChatRequest 转成 JSON
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(service)
    }

    /**
     * 把请求的 scheme/host/port 改写为当前 [ServerConfig.apiBaseUrl]。
     * Retrofit 已按 base URL 拼好 path，这里只换服务器位置，不改路径。
     *
     * 只对"用构建期默认地址创建的客户端"生效：
     * App 启动时若仍使用默认地址（如 10.0.2.2:8080），之后用户在设置页改成局域网地址，
     * 旧客户端需要热切换到新地址，否则仍打默认地址。
     * 若客户端本身是用其它地址构建的（例如单元测试中的 MockWebServer、或已按新地址重建的客户端），
     * 则严格按传入的 baseUrl 发请求，不被全局配置劫持。
     */
    private class DynamicBaseUrlInterceptor(baseUrl: String) : Interceptor {

        private val origin = baseUrl.toHttpUrlOrNull()
        private val defaultOrigin = ServerConfig.defaultApiBaseUrl.toHttpUrlOrNull()

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val base = ServerConfig.apiBaseUrl.toHttpUrlOrNull()
                ?: return chain.proceed(request)
            val original = origin ?: return chain.proceed(request)
            val default = defaultOrigin ?: return chain.proceed(request)
            // 只有"构建期默认地址"的客户端才跟随运行时配置热切换
            if (original.host != default.host || original.port != default.port) {
                return chain.proceed(request)
            }
            val current = request.url
            val rewritten = current.newBuilder()
                .scheme(base.scheme)
                .host(base.host)
                .port(base.port)
                .build()
            return chain.proceed(request.newBuilder().url(rewritten).build())
        }
    }

    /**
     * 401 续期器。单飞语义：拿不到锁或发现令牌已被其他线程刷新时，
     * 直接用最新令牌重试，避免旧 Refresh Token 被并发重复使用。
     */
    private class TokenRefreshAuthenticator(
        private val sessionManager: SessionManager
    ) : Authenticator {

        private val gson = Gson()

        override fun authenticate(route: Route?, response: Response): Request? {
            val session = sessionManager.currentSession() ?: return null
            val failedToken = response.request.header(AUTHORIZATION)
                ?.removePrefix(BEARER_PREFIX)
            if (failedToken != null && failedToken != session.accessToken) {
                // 令牌已被其他请求刷新，直接用新令牌重试
                return retryWith(session.accessToken, response.request)
            }
            synchronized(this) {
                val latest = sessionManager.currentSession() ?: return null
                if (failedToken != null && failedToken != latest.accessToken) {
                    return retryWith(latest.accessToken, response.request)
                }
                val refreshToken = latest.refreshToken
                if (refreshToken.isBlank()) {
                    return null
                }
                val refreshed = runCatching { performRefresh(refreshToken) }.getOrNull()
                    ?: return null
                sessionManager.save(
                    latest.copy(
                        accessToken = refreshed.first,
                        refreshToken = refreshed.second
                    )
                )
                return retryWith(refreshed.first, response.request)
            }
        }

        /** 用独立的裸 OkHttp 调刷新接口，避免走业务拦截器造成递归。 */
        private fun performRefresh(refreshToken: String): Pair<String, String>? {
            val client = OkHttpClient.Builder()
                .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
            val body = "{\"refresh_token\":\"$refreshToken\"}"
                .toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(ServerConfig.apiBaseUrl + REFRESH_PATH)
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val payload = response.body?.string() ?: return null
                val dto = runCatching {
                    gson.fromJson(payload, TokenResponseDto::class.java)
                }.getOrNull() ?: return null
                if (dto.accessToken.isBlank() || dto.refreshToken.isBlank()) return null
                return dto.accessToken to dto.refreshToken
            }
        }

        private fun retryWith(token: String, failed: Request): Request =
            failed.newBuilder()
                .header(AUTHORIZATION, BEARER_PREFIX + token)
                .build()
    }

    private const val AUTHORIZATION = "Authorization"
    private const val BEARER_PREFIX = "Bearer "
    private const val REFRESH_PATH = "api/v1/auth/refresh"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaTypeOrNull()

    private const val CONNECT_TIMEOUT_SECONDS = 10L
    private const val READ_TIMEOUT_SECONDS = 15L
    private const val WRITE_TIMEOUT_SECONDS = 15L
    private const val CALL_TIMEOUT_SECONDS = 30L
}
