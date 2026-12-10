package com.zhixing.smartlearning.data.network

import com.zhixing.smartlearning.data.auth.remote.AuthApi
import com.zhixing.smartlearning.data.session.SessionManager
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * 构建带超时与鉴权拦截器的 Retrofit [AuthApi]。
 *
 * Base URL 通过 [baseUrl] 参数传入（生产默认值来自 BuildConfig），
 * 保证只在单一位置配置，不在多处硬编码。
 */
object ApiClientFactory {

    fun build(baseUrl: String, sessionManager: SessionManager): AuthApi {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(AuthHeaderInterceptor(sessionManager))
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AuthApi::class.java)
    }

    private const val CONNECT_TIMEOUT_SECONDS = 10L
    private const val READ_TIMEOUT_SECONDS = 15L
    private const val WRITE_TIMEOUT_SECONDS = 15L
    private const val CALL_TIMEOUT_SECONDS = 30L
}
