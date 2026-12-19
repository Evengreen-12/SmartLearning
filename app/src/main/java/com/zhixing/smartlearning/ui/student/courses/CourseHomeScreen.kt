package com.zhixing.smartlearning.ui.student.courses

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R

/**
 * 学生端「课程」Tab：课程广场（发现课程）。
 * 支持按课程名称 / 教师搜索、分类筛选、排序、下拉刷新与分页加载。
 * 「我的课程」已移至学习 Tab 入口，避免重复。
 */
@Composable
fun CourseHomeScreen(
    onCourseClick: (String) -> Unit,
    onNoteClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.course_plaza_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)
        )
        CoursesScreen(
            onCourseClick = onCourseClick,
            modifier = Modifier.weight(1f),
            onNoteClick = onNoteClick
        )
    }
}
