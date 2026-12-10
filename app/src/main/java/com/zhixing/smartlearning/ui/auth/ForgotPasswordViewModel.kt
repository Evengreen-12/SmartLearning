package com.zhixing.smartlearning.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.smartlearning.data.auth.AuthFieldKeys
import com.zhixing.smartlearning.data.auth.AuthRepository
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.auth.EmailCodePurpose
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 忘记密码页状态管理：邮箱 + 验证码 + 新密码。 */
class ForgotPasswordViewModel(
    private val repository: AuthRepository = AuthServiceLocator.authRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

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
        _uiState.update {
            it.copy(emailCode = digits, emailCodeError = null, errorMessage = null)
        }
    }

    fun onNewPasswordChange(value: String) {
        _uiState.update {
            it.copy(newPassword = value, newPasswordError = null, errorMessage = null)
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(confirmPassword = value, confirmPasswordError = null, errorMessage = null)
        }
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
                repository.sendEmailCode(email, EmailCodePurpose.RESET_PASSWORD)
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

    fun onResetPasswordClick() {
        val current = _uiState.value
        if (current.isSubmitting) return

        val emailError = AuthFormValidator.validateEmail(current.email)
        val emailCodeError = AuthFormValidator.validateEmailCode(current.emailCode)
        val newPasswordError = AuthFormValidator.validatePassword(current.newPassword)
        val confirmPasswordError = AuthFormValidator.validateConfirmPassword(
            current.newPassword,
            current.confirmPassword
        )
        if (listOfNotNull(emailError, emailCodeError, newPasswordError, confirmPasswordError)
                .isNotEmpty()
        ) {
            _uiState.update {
                it.copy(
                    emailError = emailError,
                    emailCodeError = emailCodeError,
                    newPasswordError = newPasswordError,
                    confirmPasswordError = confirmPasswordError,
                    errorMessage = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = runCatching {
                repository.resetPassword(
                    email = current.email.trim(),
                    code = current.emailCode,
                    newPassword = current.newPassword
                )
            }.getOrElse { AuthResult.Failure("网络异常，请稍后重试") }
            _uiState.update {
                when (result) {
                    is AuthResult.Success -> it.copy(isSubmitting = false, isReset = true)
                    is AuthResult.Failure -> applyFailure(it, result)
                }
            }
        }
    }

    private fun applyFailure(
        state: ForgotPasswordUiState,
        failure: AuthResult.Failure
    ): ForgotPasswordUiState {
        val fieldErrors = failure.fieldErrors
        return if (fieldErrors.isEmpty()) {
            state.copy(isSubmitting = false, errorMessage = failure.message)
        } else {
            state.copy(
                isSubmitting = false,
                emailError = fieldErrors[AuthFieldKeys.EMAIL],
                emailCodeError = fieldErrors[AuthFieldKeys.EMAIL_CODE],
                newPasswordError = fieldErrors[AuthFieldKeys.NEW_PASSWORD]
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
