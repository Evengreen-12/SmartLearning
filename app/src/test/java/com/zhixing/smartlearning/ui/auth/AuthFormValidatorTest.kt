package com.zhixing.smartlearning.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 认证表单校验规则单元测试。
 * 校验规则与后端 Pydantic Schema 保持一致：用户名 3-32 位（转小写）、姓名 1-64、
 * 密码 8-128（不要求字母数字组合）、邮箱、验证码、两次密码一致性、登录必填项。
 */
class AuthFormValidatorTest {

    @Test
    fun `合法邮箱通过校验`() {
        assertNull(AuthFormValidator.validateEmail("student@example.com"))
        assertNull(AuthFormValidator.validateEmail("user.name+tag@example.co.uk"))
        assertNull(AuthFormValidator.validateEmail("  student@example.com  "))
    }

    @Test
    fun `非法邮箱返回错误`() {
        assertEquals("请输入邮箱", AuthFormValidator.validateEmail(""))
        assertEquals("请输入正确的邮箱地址", AuthFormValidator.validateEmail("student"))
        assertEquals("请输入正确的邮箱地址", AuthFormValidator.validateEmail("student@"))
        assertEquals("请输入正确的邮箱地址", AuthFormValidator.validateEmail("student@example"))
        assertEquals("请输入正确的邮箱地址", AuthFormValidator.validateEmail("student@.com"))
        assertEquals("请输入正确的邮箱地址", AuthFormValidator.validateEmail("student @example.com"))
    }

    @Test
    fun `邮箱验证码必须是六位数字`() {
        assertNull(AuthFormValidator.validateEmailCode("123456"))
        assertEquals("请输入邮箱验证码", AuthFormValidator.validateEmailCode(""))
        assertEquals("验证码为 6 位数字", AuthFormValidator.validateEmailCode("12345"))
        assertEquals("验证码为 6 位数字", AuthFormValidator.validateEmailCode("1234567"))
        assertEquals("验证码为 6 位数字", AuthFormValidator.validateEmailCode("12345a"))
    }

    @Test
    fun `注册密码仅校验 8 到 128 位长度`() {
        assertNull(AuthFormValidator.validatePassword("abc12345"))
        assertNull(AuthFormValidator.validatePassword("A1b2c3d4e5"))
        // 纯数字、纯字母、含空格均不应被额外限制（后端无复杂度要求）
        assertNull(AuthFormValidator.validatePassword("12345678"))
        assertNull(AuthFormValidator.validatePassword("abcdefgh"))
        assertNull(AuthFormValidator.validatePassword("abc 12345"))
        assertNull(AuthFormValidator.validatePassword("a".repeat(128)))
        assertEquals("请输入密码", AuthFormValidator.validatePassword(""))
        assertEquals("密码至少 8 位", AuthFormValidator.validatePassword("abc1234"))
        assertEquals("密码不能超过 128 位", AuthFormValidator.validatePassword("a".repeat(129)))
    }

    @Test
    fun `确认密码必须与密码一致`() {
        assertNull(AuthFormValidator.validateConfirmPassword("abc12345", "abc12345"))
        assertEquals(
            "请再次输入密码",
            AuthFormValidator.validateConfirmPassword("abc12345", "")
        )
        assertEquals(
            "两次输入的密码不一致",
            AuthFormValidator.validateConfirmPassword("abc12345", "abc12346")
        )
    }

    @Test
    fun `用户名规则与后端一致`() {
        assertNull(AuthFormValidator.validateUsername("student_01"))
        assertNull(AuthFormValidator.validateUsername("  student01  "))
        // 后端会先转小写再校验，因此大写字母合法
        assertNull(AuthFormValidator.validateUsername("Student01"))
        assertEquals("请输入用户名", AuthFormValidator.validateUsername(""))
        assertEquals(
            "用户名为 3-32 位字母、数字或下划线",
            AuthFormValidator.validateUsername("ab")
        )
        assertEquals(
            "用户名为 3-32 位字母、数字或下划线",
            AuthFormValidator.validateUsername("学生账号")
        )
        assertEquals(
            "用户名为 3-32 位字母、数字或下划线",
            AuthFormValidator.validateUsername("a".repeat(33))
        )
    }

    @Test
    fun `姓名必填且最长 64 个字符`() {
        assertNull(AuthFormValidator.validateDisplayName("张三"))
        assertNull(AuthFormValidator.validateDisplayName("张"))
        assertEquals("请输入姓名", AuthFormValidator.validateDisplayName("  "))
        assertEquals(
            "姓名不能超过 64 个字符",
            AuthFormValidator.validateDisplayName("张".repeat(65))
        )
    }

    @Test
    fun `登录账号与密码校验`() {
        // 用户名 / 邮箱均可
        assertNull(AuthFormValidator.validateLoginAccount("student01"))
        assertNull(AuthFormValidator.validateLoginAccount("Student01"))
        assertNull(AuthFormValidator.validateLoginAccount("student@example.com"))
        assertEquals("请输入账号或邮箱", AuthFormValidator.validateLoginAccount("   "))
        // 含 @ 但邮箱不合法
        assertEquals("请输入有效的邮箱地址", AuthFormValidator.validateLoginAccount("student@"))
        // 不含 @ 且用户名格式非法
        assertEquals("请输入符合要求的用户名", AuthFormValidator.validateLoginAccount("学生"))

        assertNull(AuthFormValidator.validateLoginPassword("123"))
        assertEquals("请输入密码", AuthFormValidator.validateLoginPassword(""))
    }
}
