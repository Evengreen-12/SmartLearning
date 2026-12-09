package com.zhixing.smartlearning.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.ui.components.ZhxDecorativeBackground
import com.zhixing.smartlearning.ui.components.ZhxIdentityCard

/**
 * 页面 1：身份选择页。
 * 只负责展示并回调用户选择，具体跳转逻辑由 AppNavHost 处理。
 */
@Composable
fun IdentitySelectScreen(
    onBackClick: () -> Unit,
    onStudentClick: () -> Unit,
    onTeacherClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ZhxDecorativeBackground(modifier = modifier) {
        // 左上角返回登录页
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.identity_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.identity_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(40.dp))

            // 学生卡片
            ZhxIdentityCard(
                title = stringResource(R.string.identity_student),
                subtitle = stringResource(R.string.identity_student_desc),
                icon = Icons.Outlined.School,
                onClick = onStudentClick
            )
            Spacer(modifier = Modifier.height(16.dp))
            // 教师卡片
            ZhxIdentityCard(
                title = stringResource(R.string.identity_teacher),
                subtitle = stringResource(R.string.identity_teacher_desc),
                icon = Icons.Outlined.Badge,
                onClick = onTeacherClick
            )
        }
    }
}
