package com.zhixing.smartlearning.data.auth.remote

import com.google.gson.JsonParser
import com.zhixing.smartlearning.FakeSessionStore
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.EmailCodePurpose
import com.zhixing.smartlearning.data.auth.RegisterRequest
import com.zhixing.smartlearning.data.model.AuthSession
import com.zhixing.smartlearning.data.model.UserRole
import com.zhixing.smartlearning.data.network.ApiClientFactory
import com.zhixing.smartlearning.data.session.SessionManager
import com.zhixing.smartlearning.jsonResponse
import com.zhixing.smartlearning.publicUser
import com.zhixing.smartlearning.tokenResponseJson
import com.zhixing.smartlearning.unauthorizedHttpException
import com.zhixing.smartlearning.userDto
import com.zhixing.smartlearning.userJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class RemoteAuthRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var sessionManager: SessionManager
    private lateinit var repository: RemoteAuthRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        sessionManager = SessionManager(FakeSessionStore())
        val api = ApiClientFactory.build(server.url("/").toString(), sessionManager)
        repository = RemoteAuthRepository(api, sessionManager)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // ---- 请求路径与 JSON 字段 ----

    @Test
    fun `发送验证码使用正确路径与注册用途`() = runBlocking {
        server.enqueue(
            jsonResponse(200, """{"message":"如果该邮箱符合发送条件，验证码将发送至邮箱","expires_in":300,"resend_after":60}""")
        )

        val result = repository.sendEmailCode("student@example.com", EmailCodePurpose.REGISTER)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/email-codes", request.path)
        val json = JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("student@example.com", json["email"].asString)
        assertEquals("register", json["purpose"].asString)

        assertTrue(result is AuthResult.Success)
        val data = (result as AuthResult.Success).data
        assertEquals(60, data.resendAfterSeconds)
        assertEquals(300, data.expiresInSeconds)
    }

    @Test
    fun `三种验证码用途分别正确传递`() = runBlocking {
        val cases = listOf(
            EmailCodePurpose.REGISTER to "register",
            EmailCodePurpose.LOGIN to "login",
            EmailCodePurpose.RESET_PASSWORD to "reset_password"
        )
        for ((purpose, wire) in cases) {
            server.enqueue(
                jsonResponse(200, """{"message":"ok","expires_in":300,"resend_after":60}""")
            )
            repository.sendEmailCode("student@example.com", purpose)
            val json = JsonParser.parseString(server.takeRequest().body.readUtf8()).asJsonObject
            assertEquals(wire, json["purpose"].asString)
        }
    }

    @Test
    fun `注册请求字段正确`() = runBlocking {
        server.enqueue(jsonResponse(201, userJson(role = "teacher")))

        val result = repository.register(
            RegisterRequest("teacher01", "王老师", "teacher@example.com", "123456", "TeacherPass1", UserRole.TEACHER)
        )

        assertTrue(result is AuthResult.Success)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/register", request.path)
        val json = JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("teacher01", json["username"].asString)
        assertEquals("王老师", json["display_name"].asString)
        assertEquals("teacher@example.com", json["email"].asString)
        assertEquals("123456", json["code"].asString)
        assertEquals("TeacherPass1", json["password"].asString)
        assertEquals("teacher", json["role"].asString)
    }

    @Test
    fun `重置密码请求字段正确`() = runBlocking {
        server.enqueue(jsonResponse(200, """{"message":"密码重置成功"}"""))

        val result = repository.resetPassword("student@example.com", "123456", "NewPassword1")

        assertTrue(result is AuthResult.Success)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/password/reset", request.path)
        val json = JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("student@example.com", json["email"].asString)
        assertEquals("123456", json["code"].asString)
        assertEquals("NewPassword1", json["new_password"].asString)
    }

    // ---- 登录成功与会话保存 ----

    @Test
    fun `账号密码登录成功后保存会话`() = runBlocking {
        server.enqueue(jsonResponse(200, tokenResponseJson(accessToken = "access-1", refreshToken = "refresh-1")))

        val result = repository.loginWithPassword("student001", "Password123")

        assertTrue(result is AuthResult.Success)
        val session = (result as AuthResult.Success).data
        assertEquals("student001", session.user.username)
        assertEquals(UserRole.STUDENT, session.user.role)
        assertEquals("access-1", sessionManager.currentAccessToken())
        assertEquals("refresh-1", sessionManager.currentRefreshToken())

        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login/password", request.path)
        val json = JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("student001", json["identifier"].asString)
        assertEquals("Password123", json["password"].asString)
    }

    @Test
    fun `邮箱验证码登录成功后保存会话`() = runBlocking {
        server.enqueue(jsonResponse(200, tokenResponseJson(accessToken = "access-2", refreshToken = "refresh-2")))

        val result = repository.loginWithEmailCode("student@example.com", "000123")

        assertTrue(result is AuthResult.Success)
        assertEquals("access-2", sessionManager.currentAccessToken())

        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login/email-code", request.path)
        val json = JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("000123", json["code"].asString)
    }

    // ---- 错误解析 ----

    @Test
    fun `业务错误返回后端中文消息`() = runBlocking {
        server.enqueue(jsonResponse(401, """{"code":40101,"message":"用户名或密码错误","detail":null}"""))

        val result = repository.loginWithPassword("student001", "WrongPass1")

        assertTrue(result is AuthResult.Failure)
        assertEquals("用户名或密码错误", (result as AuthResult.Failure).message)
    }

    @Test
    fun `无法连接服务器返回友好提示`() = runBlocking {
        val sm = SessionManager(FakeSessionStore())
        val api = ApiClientFactory.build("http://127.0.0.1:1/", sm)
        val repo = RemoteAuthRepository(api, sm)

        val result = repo.loginWithPassword("student001", "Password123")

        assertTrue(result is AuthResult.Failure)
        assertTrue((result as AuthResult.Failure).message.contains("无法连接服务器"))
    }

    @Test
    fun `网络中断返回网络异常提示`() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val result = repository.loginWithPassword("student001", "Password123")

        assertTrue(result is AuthResult.Failure)
        val message = (result as AuthResult.Failure).message
        assertTrue(message.isNotBlank())
        assertFalse(message.contains("Exception"))
    }

    // ---- JWT 请求头与刷新 ----

    @Test
    fun `受保护请求自动携带 Bearer 请求头`() = runBlocking {
        sessionManager.save(AuthSession("access-1", "refresh-1", publicUser()))
        server.enqueue(jsonResponse(200, userJson()))

        val result = repository.fetchCurrentUser()

        assertTrue(result is AuthResult.Success)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/me", request.path)
        assertEquals("Bearer access-1", request.getHeader("Authorization"))
    }

    @Test
    fun `Access Token 失效时刷新令牌并重试一次`() = runBlocking {
        sessionManager.save(AuthSession("expired-access", "refresh-1", publicUser()))
        server.enqueue(jsonResponse(401, """{"code":40103,"message":"令牌已过期","detail":null}"""))
        server.enqueue(jsonResponse(200, tokenResponseJson(accessToken = "new-access", refreshToken = "new-refresh")))
        server.enqueue(jsonResponse(200, userJson()))

        val result = repository.fetchCurrentUser()

        assertTrue(result is AuthResult.Success)
        // 第一次 /me -> 401
        assertEquals("/api/v1/auth/me", server.takeRequest().path)
        // 刷新请求
        val refreshRequest = server.takeRequest()
        assertEquals("/api/v1/auth/refresh", refreshRequest.path)
        val refreshJson = JsonParser.parseString(refreshRequest.body.readUtf8()).asJsonObject
        assertEquals("refresh-1", refreshJson["refresh_token"].asString)
        // 重试 /me -> 200，携带新令牌
        val retryRequest = server.takeRequest()
        assertEquals("Bearer new-access", retryRequest.getHeader("Authorization"))

        assertEquals("new-access", sessionManager.currentAccessToken())
        assertEquals("new-refresh", sessionManager.currentRefreshToken())
    }

    @Test
    fun `刷新失败清除会话并返回失败`() = runBlocking {
        sessionManager.save(AuthSession("expired-access", "refresh-1", publicUser()))
        server.enqueue(jsonResponse(401, """{"code":40103,"message":"令牌已过期","detail":null}"""))
        server.enqueue(jsonResponse(401, """{"code":40107,"message":"刷新令牌已被使用，会话已失效","detail":null}"""))

        val result = repository.fetchCurrentUser()

        assertTrue(result is AuthResult.Failure)
        assertNull(sessionManager.currentSession())
        assertNull(sessionManager.currentAccessToken())
    }

    @Test
    fun `并发刷新只触发一次令牌轮换`() = runBlocking {
        val fakeApi = CountingFakeAuthApi()
        val sm = SessionManager(FakeSessionStore())
        sm.save(AuthSession("old-access", "old-refresh", publicUser()))
        val repo = RemoteAuthRepository(fakeApi, sm)

        val results = coroutineScope {
            (1..5).map {
                async(Dispatchers.Default) { repo.fetchCurrentUser() }
            }.awaitAll()
        }

        assertTrue(results.all { it is AuthResult.Success })
        assertEquals(1, fakeApi.refreshCalls.get())
        assertEquals("new-access", sm.currentAccessToken())
        assertEquals("new-refresh", sm.currentRefreshToken())
    }

    // ---- 退出登录 ----

    @Test
    fun `退出登录清除本地会话`() = runBlocking {
        sessionManager.save(AuthSession("access-1", "refresh-1", publicUser()))
        server.enqueue(jsonResponse(200, """{"message":"退出登录成功"}"""))

        val result = repository.logout()

        assertTrue(result is AuthResult.Success)
        assertNull(sessionManager.currentSession())
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/logout", request.path)
        assertEquals("Bearer access-1", request.getHeader("Authorization"))
    }

    @Test
    fun `退出登录网络失败仍清除本地会话`() = runBlocking {
        sessionManager.save(AuthSession("access-1", "refresh-1", publicUser()))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val result = repository.logout()

        assertTrue(result is AuthResult.Failure)
        assertNull(sessionManager.currentSession())
    }
}

/** 手动实现的 [AuthApi]，用于确定性验证并发刷新只触发一次。 */
private class CountingFakeAuthApi : AuthApi {

    val refreshCalls = AtomicInteger(0)

    override suspend fun me(): UserDto {
        if (refreshCalls.get() == 0) throw unauthorizedHttpException()
        return userDto()
    }

    override suspend fun refresh(body: RefreshRequestDto): TokenResponseDto {
        refreshCalls.incrementAndGet()
        return TokenResponseDto("new-access", "new-refresh", "bearer", 1800, userDto())
    }

    override suspend fun sendEmailCode(body: EmailCodeRequestDto): EmailCodeResponseDto =
        throw UnsupportedOperationException()

    override suspend fun register(body: RegisterRequestDto): UserDto =
        throw UnsupportedOperationException()

    override suspend fun loginPassword(body: LoginPasswordRequestDto): TokenResponseDto =
        throw UnsupportedOperationException()

    override suspend fun loginEmailCode(body: LoginEmailCodeRequestDto): TokenResponseDto =
        throw UnsupportedOperationException()

    override suspend fun resetPassword(body: ResetPasswordRequestDto): MessageResponseDto =
        throw UnsupportedOperationException()

    override suspend fun logout(): MessageResponseDto =
        throw UnsupportedOperationException()
}
