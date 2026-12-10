package com.zhixing.smartlearning.data.session

import com.zhixing.smartlearning.data.model.AuthSession

/**
 * 会话持久化抽象。真实实现使用 Android Keystore 加密落盘（[EncryptedSessionStore]），
 * 单元测试使用内存替身。
 */
interface SessionStore {
    fun save(session: AuthSession)
    fun load(): AuthSession?
    fun clear()
}
