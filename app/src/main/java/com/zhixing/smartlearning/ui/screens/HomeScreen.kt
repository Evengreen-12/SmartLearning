package com.zhixing.smartlearning.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.model.UserRole
import com.zhixing.smartlearning.ui.auth.HomeViewModel
import com.zhixing.smartlearning.ui.components.ZhxDecorativeBackground
import com.zhixing.smartlearning.ui.components.ZhxErrorBanner
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import com.zhixing.smartlearning.ui.components.ZhxUserAvatar
import kotlinx.coroutines.delay

/**
 * 登录成功过渡页：展示用户名、真实身份与退出登录入口，用于认证模块验收。
 * 学生 / 教师共用此页面，标题与图标依据后端返回的角色区分，不开发具体业务模块。
 */
@Composable
fun HomeScreen(
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel { HomeViewModel() }
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.loggedOut) {
        if (state.loggedOut) {
            // 远端撤销失败时给用户留出阅读提示的时间
            if (state.logoutNotice != null) delay(1_500)
            onLogout()
        }
    }

    val isTeacher = state.role == UserRole.TEACHER

    ZhxDecorativeBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ZhxUserAvatar(
                icon = if (isTeacher) Icons.Outlined.Badge else Icons.Outlined.School
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(
                    if (isTeacher) R.string.home_teacher_title else R.string.home_student_title
                ),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.home_welcome),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(28.dp))

            InfoRow(label = stringResource(R.string.home_display_name_label), value = state.displayName)
            InfoRow(label = stringResource(R.string.home_username_label), value = state.username)
            InfoRow(label = stringResource(R.string.home_email_label), value = state.email)
            InfoRow(
                label = stringResource(R.string.home_role_label),
                value = stringResource(
                    if (isTeacher) R.string.identity_teacher else R.string.identity_student
                )
            )

            if (state.logoutNotice != null) {
                Spacer(modifier = Modifier.height(20.dp))
                ZhxErrorBanner(message = state.logoutNotice)
            }

            Spacer(modifier = Modifier.height(36.dp))

            ZhxPrimaryButton(
                text = stringResource(R.string.action_logout),
                onClick = viewModel::logout,
                loading = state.isLoggingOut
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.ifBlank { "—" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
