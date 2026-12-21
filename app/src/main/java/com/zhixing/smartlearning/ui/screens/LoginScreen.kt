package com.zhixing.smartlearning.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.model.UserRole
import com.zhixing.smartlearning.ui.auth.EmailCodeSendState
import com.zhixing.smartlearning.ui.auth.LoginMode
import com.zhixing.smartlearning.ui.auth.LoginPrefill
import com.zhixing.smartlearning.ui.auth.LoginUiState
import com.zhixing.smartlearning.ui.auth.LoginViewModel
import com.zhixing.smartlearning.ui.components.ZhxCodeHelp
import com.zhixing.smartlearning.ui.components.ZhxDecorativeBackground
import com.zhixing.smartlearning.ui.components.ZhxEmailCodeField
import com.zhixing.smartlearning.ui.components.ZhxErrorBanner
import com.zhixing.smartlearning.ui.components.ZhxInfoBanner
import com.zhixing.smartlearning.ui.components.ZhxOutlinedTextField
import com.zhixing.smartlearning.ui.components.ZhxPasswordField
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import com.zhixing.smartlearning.ui.components.ZhxRoleSwitchHint
import com.zhixing.smartlearning.ui.components.ServerSettingsDialog

/**
 * 登录页：白色底 + 浅蓝装饰，整体垂直居中。
 * 支持「账号密码登录」与「邮箱验证码登录」两种方式，状态由 [LoginViewModel] 管理。
 */
@Composable
fun LoginScreen(
    onForgotPasswordClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onLoginSuccess: (UserRole) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = viewModel { LoginViewModel() }
) {
    val state by viewModel.uiState.collectAsState()
    var showServerSettings by remember { mutableStateOf(false) }

    LaunchedEffect(state.loginRole) {
        state.loginRole?.let(onLoginSuccess)
    }

    // 注册成功返回登录页时，预填刚注册的账号（一次性）
    LaunchedEffect(Unit) {
        LoginPrefill.consume()?.let(viewModel::onAccountChange)
    }

    ZhxDecorativeBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 顶部 logo 占位：待提供图片资源后再替换
            Box(modifier = Modifier.size(80.dp))

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.login_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            LoginModeTabs(
                selected = state.mode,
                onSelect = viewModel::onModeChange
            )

            Spacer(modifier = Modifier.height(24.dp))

            when (state.mode) {
                LoginMode.PASSWORD -> PasswordLoginForm(
                    state = state,
                    onAccountChange = viewModel::onAccountChange,
                    onPasswordChange = viewModel::onPasswordChange
                )

                LoginMode.EMAIL_CODE -> EmailCodeLoginForm(
                    state = state,
                    onEmailChange = viewModel::onEmailChange,
                    onEmailCodeChange = viewModel::onEmailCodeChange,
                    onSendEmailCode = viewModel::onSendEmailCode
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 忘记密码入口（两种方式下都保留）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = stringResource(R.string.login_forgot_password),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onForgotPasswordClick)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            ZhxPrimaryButton(
                text = stringResource(R.string.action_login),
                onClick = viewModel::onLoginClick,
                loading = state.isSubmitting
            )

            if (state.errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                ZhxErrorBanner(message = state.errorMessage)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 还没有账号？去注册
            ZhxRoleSwitchHint(
                prefix = stringResource(R.string.login_no_account_prefix),
                actionText = stringResource(R.string.link_go_register),
                onClick = onRegisterClick
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 服务器设置入口：真机连接局域网后端时无需重新打包
            Text(
                text = stringResource(R.string.login_server_settings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showServerSettings = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }

    if (showServerSettings) {
        ServerSettingsDialog(onDismiss = { showServerSettings = false })
    }
}

@Composable
private fun LoginModeTabs(
    selected: LoginMode,
    onSelect: (LoginMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LoginMode.entries.forEach { mode ->
            val selectedTab = mode == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (selectedTab) MaterialTheme.colorScheme.primary else Color.Transparent
                    )
                    .clickable { onSelect(mode) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(
                        if (mode == LoginMode.PASSWORD) {
                            R.string.login_tab_password
                        } else {
                            R.string.login_tab_email_code
                        }
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selectedTab) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun PasswordLoginForm(
    state: LoginUiState,
    onAccountChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit
) {
    ZhxOutlinedTextField(
        value = state.account,
        onValueChange = onAccountChange,
        label = stringResource(R.string.label_login_account),
        enabled = !state.isSubmitting,
        isError = state.accountError != null,
        supportingText = state.accountError,
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
    )

    Spacer(modifier = Modifier.height(16.dp))

    ZhxPasswordField(
        value = state.password,
        onValueChange = onPasswordChange,
        enabled = !state.isSubmitting,
        isError = state.passwordError != null,
        supportingText = state.passwordError
    )
}

@Composable
private fun EmailCodeLoginForm(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onEmailCodeChange: (String) -> Unit,
    onSendEmailCode: () -> Unit
) {
    ZhxOutlinedTextField(
        value = state.email,
        onValueChange = onEmailChange,
        label = stringResource(R.string.label_email),
        enabled = !state.isSubmitting,
        isError = state.emailError != null,
        supportingText = state.emailError,
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Email,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
    )

    Spacer(modifier = Modifier.height(16.dp))

    val codeState = state.emailCodeState
    ZhxEmailCodeField(
        value = state.emailCode,
        onValueChange = onEmailCodeChange,
        onSendClick = onSendEmailCode,
        enabled = !state.isSubmitting,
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
        ZhxInfoBanner(message = stringResource(R.string.send_code_login_info))
    }

    Spacer(modifier = Modifier.height(4.dp))
    ZhxCodeHelp(
        helpLines = listOf(
            stringResource(R.string.code_help_check_email),
            stringResource(R.string.code_help_check_spam),
            stringResource(R.string.code_help_validity),
            stringResource(R.string.code_help_login_tip)
        )
    )
}
