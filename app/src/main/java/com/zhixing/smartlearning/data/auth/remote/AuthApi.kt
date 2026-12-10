package com.zhixing.smartlearning.data.auth.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * 认证 REST 接口（相对路径，统一前缀 `/api/v1` 已包含在 Base URL 之外）。
 * Base URL 需要以 `/` 结尾，例如 `http://10.0.2.2:8080/`。
 */
interface AuthApi {

    @POST("api/v1/auth/email-codes")
    suspend fun sendEmailCode(@Body body: EmailCodeRequestDto): EmailCodeResponseDto

    @POST("api/v1/auth/register")
    suspend fun register(@Body body: RegisterRequestDto): UserDto

    @POST("api/v1/auth/login/password")
    suspend fun loginPassword(@Body body: LoginPasswordRequestDto): TokenResponseDto

    @POST("api/v1/auth/login/email-code")
    suspend fun loginEmailCode(@Body body: LoginEmailCodeRequestDto): TokenResponseDto

    @POST("api/v1/auth/password/reset")
    suspend fun resetPassword(@Body body: ResetPasswordRequestDto): MessageResponseDto

    @GET("api/v1/auth/me")
    suspend fun me(): UserDto

    @POST("api/v1/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequestDto): TokenResponseDto

    @POST("api/v1/auth/logout")
    suspend fun logout(): MessageResponseDto
}
