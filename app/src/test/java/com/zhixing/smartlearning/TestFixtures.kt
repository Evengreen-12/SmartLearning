package com.zhixing.smartlearning

import com.zhixing.smartlearning.data.auth.AuthRepository
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.EmailCodePurpose
import com.zhixing.smartlearning.data.auth.EmailCodeSendResult
import com.zhixing.smartlearning.data.auth.RegisterRequest
import com.zhixing.smartlearning.data.auth.remote.UserDto
import com.zhixing.smartlearning.data.model.AuthSession
import com.zhixing.smartlearning.data.model.PublicUser
import com.zhixing.smartlearning.data.model.UserRole
import com.zhixing.smartlearning.data.session.SessionStore
import kotlinx.coroutines.CompletableDeferred
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import retrofit2.HttpException

/** 内存会话存储替身，供单元测试使用。 */
class FakeSessionStore : SessionStore {
    private var stored: AuthSession? = null
    override fun save(session: AuthSession) {
        stored = session
    }

    override fun load(): AuthSession? = stored
    override fun clear() {
        stored = null
    }
}

/** 可配置结果的 [AuthRepository] 测试替身。 */
class FakeAuthRepository : AuthRepository {
    var sendCodeResult: AuthResult<EmailCodeSendResult> =
        AuthResult.Success(EmailCodeSendResult(60, 300, "ok"))
    var loginResult: AuthResult<AuthSession> = AuthResult.Failure("用户名或密码错误")
    var registerResult: AuthResult<Unit> = AuthResult.Success(Unit)
    var resetResult: AuthResult<Unit> = AuthResult.Success(Unit)
    var meResult: AuthResult<PublicUser> = AuthResult.Success(publicUser())
    var logoutResult: AuthResult<Unit> = AuthResult.Success(Unit)

    /** 非空时 register 会挂起等待，用于测试防止重复提交。 */
    var registerBlocker: CompletableDeferred<Unit>? = null

    var sendCodeCalls = 0
    var loginCalls = 0
    var registerCalls = 0
    var resetCalls = 0
    val sentPurposes = mutableListOf<EmailCodePurpose>()

    override suspend fun sendEmailCode(
        email: String,
        purpose: EmailCodePurpose
    ): AuthResult<EmailCodeSendResult> {
        sendCodeCalls++
        sentPurposes.add(purpose)
        return sendCodeResult
    }

    override suspend fun loginWithPassword(identifier: String, password: String): AuthResult<AuthSession> {
        loginCalls++
        return loginResult
    }

    override suspend fun loginWithEmailCode(email: String, code: String): AuthResult<AuthSession> {
        loginCalls++
        return loginResult
    }

    override suspend fun register(request: RegisterRequest): AuthResult<Unit> {
        registerCalls++
        registerBlocker?.await()
        return registerResult
    }

    override suspend fun resetPassword(email: String, code: String, newPassword: String): AuthResult<Unit> {
        resetCalls++
        return resetResult
    }

    override suspend fun fetchCurrentUser(): AuthResult<PublicUser> = meResult

    override suspend fun logout(): AuthResult<Unit> = logoutResult
}

fun authSession(
    accessToken: String = "access",
    refreshToken: String = "refresh",
    role: UserRole = UserRole.STUDENT
): AuthSession = AuthSession(accessToken, refreshToken, publicUser(role = role))

fun publicUser(
    id: Long = 1,
    username: String = "student001",
    displayName: String = "测试学生",
    email: String = "student@example.com",
    role: UserRole = UserRole.STUDENT,
    avatarUrl: String? = null
): PublicUser = PublicUser(id, username, displayName, email, role, avatarUrl)

fun userDto(
    id: Long = 1,
    username: String = "student001",
    displayName: String = "测试学生",
    email: String = "student@example.com",
    role: String = "student",
    avatarUrl: String? = null
): UserDto = UserDto(id, username, displayName, email, role, avatarUrl)

/** 后端用户公开信息 JSON（snake_case）。 */
fun userJson(
    id: Long = 1,
    username: String = "student001",
    displayName: String = "测试学生",
    email: String = "student@example.com",
    role: String = "student",
    avatarUrl: String? = null
): String {
    val avatar = if (avatarUrl == null) "null" else "\"$avatarUrl\""
    return """{"id":$id,"username":"$username","display_name":"$displayName","email":"$email","role":"$role","avatar_url":$avatar}"""
}

/** 后端令牌响应 JSON（含用户公开信息）。 */
fun tokenResponseJson(
    accessToken: String = "access-token",
    refreshToken: String = "refresh-token",
    role: String = "student"
): String = """{"access_token":"$accessToken","refresh_token":"$refreshToken","token_type":"bearer","expires_in":1800,"user":${userJson(role = role)}}"""

/** 构造带 JSON 响应体的 [MockResponse]。 */
fun jsonResponse(code: Int, body: String): MockResponse =
    MockResponse()
        .setResponseCode(code)
        .setHeader("Content-Type", "application/json")
        .setBody(body)

/** 构造一个 401 业务错误，用于触发令牌刷新路径。 */
fun unauthorizedHttpException(code: Int = 40103, message: String = "令牌已过期"): HttpException {
    val body = """{"code":$code,"message":"$message","detail":null}"""
        .toResponseBody("application/json; charset=utf-8".toMediaType())
    return HttpException(retrofit2.Response.error<Any>(401, body))
}
