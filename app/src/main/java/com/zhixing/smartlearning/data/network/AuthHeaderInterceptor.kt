package com.zhixing.smartlearning.data.network

import com.zhixing.smartlearning.data.session.SessionManager
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 自动为需要认证的请求附加 `Authorization: Bearer <access_token>` 请求头。
 * 若请求已显式携带该头，则不重复添加。
 */
class AuthHeaderInterceptor(
    private val sessionManager: SessionManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = sessionManager.currentAccessToken()
        val request = if (token != null && original.header(AUTHORIZATION) == null) {
            original.newBuilder()
                .header(AUTHORIZATION, "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }

    private companion object {
        const val AUTHORIZATION = "Authorization"
    }
}
