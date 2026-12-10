package com.zhixing.smartlearning.data.model

/**
 * 登录会话：Access Token、Refresh Token 与用户公开信息。
 *
 * 安全约定：
 * - 仅持久化令牌与用户公开信息，绝不持久化密码、验证码；
 * - Token 在落盘前由 [com.zhixing.smartlearning.data.session.EncryptedSessionStore] 加密；
 * - [serverOrigin] 记录签发会话的后端地址，切换后端时用于丢弃旧 Token，
 *   避免把上一个服务器签发的令牌发送到其他服务器。
 */
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val user: PublicUser,
    val serverOrigin: String? = null
)
