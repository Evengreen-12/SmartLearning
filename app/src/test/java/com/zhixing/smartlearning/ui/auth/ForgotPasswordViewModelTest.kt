package com.zhixing.smartlearning.ui.auth

import com.zhixing.smartlearning.FakeAuthRepository
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.EmailCodePurpose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForgotPasswordViewModelTest {

    private val repository = FakeAuthRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `重置密码完整校验并拦截非法输入`() {
        val vm = ForgotPasswordViewModel(repository)
        vm.onResetPasswordClick()
        assertEquals("请输入邮箱", vm.uiState.value.emailError)
        assertEquals("请输入邮箱验证码", vm.uiState.value.emailCodeError)
        assertEquals("请输入密码", vm.uiState.value.newPasswordError)
        assertEquals("请再次输入密码", vm.uiState.value.confirmPasswordError)
        assertEquals(0, repository.resetCalls)
    }

    @Test
    fun `发送验证码使用 reset_password 用途`() {
        val vm = ForgotPasswordViewModel(repository)
        vm.onEmailChange("student@example.com")
        vm.onSendEmailCode()
        assertEquals(listOf(EmailCodePurpose.RESET_PASSWORD), repository.sentPurposes)
        assertTrue(vm.uiState.value.codeNotice)
        vm.onEmailChange("other@example.com")
    }

    @Test
    fun `重置成功标记完成`() {
        val vm = ForgotPasswordViewModel(repository)
        vm.onEmailChange("student@example.com")
        vm.onEmailCodeChange("123456")
        vm.onNewPasswordChange("NewPassword1")
        vm.onConfirmPasswordChange("NewPassword1")
        vm.onResetPasswordClick()
        assertTrue(vm.uiState.value.isReset)
    }

    @Test
    fun `后端字段错误映射到新密码字段`() {
        repository.resetResult = AuthResult.Failure(
            "请求参数校验失败",
            mapOf("newPassword" to "密码不符合规则")
        )
        val vm = ForgotPasswordViewModel(repository)
        vm.onEmailChange("student@example.com")
        vm.onEmailCodeChange("123456")
        vm.onNewPasswordChange("NewPassword1")
        vm.onConfirmPasswordChange("NewPassword1")
        vm.onResetPasswordClick()
        assertEquals("密码不符合规则", vm.uiState.value.newPasswordError)
    }
}
