package com.zhixing.smartlearning.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.ui.auth.EmailCodeSendState
import com.zhixing.smartlearning.ui.auth.RegisterUiState
import com.zhixing.smartlearning.ui.components.ZhxCodeHelp
import com.zhixing.smartlearning.ui.components.ZhxEmailCodeField
import com.zhixing.smartlearning.ui.components.ZhxErrorBanner
import com.zhixing.smartlearning.ui.components.ZhxInfoBanner
import com.zhixing.smartlearning.ui.components.ZhxOutlinedTextField
import com.zhixing.smartlearning.ui.components.ZhxPasswordField
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import com.zhixing.smartlearning.ui.components.ZhxSuccessBanner

/**
 * 学生 / 教师注册共用的表单内容（字段顺序、校验反馈、按钮状态完全一致）。
 * 两个页面只负责顶部标题、头像和底部身份切换入口。
 */
@Composable
internal fun RegisterFormContent(
    state: RegisterUiState,
    onUsernameChange: (String) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onEmailCodeChange: (String) -> Unit,
    onSendEmailCode: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onRegisterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabled = !state.isSubmitting
    val iconTint = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        ZhxOutlinedTextField(
            value = state.username,
            onValueChange = onUsernameChange,
            label = stringResource(R.string.label_username),
            enabled = enabled,
            isError = state.usernameError != null,
            supportingText = state.usernameError,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = iconTint
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
        )

        Spacer(modifier = Modifier.height(16.dp))

        ZhxOutlinedTextField(
            value = state.displayName,
            onValueChange = onDisplayNameChange,
            label = stringResource(R.string.label_display_name),
            enabled = enabled,
            isError = state.displayNameError != null,
            supportingText = state.displayNameError,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Badge,
                    contentDescription = null,
                    tint = iconTint
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
        )

        Spacer(modifier = Modifier.height(16.dp))

        ZhxOutlinedTextField(
            value = state.email,
            onValueChange = onEmailChange,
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
            onValueChange = onEmailCodeChange,
            onSendClick = onSendEmailCode,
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
            ZhxInfoBanner(message = stringResource(R.string.send_code_register_info))
        }

        Spacer(modifier = Modifier.height(4.dp))
        ZhxCodeHelp(
            helpLines = listOf(
                stringResource(R.string.code_help_check_email),
                stringResource(R.string.code_help_check_spam),
                stringResource(R.string.code_help_validity),
                stringResource(R.string.code_help_register_tip)
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        ZhxPasswordField(
            value = state.password,
            onValueChange = onPasswordChange,
            enabled = enabled,
            isError = state.passwordError != null,
            supportingText = state.passwordError,
            imeAction = ImeAction.Next
        )

        Spacer(modifier = Modifier.height(16.dp))

        ZhxPasswordField(
            value = state.confirmPassword,
            onValueChange = onConfirmPasswordChange,
            label = stringResource(R.string.label_confirm_password),
            enabled = enabled,
            isError = state.confirmPasswordError != null,
            supportingText = state.confirmPasswordError
        )

        if (state.errorMessage != null) {
            Spacer(modifier = Modifier.height(16.dp))
            ZhxErrorBanner(message = state.errorMessage)
        }

        if (state.isRegistered) {
            Spacer(modifier = Modifier.height(16.dp))
            ZhxSuccessBanner(message = stringResource(R.string.register_success))
        }

        Spacer(modifier = Modifier.height(24.dp))

        ZhxPrimaryButton(
            text = stringResource(R.string.action_register),
            onClick = onRegisterClick,
            loading = state.isSubmitting,
            enabled = !state.isRegistered
        )
    }
}
