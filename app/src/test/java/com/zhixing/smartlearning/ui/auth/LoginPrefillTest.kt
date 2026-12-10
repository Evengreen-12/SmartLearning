package com.zhixing.smartlearning.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoginPrefillTest {

    @Test
    fun `请求后只能消费一次`() {
        LoginPrefill.consume() // 清理
        LoginPrefill.request("student01")
        assertEquals("student01", LoginPrefill.consume())
        assertNull(LoginPrefill.consume())
    }

    @Test
    fun `未请求时消费返回空`() {
        LoginPrefill.consume()
        assertNull(LoginPrefill.consume())
    }
}
