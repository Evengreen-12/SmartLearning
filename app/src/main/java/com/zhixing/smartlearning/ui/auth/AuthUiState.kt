package com.zhixing.smartlearning.ui.auth

import com.zhixing.smartlearning.data.model.UserRole

/** 登录页的两种登录方式。 */
enum class LoginMode {
    PASSWORD,
    EMAIL_CODE
}

/** 邮箱验证码发送按钮的状态。只有后端确认发送成功后才会进入 [Countdown]。 */
sealed interface EmailCodeSendState {
    data object Idle : EmailCodeSendState
    data object Sending : EmailCodeSendState
    data class Countdown(val secondsLeft: Int) : EmailCodeSendState
    data class Failed(val message: String) : EmailCodeSendState
}

val EmailCodeSendState.isBusy: Boolean
    get() = this is EmailCodeSendState.Sending || this is EmailCodeSendState.Countdown

data class LoginUiState(
    val mode: LoginMode = LoginMode.PASSWORD,
    val account: String = "",
    val password: String = "",
    val email: String = "",
    val emailCode: String = "",
    val accountError: String? = null,
    val passwordError: String? = null,
    val emailError: String? = null,
    val emailCodeError: String? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val emailCodeState: EmailCodeSendState = EmailCodeSendState.Idle,
    /** 后端已接受验证码发送请求，展示防账号枚举的统一提示（区别于真实送达）。 */
    val codeNotice: Boolean = false,
    val isLoggedIn: Boolean = false,
    /** 登录成功后由后端返回的角色，用于角色导航。 */
    val loginRole: UserRole? = null
)

data class RegisterUiState(
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val emailCode: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val usernameError: String? = null,
    val displayNameError: String? = null,
    val emailError: String? = null,
    val emailCodeError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val emailCodeState: EmailCodeSendState = EmailCodeSendState.Idle,
    val codeNotice: Boolean = false,
    val isRegistered: Boolean = false
)

data class ForgotPasswordUiState(
    val email: String = "",
    val emailCode: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val emailError: String? = null,
    val emailCodeError: String? = null,
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val emailCodeState: EmailCodeSendState = EmailCodeSendState.Idle,
    val codeNotice: Boolean = false,
    val isReset: Boolean = false
)
