package com.zhixing.smartlearning.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.smartlearning.data.auth.AuthFieldKeys
import com.zhixing.smartlearning.data.auth.AuthRepository
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.auth.EmailCodePurpose
import com.zhixing.smartlearning.data.model.AuthSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 登录页状态管理：账号密码登录 / 邮箱验证码登录两种模式共用一套状态。
 * 只负责校验与调用 [AuthRepository]，不包含任何 Compose 代码。
 */
class LoginViewModel(
    private val repository: AuthRepository = AuthServiceLocator.authRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    fun onModeChange(mode: LoginMode) {
        if (mode == _uiState.value.mode) return
        countdownJob?.cancel()
        _uiState.update {
            it.copy(
                mode = mode,
                accountError = null,
                passwordError = null,
                emailError = null,
                emailCodeError = null,
                errorMessage = null,
                emailCode = "",
                codeNotice = false,
                emailCodeState = EmailCodeSendState.Idle
            )
        }
    }

    fun onAccountChange(value: String) {
        _uiState.update { it.copy(account = value, accountError = null, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, errorMessage = null) }
    }

    fun onEmailChange(value: String) {
        countdownJob?.cancel()
        _uiState.update {
            it.copy(
                email = value,
                emailError = null,
                emailCodeError = null,
                errorMessage = null,
                // 邮箱变化后，清除不再对应当前邮箱的验证码与发送提示，并回到可发送状态
                emailCode = "",
                codeNotice = false,
                emailCodeState = EmailCodeSendState.Idle
            )
        }
    }

    fun onEmailCodeChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(AuthFormValidator.EMAIL_CODE_LENGTH)
        _uiState.update { it.copy(emailCode = digits, emailCodeError = null, errorMessage = null) }
    }

    /** 请求发送邮箱验证码；只有后端确认成功才会开始倒计时，并展示防账号枚举的统一提示。 */
    fun onSendEmailCode() {
        val current = _uiState.value
        if (current.emailCodeState.isBusy) return

        val email = current.email.trim()
        val emailError = AuthFormValidator.validateEmail(email)
        if (emailError != null) {
            _uiState.update { it.copy(emailError = emailError, errorMessage = null) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    emailError = null,
                    errorMessage = null,
                    codeNotice = false,
                    emailCodeState = EmailCodeSendState.Sending
                )
            }
            val result = runCatching {
                repository.sendEmailCode(email, EmailCodePurpose.LOGIN)
            }.getOrElse { AuthResult.Failure("网络异常，请稍后重试") }
            // 防止用户中途修改邮箱导致旧请求结果覆盖新状态
            if (_uiState.value.email.trim() != email) return@launch
            when (result) {
                is AuthResult.Success -> {
                    _uiState.update { it.copy(codeNotice = true) }
                    startCountdown(result.data.resendAfterSeconds)
                }
                is AuthResult.Failure -> _uiState.update {
                    it.copy(emailCodeState = EmailCodeSendState.Failed(result.message))
                }
            }
        }
    }

    fun onLoginClick() {
        val current = _uiState.value
        if (current.isSubmitting) return

        when (current.mode) {
            LoginMode.PASSWORD -> {
                val accountError = AuthFormValidator.validateLoginAccount(current.account)
                val passwordError = AuthFormValidator.validateLoginPassword(current.password)
                if (accountError != null || passwordError != null) {
                    _uiState.update {
                        it.copy(
                            accountError = accountError,
                            passwordError = passwordError,
                            errorMessage = null
                        )
                    }
                    return
                }
                submit { repository.loginWithPassword(current.account.trim(), current.password) }
            }

            LoginMode.EMAIL_CODE -> {
                val emailError = AuthFormValidator.validateEmail(current.email)
                val codeError = AuthFormValidator.validateEmailCode(current.emailCode)
                if (emailError != null || codeError != null) {
                    _uiState.update {
                        it.copy(
                            emailError = emailError,
                            emailCodeError = codeError,
                            errorMessage = null
                        )
                    }
                    return
                }
                submit { repository.loginWithEmailCode(current.email.trim(), current.emailCode) }
            }
        }
    }

    private fun submit(action: suspend () -> AuthResult<AuthSession>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = runCatching { action() }
                .getOrElse { AuthResult.Failure("网络异常，请稍后重试") }
            _uiState.update {
                when (result) {
                    is AuthResult.Success -> it.copy(
                        isSubmitting = false,
                        isLoggedIn = true,
                        loginRole = result.data.user.role
                    )
                    is AuthResult.Failure -> applyFailure(it, result)
                }
            }
        }
    }

    private fun applyFailure(state: LoginUiState, failure: AuthResult.Failure): LoginUiState {
        val fieldErrors = failure.fieldErrors
        return if (fieldErrors.isEmpty()) {
            state.copy(isSubmitting = false, errorMessage = failure.message)
        } else {
            state.copy(
                isSubmitting = false,
                accountError = fieldErrors[AuthFieldKeys.ACCOUNT],
                passwordError = fieldErrors[AuthFieldKeys.PASSWORD],
                emailError = fieldErrors[AuthFieldKeys.EMAIL],
                emailCodeError = fieldErrors[AuthFieldKeys.EMAIL_CODE]
            )
        }
    }

    private fun startCountdown(seconds: Int) {
        if (seconds <= 0) {
            _uiState.update { it.copy(emailCodeState = EmailCodeSendState.Idle) }
            return
        }
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _uiState.update {
                    it.copy(emailCodeState = EmailCodeSendState.Countdown(remaining))
                }
                delay(1_000)
            }
            _uiState.update { it.copy(emailCodeState = EmailCodeSendState.Idle) }
        }
    }
}
