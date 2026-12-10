package com.zhixing.smartlearning.data.auth

import com.zhixing.smartlearning.data.model.AuthSession
import com.zhixing.smartlearning.data.model.PublicUser
import com.zhixing.smartlearning.data.model.UserRole

/**
 * 认证接口调用结果。
 * [Success] 携带业务数据；[Failure] 携带可直接展示给用户的中文错误信息，
 * 以及可映射到具体输入框的字段级错误（键为 UI 字段名，如 username / email / emailCode / password）。
 */
sealed interface AuthResult<out T> {
    data class Success<T>(val data: T) : AuthResult<T>
    data class Failure(
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap()
    ) : AuthResult<Nothing>
}

/** 字段级错误的统一键，供错误映射器与 ViewModel 共用。 */
object AuthFieldKeys {
    const val ACCOUNT = "account"
    const val USERNAME = "username"
    const val DISPLAY_NAME = "displayName"
    const val EMAIL = "email"
    const val EMAIL_CODE = "emailCode"
    const val PASSWORD = "password"
    const val NEW_PASSWORD = "newPassword"
}

/**
 * 邮箱验证码用途，与后端 `purpose` 严格对应，三种用途的验证码不能混用。
 */
enum class EmailCodePurpose(val wireValue: String) {
    REGISTER("register"),
    LOGIN("login"),
    RESET_PASSWORD("reset_password")
}

/**
 * 发送邮箱验证码成功后返回的结果。倒计时以 [resendAfterSeconds]（后端返回值）为准，
 * 不固定假设发送成功。
 */
data class EmailCodeSendResult(
    val resendAfterSeconds: Int,
    val expiresInSeconds: Int,
    val message: String
)

/** 注册请求：学生 / 教师共用，role 由注册入口决定，确认密码只在客户端校验。 */
data class RegisterRequest(
    val username: String,
    val displayName: String,
    val email: String,
    val emailCode: String,
    val password: String,
    val role: UserRole
)

/**
 * 认证数据层抽象，UI 层只依赖本接口。
 *
 * 对应后端接口（统一前缀 `/api/v1/auth`）：
 * - sendEmailCode      -> POST /email-codes
 * - loginWithPassword  -> POST /login/password
 * - loginWithEmailCode -> POST /login/email-code
 * - register           -> POST /register
 * - resetPassword      -> POST /password/reset
 * - fetchCurrentUser   -> GET  /me
 * - logout             -> POST /logout
 *
 * 真实实现见 `RemoteAuthRepository`；单元测试使用测试替身实现本接口。
 */
interface AuthRepository {
    suspend fun sendEmailCode(email: String, purpose: EmailCodePurpose): AuthResult<EmailCodeSendResult>
    suspend fun loginWithPassword(identifier: String, password: String): AuthResult<AuthSession>
    suspend fun loginWithEmailCode(email: String, code: String): AuthResult<AuthSession>
    suspend fun register(request: RegisterRequest): AuthResult<Unit>
    suspend fun resetPassword(email: String, code: String, newPassword: String): AuthResult<Unit>
    suspend fun fetchCurrentUser(): AuthResult<PublicUser>
    suspend fun logout(): AuthResult<Unit>
}
