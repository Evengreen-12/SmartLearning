package com.zhixing.smartlearning.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.ui.auth.EmailCodeSendState
import com.zhixing.smartlearning.ui.auth.ForgotPasswordViewModel
import com.zhixing.smartlearning.ui.components.ZhxCodeHelp
import com.zhixing.smartlearning.ui.components.ZhxDecorativeBackground
import com.zhixing.smartlearning.ui.components.ZhxEmailCodeField
import com.zhixing.smartlearning.ui.components.ZhxErrorBanner
import com.zhixing.smartlearning.ui.components.ZhxInfoBanner
import com.zhixing.smartlearning.ui.components.ZhxOutlinedTextField
import com.zhixing.smartlearning.ui.components.ZhxPasswordField
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import com.zhixing.smartlearning.ui.components.ZhxRegisterHeader
import com.zhixing.smartlearning.ui.components.ZhxRoleSwitchHint
import com.zhixing.smartlearning.ui.components.ZhxSuccessBanner
import kotlinx.coroutines.delay

/**
 * 忘记密码页：注册邮箱 + 邮箱验证码 + 新密码 + 确认新密码。
 * 重置成功后回到登录页；验证码发送同样以后端确认成功为前提。
 */
@Composable
fun ForgotPasswordScreen(
    onBackToLogin: () -> Unit,
    onResetSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = viewModel { ForgotPasswordViewModel() }
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.isReset) {
        if (state.isReset) {
            // 让用户看到「密码重置成功」提示后再返回登录页
            delay(1_500)
            onResetSuccess()
        }
    }

    ZhxDecorativeBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 28.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            IconButton(onClick = onBackToLogin) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ZhxRegisterHeader(
                title = stringResource(R.string.forgot_password_title),
                subtitle = stringResource(R.string.forgot_password_subtitle),
                avatarIcon = Icons.Outlined.Lock
            )

            Spacer(modifier = Modifier.height(36.dp))

            val enabled = !state.isSubmitting
            val iconTint = MaterialTheme.colorScheme.onSurfaceVariant

            ZhxOutlinedTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = stringResource(R.string.label_email),
                enabled = enabled,
                isError = state.emailError != null,
                supportingText = state.emailError,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Email,
                        contentDescription = null,
                        tint = iconTint
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            val codeState = state.emailCodeState
            ZhxEmailCodeField(
                value = state.emailCode,
                onValueChange = viewModel::onEmailCodeChange,
                onSendClick = viewModel::onSendEmailCode,
                enabled = enabled,
                isError = state.emailCodeError != null,
                supportingText = state.emailCodeError,
                sending = codeState is EmailCodeSendState.Sending,
                countdownSeconds = (codeState as? EmailCodeSendState.Countdown)?.secondsLeft
            )

            val sendErrorMessage = (codeState as? EmailCodeSendState.Failed)?.message
            if (sendErrorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                ZhxErrorBanner(message = sendErrorMessage)
            }

            if (state.codeNotice) {
                Spacer(modifier = Modifier.height(8.dp))
                ZhxInfoBanner(message = stringResource(R.string.send_code_reset_info))
            }

            Spacer(modifier = Modifier.height(4.dp))
            ZhxCodeHelp(
                helpLines = listOf(
                    stringResource(R.string.code_help_check_email),
                    stringResource(R.string.code_help_check_spam),
                    stringResource(R.string.code_help_validity),
                    stringResource(R.string.code_help_reset_tip)
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            ZhxPasswordField(
                value = state.newPassword,
                onValueChange = viewModel::onNewPasswordChange,
                label = stringResource(R.string.label_new_password),
                enabled = enabled,
                isError = state.newPasswordError != null,
                supportingText = state.newPasswordError,
                imeAction = ImeAction.Next
            )

            Spacer(modifier = Modifier.height(16.dp))

            ZhxPasswordField(
                value = state.confirmPassword,
                onValueChange = viewModel::onConfirmPasswordChange,
                label = stringResource(R.string.label_confirm_new_password),
                enabled = enabled,
                isError = state.confirmPasswordError != null,
                supportingText = state.confirmPasswordError
            )

            if (state.errorMessage != null) {
                Spacer(modifier = Modifier.height(16.dp))
                ZhxErrorBanner(message = state.errorMessage)
            }

            if (state.isReset) {
                Spacer(modifier = Modifier.height(16.dp))
                ZhxSuccessBanner(message = stringResource(R.string.reset_success))
            }

            Spacer(modifier = Modifier.height(24.dp))

            ZhxPrimaryButton(
                text = stringResource(R.string.action_reset_password),
                onClick = viewModel::onResetPasswordClick,
                loading = state.isSubmitting,
                enabled = !state.isReset
            )

            Spacer(modifier = Modifier.height(20.dp))

            ZhxRoleSwitchHint(
                prefix = stringResource(R.string.forgot_remembered_prefix),
                actionText = stringResource(R.string.action_back_to_login),
                onClick = onBackToLogin
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
