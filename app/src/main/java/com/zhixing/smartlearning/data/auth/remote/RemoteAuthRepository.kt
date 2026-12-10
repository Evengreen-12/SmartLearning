package com.zhixing.smartlearning.data.auth.remote

import com.zhixing.smartlearning.data.auth.AuthRepository
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.EmailCodePurpose
import com.zhixing.smartlearning.data.auth.EmailCodeSendResult
import com.zhixing.smartlearning.data.auth.RegisterRequest
import com.zhixing.smartlearning.data.model.AuthSession
import com.zhixing.smartlearning.data.model.PublicUser
import com.zhixing.smartlearning.data.session.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 真实网络实现：通过 Retrofit + OkHttp 调用后端 REST 服务（Java Servlet 版）。
 *
 * - 登录成功后把令牌与会话写入 [SessionManager]（加密落盘 + 内存状态）。
 * - 需要认证的请求由拦截器自动附加 `Authorization` 头；
 * - Access Token 失效（401）时通过 [Mutex] 串行刷新令牌并重试一次，
 *   避免并发刷新导致旧 Refresh Token 被重复使用；刷新失败则清除会话。
 */
class RemoteAuthRepository(
    private val api: AuthApi,
    private val sessionManager: SessionManager
) : AuthRepository {

    private val refreshMutex = Mutex()

    override suspend fun sendEmailCode(
        email: String,
        purpose: EmailCodePurpose
    ): AuthResult<EmailCodeSendResult> = safeCall {
        val dto = api.sendEmailCode(EmailCodeRequestDto(email.trim(), purpose.wireValue))
        EmailCodeSendResult(
            resendAfterSeconds = dto.resendAfter,
            expiresInSeconds = dto.expiresIn,
            message = dto.message
        )
    }

    override suspend fun loginWithPassword(
        identifier: String,
        password: String
    ): AuthResult<AuthSession> = safeCall {
        val dto = api.loginPassword(LoginPasswordRequestDto(identifier.trim(), password))
        persist(dto)
    }

    override suspend fun loginWithEmailCode(
        email: String,
        code: String
    ): AuthResult<AuthSession> = safeCall {
        val dto = api.loginEmailCode(LoginEmailCodeRequestDto(email.trim(), code))
        persist(dto)
    }

    override suspend fun register(request: RegisterRequest): AuthResult<Unit> = safeCall {
        api.register(
            RegisterRequestDto(
                username = request.username.trim(),
                displayName = request.displayName.trim(),
                email = request.email.trim(),
                code = request.emailCode,
                password = request.password,
                role = request.role.wireValue
            )
        )
        Unit
    }

    override suspend fun resetPassword(
        email: String,
        code: String,
        newPassword: String
    ): AuthResult<Unit> = safeCall {
        api.resetPassword(ResetPasswordRequestDto(email.trim(), code, newPassword))
        // 密码重置成功后，后端已撤销该账号所有会话，本机同步清除失效凭证
        sessionManager.clear()
        Unit
    }

    override suspend fun fetchCurrentUser(): AuthResult<PublicUser> = safeCall {
        withAuthRetry { api.me().toPublicUser() }
    }

    override suspend fun logout(): AuthResult<Unit> {
        // 无论远端是否撤销成功，本地会话都必须清除；Failure 用于告知远端会话撤销状态。
        return try {
            withAuthRetry { api.logout() }
            sessionManager.clear()
            AuthResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            sessionManager.clear()
            val error = ApiErrorMapper.toError(e)
            AuthResult.Failure(error.message, error.fieldErrors)
        }
    }

    private fun persist(dto: TokenResponseDto): AuthSession {
        val session = AuthSession(
            accessToken = dto.accessToken,
            refreshToken = dto.refreshToken,
            user = dto.user.toPublicUser()
        )
        sessionManager.save(session)
        return session
    }

    /**
     * 执行需要认证的请求：首次失败且为 401 时刷新令牌并重试一次。
     * 刷新失败或刷新令牌不可用时抛出原始异常（会话已被清除）。
     */
    private suspend fun <T> withAuthRetry(block: suspend () -> T): T {
        val tokenBefore = sessionManager.currentAccessToken()
        return try {
            block()
        } catch (e: Exception) {
            if (!ApiErrorMapper.isUnauthorized(e)) throw e
            val refreshed = refreshSession(tokenBefore)
            if (refreshed == null) throw e
            block()
        }
    }

    /**
     * 串行刷新令牌。传入失败时使用的 Access Token 用于双重检查：
     * 若已有其他协程完成刷新，则直接复用，避免旧 Refresh Token 被重复使用。
     */
    private suspend fun refreshSession(failedAccessToken: String?): AuthSession? =
        refreshMutex.withLock {
            val current = sessionManager.currentSession()
            if (current != null && failedAccessToken != null &&
                current.accessToken != failedAccessToken
            ) {
                return current
            }
            val refreshToken = sessionManager.currentRefreshToken()
            if (refreshToken == null) {
                sessionManager.clear()
                return null
            }
            try {
                val dto = api.refresh(RefreshRequestDto(refreshToken))
                persist(dto)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sessionManager.clear()
                null
            }
        }

    private suspend fun <T> safeCall(block: suspend () -> T): AuthResult<T> = try {
        AuthResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val error = ApiErrorMapper.toError(e)
        AuthResult.Failure(error.message, error.fieldErrors)
    }
}
