package com.zhixing.smartlearning.data.session

import com.zhixing.smartlearning.data.model.AuthSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 统一会话管理模块：内存状态 + 加密持久化。
 *
 * - 应用启动时调用 [load] 恢复已有会话（用于重启后保持登录）。
 * - 令牌访问方法为线程安全同步方法，供网络拦截器在任意线程读取。
 * - [save] / [clear] 会同步更新内存与持久化，保证状态一致。
 * - [serverOrigin] 为当前后端地址：恢复时会话若来自其他后端则直接丢弃，
 *   防止旧 Token 被错误发送到切换后的服务器。
 */
class SessionManager(
    private val store: SessionStore,
    serverOrigin: String? = null
) {

    /** 当前后端地址；切换服务器时由 [updateServerOrigin] 更新，不需要新建实例。 */
    @Volatile
    private var serverOrigin: String? = serverOrigin

    private val _session = MutableStateFlow<AuthSession?>(null)
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    @Volatile
    private var cached: AuthSession? = null

    fun currentSession(): AuthSession? = cached
    fun currentAccessToken(): String? = cached?.accessToken
    fun currentRefreshToken(): String? = cached?.refreshToken

    /** 从持久化存储恢复会话（应用启动时调用）。后端地址变化时丢弃旧会话。 */
    fun load() {
        val loaded = store.load()
        if (loaded != null && serverOrigin != null && loaded.serverOrigin != serverOrigin) {
            // 后端已切换：清除上一个服务器签发的令牌，避免跨服务器误用
            store.clear()
            cached = null
            _session.value = null
            return
        }
        cached = loaded
        _session.value = loaded
    }

    fun save(session: AuthSession) {
        // 绑定当前后端地址，恢复时可据此识别会话来源
        val bound = session.copy(serverOrigin = serverOrigin)
        cached = bound
        _session.value = bound
        store.save(bound)
    }

    fun clear() {
        cached = null
        _session.value = null
        store.clear()
    }

    /**
     * 切换后端后更新会话归属地址。
     * 保留同一个 [SessionManager] 实例，保证登录页与业务页面共用同一份令牌状态。
     */
    fun updateServerOrigin(origin: String) {
        serverOrigin = origin
    }
}
