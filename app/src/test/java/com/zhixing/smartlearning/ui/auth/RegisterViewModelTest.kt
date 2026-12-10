package com.zhixing.smartlearning.ui.auth

import com.zhixing.smartlearning.FakeAuthRepository
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.EmailCodePurpose
import com.zhixing.smartlearning.data.model.UserRole
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest {

    private val repository = FakeAuthRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        LoginPrefill.consume()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `注册完整校验并拦截非法输入`() {
        val vm = RegisterViewModel(UserRole.STUDENT, repository)
        vm.onRegisterClick()
        assertEquals("请输入用户名", vm.uiState.value.usernameError)
        assertEquals("请输入姓名", vm.uiState.value.displayNameError)
        assertEquals("请输入邮箱", vm.uiState.value.emailError)
        assertEquals("请输入邮箱验证码", vm.uiState.value.emailCodeError)
        assertEquals("请输入密码", vm.uiState.value.passwordError)
        assertEquals("请再次输入密码", vm.uiState.value.confirmPasswordError)
        assertEquals(0, repository.registerCalls)
    }

    @Test
    fun `两次密码不一致时提示且不发请求`() {
        val vm = RegisterViewModel(UserRole.STUDENT, repository)
        vm.onUsernameChange("student01")
        vm.onDisplayNameChange("测试学生")
        vm.onEmailChange("student@example.com")
        vm.onEmailCodeChange("123456")
        vm.onPasswordChange("Password123")
        vm.onConfirmPasswordChange("Password456")
        vm.onRegisterClick()
        assertEquals("两次输入的密码不一致", vm.uiState.value.confirmPasswordError)
        assertEquals(0, repository.registerCalls)
    }

    @Test
    fun `发送验证码使用 register 用途`() {
        val vm = RegisterViewModel(UserRole.STUDENT, repository)
        vm.onEmailChange("student@example.com")
        vm.onSendEmailCode()
        assertEquals(listOf(EmailCodePurpose.REGISTER), repository.sentPurposes)
        assertTrue(vm.uiState.value.codeNotice)
        vm.onEmailChange("other@example.com")
    }

    @Test
    fun `注册成功预填账号并标记完成`() {
        val vm = RegisterViewModel(UserRole.STUDENT, repository)
        vm.onUsernameChange("student01")
        vm.onDisplayNameChange("测试学生")
        vm.onEmailChange("student@example.com")
        vm.onEmailCodeChange("123456")
        vm.onPasswordChange("Password123")
        vm.onConfirmPasswordChange("Password123")
        vm.onRegisterClick()
        assertTrue(vm.uiState.value.isRegistered)
        // 预填账号为一次性事件，消费后即清空
        assertEquals("student01", LoginPrefill.consume())
        assertNull(LoginPrefill.consume())
    }

    @Test
    fun `用户名重复映射到用户名字段`() {
        repository.registerResult = AuthResult.Failure(
            "用户名已存在",
            mapOf("username" to "用户名已存在")
        )
        val vm = RegisterViewModel(UserRole.STUDENT, repository)
        vm.onUsernameChange("student01")
        vm.onDisplayNameChange("测试学生")
        vm.onEmailChange("student@example.com")
        vm.onEmailCodeChange("123456")
        vm.onPasswordChange("Password123")
        vm.onConfirmPasswordChange("Password123")
        vm.onRegisterClick()
        assertEquals("用户名已存在", vm.uiState.value.usernameError)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `提交过程中防止重复提交`() {
        val blocker = CompletableDeferred<Unit>()
        repository.registerBlocker = blocker
        val vm = RegisterViewModel(UserRole.STUDENT, repository)
        vm.onUsernameChange("student01")
        vm.onDisplayNameChange("测试学生")
        vm.onEmailChange("student@example.com")
        vm.onEmailCodeChange("123456")
        vm.onPasswordChange("Password123")
        vm.onConfirmPasswordChange("Password123")
        vm.onRegisterClick()
        vm.onRegisterClick() // 第二次被 isSubmitting 拦截
        assertEquals(1, repository.registerCalls)
        blocker.complete(Unit)
    }
}
