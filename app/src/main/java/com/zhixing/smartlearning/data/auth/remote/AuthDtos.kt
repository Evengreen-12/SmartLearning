package com.zhixing.smartlearning.data.auth.remote

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName
import com.zhixing.smartlearning.data.model.PublicUser
import com.zhixing.smartlearning.data.model.UserRole

/**
 * 与后端 REST 契约一一对应的 DTO。
 * 后端使用 snake_case，通过 [SerializedName] 显式映射，避免依赖全局命名策略。
 */

data class UserDto(
    @SerializedName("id") val id: Long,
    @SerializedName("username") val username: String,
    @SerializedName("display_name") val displayName: String,
    @SerializedName("email") val email: String,
    @SerializedName("role") val role: String,
    @SerializedName("avatar_url") val avatarUrl: String? = null
) {
    fun toPublicUser(): PublicUser = PublicUser(
        id = id,
        username = username,
        displayName = displayName,
        email = email,
        role = UserRole.fromWireValue(role),
        avatarUrl = avatarUrl
    )
}

data class TokenResponseDto(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("token_type") val tokenType: String,
    @SerializedName("expires_in") val expiresIn: Int,
    @SerializedName("user") val user: UserDto
)

data class EmailCodeRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("purpose") val purpose: String
)

data class EmailCodeResponseDto(
    @SerializedName("message") val message: String,
    @SerializedName("expires_in") val expiresIn: Int,
    @SerializedName("resend_after") val resendAfter: Int
)

data class RegisterRequestDto(
    @SerializedName("username") val username: String,
    @SerializedName("display_name") val displayName: String,
    @SerializedName("email") val email: String,
    @SerializedName("code") val code: String,
    @SerializedName("password") val password: String,
    @SerializedName("role") val role: String
)

data class LoginPasswordRequestDto(
    @SerializedName("identifier") val identifier: String,
    @SerializedName("password") val password: String
)

data class LoginEmailCodeRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("code") val code: String
)

data class ResetPasswordRequestDto(
    @SerializedName("email") val email: String,
    @SerializedName("code") val code: String,
    @SerializedName("new_password") val newPassword: String
)

data class RefreshRequestDto(
    @SerializedName("refresh_token") val refreshToken: String
)

data class MessageResponseDto(
    @SerializedName("message") val message: String
)

/**
 * 后端统一错误响应：`{ code, message, detail }`。
 * `detail` 通常为 null，这里用 [JsonElement] 兼容任意 JSON 类型。
 */
data class ApiErrorResponseDto(
    @SerializedName("code") val code: Int? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("detail") val detail: JsonElement? = null
)
