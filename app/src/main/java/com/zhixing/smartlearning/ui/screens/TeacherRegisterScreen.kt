package com.zhixing.smartlearning.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.model.UserRole
import com.zhixing.smartlearning.ui.auth.RegisterViewModel
import kotlinx.coroutines.delay
import com.zhixing.smartlearning.ui.components.ZhxDecorativeBackground
import com.zhixing.smartlearning.ui.components.ZhxRegisterHeader
import com.zhixing.smartlearning.ui.components.ZhxRoleSwitchHint

/**
 * 页面 3：教师注册页。
 * 与学生注册共用表单和校验规则，仅角色为 [UserRole.TEACHER]，
 * 不需要教师邀请码。
 */
@Composable
fun TeacherRegisterScreen(
    onBackClick: () -> Unit,
    onGoStudentRegister: () -> Unit,
    onRegisterSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RegisterViewModel = viewModel { RegisterViewModel(UserRole.TEACHER) }
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.isRegistered) {
        if (state.isRegistered) {
            // 让用户看到「注册成功」提示后再返回登录页
            delay(1_500)
            onRegisterSuccess()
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

            // 返回身份选择页
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 头像 + 标题
            ZhxRegisterHeader(
                title = stringResource(R.string.teacher_register_title),
                subtitle = stringResource(R.string.teacher_register_subtitle),
                avatarIcon = Icons.Outlined.Badge
            )

            Spacer(modifier = Modifier.height(36.dp))

            RegisterFormContent(
                state = state,
                onUsernameChange = viewModel::onUsernameChange,
                onDisplayNameChange = viewModel::onDisplayNameChange,
                onEmailChange = viewModel::onEmailChange,
                onEmailCodeChange = viewModel::onEmailCodeChange,
                onSendEmailCode = viewModel::onSendEmailCode,
                onPasswordChange = viewModel::onPasswordChange,
                onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
                onRegisterClick = viewModel::onRegisterClick
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 切换到学生注册
            ZhxRoleSwitchHint(
                prefix = stringResource(R.string.teacher_to_student_prefix),
                actionText = stringResource(R.string.link_click_here),
                onClick = onGoStudentRegister
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
