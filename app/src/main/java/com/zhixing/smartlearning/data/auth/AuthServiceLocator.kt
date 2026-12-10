package com.zhixing.smartlearning.data.auth

import android.content.Context
import com.zhixing.smartlearning.BuildConfig
import com.zhixing.smartlearning.data.auth.remote.RemoteAuthRepository
import com.zhixing.smartlearning.data.network.ApiClientFactory
import com.zhixing.smartlearning.data.session.EncryptedSessionStore
import com.zhixing.smartlearning.data.session.SessionManager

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

    /** 幂等初始化；生产环境使用 BuildConfig 中的 Base URL。 */
    fun init(context: Context) {
        if (sessionManagerImpl != null) return
        synchronized(this) {
            if (sessionManagerImpl != null) return
            val baseUrl = BuildConfig.API_BASE_URL
            val sessionManager = SessionManager(
                EncryptedSessionStore(context.applicationContext),
                serverOrigin = baseUrl
            )
            val api = ApiClientFactory.build(baseUrl, sessionManager)
            val repository = RemoteAuthRepository(api, sessionManager)
            sessionManagerImpl = sessionManager
            authRepositoryImpl = repository
        }
    }
}
