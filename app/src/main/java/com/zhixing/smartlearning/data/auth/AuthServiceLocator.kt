package com.zhixing.smartlearning.data.auth

import android.content.Context
import com.zhixing.smartlearning.data.auth.remote.RemoteAuthRepository
import com.zhixing.smartlearning.data.network.ApiClientFactory
import com.zhixing.smartlearning.data.session.EncryptedSessionStore
import com.zhixing.smartlearning.data.session.SessionManager
import com.zhixing.smartlearning.data.settings.ServerConfig

/**
 * 轻量服务定位器：在 [SmartLearningApp] 启动时初始化真实网络实现。
 * 单元测试直接构造 [RemoteAuthRepository] / [SessionManager] 与测试替身，不依赖本对象。
 */
object AuthServiceLocator {

    @Volatile
    private var authRepositoryImpl: AuthRepository? = null

    @Volatile
    private var sessionManagerImpl: SessionManager? = null

    val authRepository: AuthRepository
        get() = checkNotNull(authRepositoryImpl) { "AuthServiceLocator 尚未初始化" }

    val sessionManager: SessionManager
        get() = checkNotNull(sessionManagerImpl) { "AuthServiceLocator 尚未初始化" }

    /** 幂等初始化；生产环境使用 [ServerConfig] 中的运行期地址（默认来自 BuildConfig）。 */
    fun init(context: Context) {
        if (authRepositoryImpl != null) return
        synchronized(this) {
            if (authRepositoryImpl != null) return
            val baseUrl = ServerConfig.apiBaseUrl
            // 复用同一个 SessionManager：切换服务器后登录页写入的令牌，
            // 业务接口必须能立即读到，不能各持一份实例。
            val sessionManager = sessionManagerImpl ?: SessionManager(
                EncryptedSessionStore(context.applicationContext),
                serverOrigin = baseUrl
            ).also { sessionManagerImpl = it }
            sessionManager.updateServerOrigin(baseUrl)
            val api = ApiClientFactory.build(baseUrl, sessionManager)
            authRepositoryImpl = RemoteAuthRepository(api, sessionManager)
        }
    }

    /** 服务器地址变更后释放旧仓储（会话管理器保留），等待 [init] 用新地址重建。 */
    fun reset() {
        synchronized(this) {
            authRepositoryImpl = null
        }
    }
}
