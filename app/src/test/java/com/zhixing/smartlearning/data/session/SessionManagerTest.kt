package com.zhixing.smartlearning.data.session

import com.zhixing.smartlearning.FakeSessionStore
import com.zhixing.smartlearning.data.model.AuthSession
import com.zhixing.smartlearning.publicUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionManagerTest {

    @Test
    fun `保存会话后可从内存读取`() {
        val manager = SessionManager(FakeSessionStore())
        val session = AuthSession("access-1", "refresh-1", publicUser())

        manager.save(session)

        assertEquals("access-1", manager.currentAccessToken())
        assertEquals("refresh-1", manager.currentRefreshToken())
        assertEquals(session, manager.currentSession())
    }

    @Test
    fun `会话可从持久化存储恢复`() {
        val store = FakeSessionStore()
        val manager = SessionManager(store)
        manager.save(AuthSession("access-1", "refresh-1", publicUser()))

        // 模拟应用重启：新实例 load() 后恢复会话
        val restarted = SessionManager(store)
        restarted.load()

        assertEquals("access-1", restarted.currentAccessToken())
        assertEquals("refresh-1", restarted.currentRefreshToken())
        assertEquals(publicUser().username, restarted.currentSession()?.user?.username)
    }

    @Test
    fun `清空后不再持有会话`() {
        val manager = SessionManager(FakeSessionStore())
        manager.save(AuthSession("access-1", "refresh-1", publicUser()))

        manager.clear()

        assertNull(manager.currentSession())
        assertNull(manager.currentAccessToken())
        assertNull(manager.currentRefreshToken())
    }

    @Test
    fun `后端地址一致时恢复会话`() {
        val store = FakeSessionStore()
        val origin = "http://10.0.2.2:8080/"
        SessionManager(store, serverOrigin = origin)
            .save(AuthSession("access-1", "refresh-1", publicUser()))

        val restarted = SessionManager(store, serverOrigin = origin)
        restarted.load()

        assertEquals("access-1", restarted.currentAccessToken())
        assertEquals("refresh-1", restarted.currentRefreshToken())
    }

    @Test
    fun `后端地址变化时丢弃旧服务器会话`() {
        val store = FakeSessionStore()
        SessionManager(store, serverOrigin = "http://10.0.2.2:8000/")
            .save(AuthSession("access-1", "refresh-1", publicUser()))

        // 切换到 Java 后端（8080）后恢复：不应把 8000 服务器签发的令牌带过去
        val restarted = SessionManager(store, serverOrigin = "http://10.0.2.2:8080/")
        restarted.load()

        assertNull(restarted.currentSession())
        assertNull(restarted.currentAccessToken())
        assertNull(restarted.currentRefreshToken())
        assertNull(store.load())
    }
}
