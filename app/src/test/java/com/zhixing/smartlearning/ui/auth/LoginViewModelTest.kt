package com.zhixing.smartlearning.ui.auth

import com.zhixing.smartlearning.FakeAuthRepository
import com.zhixing.smartlearning.authSession
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.EmailCodePurpose
import com.zhixing.smartlearning.data.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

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
    fun `账号为空时不发请求并提示`() {
        val vm = LoginViewModel(repository)
        vm.onAccountChange("")
        vm.onPasswordChange("")
        vm.onLoginClick()
        assertEquals("请输入账号或邮箱", vm.uiState.value.accountError)
        assertEquals(0, repository.loginCalls)
    }

    @Test
    fun `包含 at 但邮箱不合法时提示`() {
        val vm = LoginViewModel(repository)
        vm.onAccountChange("student@")
        vm.onPasswordChange("Password123")
        vm.onLoginClick()
        assertEquals("请输入有效的邮箱地址", vm.uiState.value.accountError)
        assertEquals(0, repository.loginCalls)
    }

    @Test
    fun `用户名格式非法时提示`() {
        val vm = LoginViewModel(repository)
        vm.onAccountChange("学生")
        vm.onPasswordChange("Password123")
        vm.onLoginClick()
        assertEquals("请输入符合要求的用户名", vm.uiState.value.accountError)
        assertEquals(0, repository.loginCalls)
    }

    @Test
    fun `密码为空时提示`() {
        val vm = LoginViewModel(repository)
        vm.onAccountChange("student01")
        vm.onPasswordChange("")
        vm.onLoginClick()
        assertEquals("请输入密码", vm.uiState.value.passwordError)
        assertEquals(0, repository.loginCalls)
    }

    @Test
    fun `验证码登录空邮箱与空验证码均提示`() {
        val vm = LoginViewModel(repository)
        vm.onModeChange(LoginMode.EMAIL_CODE)
        vm.onLoginClick()
        assertEquals("请输入邮箱", vm.uiState.value.emailError)
        assertEquals("请输入邮箱验证码", vm.uiState.value.emailCodeError)
        assertEquals(0, repository.loginCalls)
    }

    @Test
    fun `发送验证码成功展示统一提示并使用 login 用途`() {
        val vm = LoginViewModel(repository)
        vm.onModeChange(LoginMode.EMAIL_CODE)
        vm.onEmailChange("student@example.com")
        vm.onSendEmailCode()
        assertEquals(listOf(EmailCodePurpose.LOGIN), repository.sentPurposes)
        assertTrue(vm.uiState.value.codeNotice)
        assertTrue(vm.uiState.value.emailCodeState is EmailCodeSendState.Countdown)
        vm.onEmailChange("other@example.com") // 清理倒计时
    }

    @Test
    fun `发送验证码失败展示错误`() {
        repository.sendCodeResult = AuthResult.Failure("邮件发送失败，请稍后再试")
        val vm = LoginViewModel(repository)
        vm.onModeChange(LoginMode.EMAIL_CODE)
        vm.onEmailChange("student@example.com")
        vm.onSendEmailCode()
        val state = vm.uiState.value.emailCodeState
        assertTrue(state is EmailCodeSendState.Failed)
        assertEquals("邮件发送失败，请稍后再试", (state as EmailCodeSendState.Failed).message)
    }

    @Test
    fun `修改邮箱后清除验证码与发送提示`() {
        val vm = LoginViewModel(repository)
        vm.onModeChange(LoginMode.EMAIL_CODE)
        vm.onEmailChange("student@example.com")
        vm.onEmailCodeChange("123456")
        vm.onSendEmailCode()
        vm.onEmailChange("other@example.com")
        assertEquals("", vm.uiState.value.emailCode)
        assertFalse(vm.uiState.value.codeNotice)
        assertEquals(EmailCodeSendState.Idle, vm.uiState.value.emailCodeState)
    }

    @Test
    fun `登录成功记录后端角色`() {
        repository.loginResult = AuthResult.Success(authSession(role = UserRole.TEACHER))
        val vm = LoginViewModel(repository)
        vm.onAccountChange("teacher01")
        vm.onPasswordChange("Password123")
        vm.onLoginClick()
        assertEquals(UserRole.TEACHER, vm.uiState.value.loginRole)
        assertTrue(vm.uiState.value.isLoggedIn)
    }

    @Test
    fun `后端字段错误映射到账号输入框`() {
        repository.loginResult = AuthResult.Failure(
            "请求参数校验失败",
            mapOf("account" to "请输入符合要求的用户名")
        )
        val vm = LoginViewModel(repository)
        vm.onAccountChange("student01")
        vm.onPasswordChange("Password123")
        vm.onLoginClick()
        assertEquals("请输入符合要求的用户名", vm.uiState.value.accountError)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `业务错误展示为表单级提示`() {
        repository.loginResult = AuthResult.Failure("用户名或密码错误")
        val vm = LoginViewModel(repository)
        vm.onAccountChange("student01")
        vm.onPasswordChange("WrongPass1")
        vm.onLoginClick()
        assertEquals("用户名或密码错误", vm.uiState.value.errorMessage)
        assertNull(vm.uiState.value.accountError)
    }
}
