package com.zhixing.smartlearning.ui.teacher

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.navigation.TeacherDestination
import com.zhixing.smartlearning.ui.components.FeaturePlaceholderScreen
import com.zhixing.smartlearning.ui.components.LogoutPlaceholderScreen
import com.zhixing.smartlearning.ui.components.ResourceDetailPlaceholder
import com.zhixing.smartlearning.ui.components.ZhxBottomBar
import com.zhixing.smartlearning.ui.components.ZhxBottomItem

/**
 * 教师端独立导航图：4 个底部 tab + 各 tab 下的二级页面。
 * 由根导航在登录成功且角色为教师时进入。
 *
 * 注意：前端隐藏无权入口仅用于体验控制，教师管理相关的数据与操作
 * 必须由后端校验教师角色与资源归属，不能依赖前端是否展示入口。
 */
@Composable
fun TeacherShell(onLogout: () -> Unit) {
    val navController = rememberNavController()

    val tabs = listOf(
        ZhxBottomItem(TeacherDestination.Workbench.route, stringResource(R.string.teacher_tab_workbench), Icons.Outlined.Dashboard),
        ZhxBottomItem(TeacherDestination.Courses.route, stringResource(R.string.teacher_tab_courses), Icons.Outlined.School),
        ZhxBottomItem(TeacherDestination.Teaching.route, stringResource(R.string.teacher_tab_teaching), Icons.Outlined.Groups),
        ZhxBottomItem(TeacherDestination.Profile.route, stringResource(R.string.teacher_tab_profile), Icons.Outlined.Person)
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    // 课程管理详情是「课程」tab 下的页面，底部导航保持高亮「课程」
    val selectedRoute = if (currentRoute == TeacherDestination.CourseManageDetail.route) {
        TeacherDestination.Courses.route
    } else {
        currentRoute
    }

    Scaffold(
        bottomBar = {
            ZhxBottomBar(
                items = tabs,
                selectedRoute = selectedRoute,
                onItemClick = { item ->
                    navController.navigate(item.route) {
                        // 切换 tab 时保存 / 恢复各 tab 状态，且不堆叠返回栈
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TeacherDestination.Workbench.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // 工作台：教学概览、课程 / 考试 / 直播快捷入口
            composable(TeacherDestination.Workbench.route) {
                FeaturePlaceholderScreen(
                    title = stringResource(R.string.teacher_tab_workbench),
                    features = listOf(
                        stringResource(R.string.teacher_workbench_overview),
                        stringResource(R.string.teacher_workbench_quick)
                    )
                )
            }

            // 课程：课程管理、创建课程、章节、资料管理
            composable(TeacherDestination.Courses.route) {
                FeaturePlaceholderScreen(
                    title = stringResource(R.string.teacher_tab_courses),
                    features = listOf(
                        stringResource(R.string.teacher_courses_manage),
                        stringResource(R.string.teacher_courses_create),
                        stringResource(R.string.teacher_courses_chapters),
                        stringResource(R.string.teacher_courses_materials)
                    ),
                    actionLabel = stringResource(R.string.action_view_sample_manage),
                    onAction = {
                        // 列表 -> 详情传稳定资源 ID（示例），禁止使用列表下标
                        navController.navigate(
                            TeacherDestination.CourseManageDetail.createRoute(DEMO_COURSE_ID)
                        )
                    }
                )
            }

            // 教学：题库、考试、学生学习情况、讨论区、直播管理
            composable(TeacherDestination.Teaching.route) {
                FeaturePlaceholderScreen(
                    title = stringResource(R.string.teacher_tab_teaching),
                    features = listOf(
                        stringResource(R.string.teacher_teaching_question_bank),
                        stringResource(R.string.teacher_teaching_exam),
                        stringResource(R.string.teacher_teaching_students),
                        stringResource(R.string.teacher_teaching_discussion),
                        stringResource(R.string.teacher_teaching_live)
                    )
                )
            }

            // 我的：教师中心、资料设置、退出登录
            composable(TeacherDestination.Profile.route) {
                LogoutPlaceholderScreen(
                    title = stringResource(R.string.teacher_tab_profile),
                    features = listOf(
                        stringResource(R.string.teacher_profile_center),
                        stringResource(R.string.teacher_profile_settings)
                    ),
                    onLogout = onLogout
                )
            }

            // 课程管理详情：路径参数为稳定课程 ID
            composable(
                route = TeacherDestination.CourseManageDetail.route,
                arguments = listOf(
                    navArgument(TeacherDestination.ARG_COURSE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                ResourceDetailPlaceholder(
                    title = stringResource(R.string.title_course_manage),
                    resourceId = entry.arguments
                        ?.getString(TeacherDestination.ARG_COURSE_ID)
                        .orEmpty(),
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

/** 演示用的稳定课程 ID，后续由真实课程列表数据提供 */
private const val DEMO_COURSE_ID = "course-2001"
