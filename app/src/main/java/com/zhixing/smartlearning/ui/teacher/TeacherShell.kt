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
import com.zhixing.smartlearning.ui.components.ZhxBottomBar
import com.zhixing.smartlearning.ui.components.ZhxBottomItem

/**
 * 教师端独立导航图：工作台 / 课程 / 教学 / 我的 4 个底部 tab 及对应二级页面。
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
    val courseSubRoutes = setOf(
        TeacherDestination.CourseManageDetail.route,
        TeacherDestination.MaterialManage.route
    )
    val teachingSubRoutes = setOf(
        TeacherDestination.QuestionBank.route,
        TeacherDestination.ExamManage.route,
        TeacherDestination.StudentProgress.route,
        TeacherDestination.LiveManage.route,
        TeacherDestination.LiveStart.route,
        TeacherDestination.DiscussionManage.route,
        TeacherDestination.AnnouncementManage.route,
        TeacherDestination.CheckinManage.route
    )
    val selectedRoute = when {
        currentRoute in courseSubRoutes -> TeacherDestination.Courses.route
        currentRoute in teachingSubRoutes -> TeacherDestination.Teaching.route
        else -> currentRoute
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            ZhxBottomBar(
                items = tabs,
                selectedRoute = selectedRoute,
                onItemClick = { item -> navigateToTab(item.route) }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TeacherDestination.Workbench.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // T01 工作台
            composable(TeacherDestination.Workbench.route) {
                TeacherWorkbenchScreen(
                    onOpenCourses = { navigateToTab(TeacherDestination.Courses.route) },
                    onOpenStudents = { navController.navigate(TeacherDestination.StudentProgress.route) },
                    onOpenExams = { navController.navigate(TeacherDestination.ExamManage.route) },
                    onOpenLive = { navController.navigate(TeacherDestination.LiveManage.route) },
                    onOpenDiscussions = { navController.navigate(TeacherDestination.DiscussionManage.route) },
                    onOpenCourseManage = { courseId ->
                        navController.navigate(TeacherDestination.CourseManageDetail.createRoute(courseId))
                    },
                    onCreateCourse = { navigateToTab(TeacherDestination.Courses.route) },
                    onCreateExam = { navController.navigate(TeacherDestination.ExamManage.route) },
                    onCreateLive = { navController.navigate(TeacherDestination.LiveManage.route) }
                )
            }

            // T02 课程管理
            composable(TeacherDestination.Courses.route) {
                TeacherCoursesScreen(
                    onOpenCourse = { courseId ->
                        navController.navigate(TeacherDestination.CourseManageDetail.createRoute(courseId))
                    }
                )
            }

            // T03 章节管理
            composable(
                route = TeacherDestination.CourseManageDetail.route,
                arguments = listOf(
                    navArgument(TeacherDestination.ARG_COURSE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments
                    ?.getString(TeacherDestination.ARG_COURSE_ID)
                    .orEmpty()
                TeacherChapterScreen(
                    courseId = courseId,
                    onBack = { navController.popBackStack() },
                    onOpenLessonMaterials = { cid, chapterId, lessonId ->
                        navController.navigate(
                            TeacherDestination.MaterialManage.createRoute(cid, chapterId, lessonId)
                        )
                    }
                )
            }

            // T04 资料管理
            composable(
                route = TeacherDestination.MaterialManage.route,
                arguments = listOf(
                    navArgument(TeacherDestination.ARG_COURSE_ID) { type = NavType.StringType },
                    navArgument(TeacherDestination.ARG_CHAPTER_ID) { type = NavType.StringType },
                    navArgument(TeacherDestination.ARG_LESSON_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments?.getString(TeacherDestination.ARG_COURSE_ID).orEmpty()
                val chapterId = entry.arguments?.getString(TeacherDestination.ARG_CHAPTER_ID).orEmpty()
                val lessonId = entry.arguments?.getString(TeacherDestination.ARG_LESSON_ID).orEmpty()
                TeacherMaterialScreen(
                    courseId = courseId,
                    chapterId = chapterId,
                    lessonId = lessonId,
                    onBack = { navController.popBackStack() }
                )
            }

            // 教学管理入口
            composable(TeacherDestination.Teaching.route) {
                TeacherTeachingScreen(
                    onOpenQuestions = { navController.navigate(TeacherDestination.QuestionBank.route) },
                    onOpenExams = { navController.navigate(TeacherDestination.ExamManage.route) },
                    onOpenStudents = { navController.navigate(TeacherDestination.StudentProgress.route) },
                    onOpenDiscussions = { navController.navigate(TeacherDestination.DiscussionManage.route) },
                    onOpenLive = { navController.navigate(TeacherDestination.LiveManage.route) },
                    onOpenAnnouncements = {
                        navController.navigate(TeacherDestination.AnnouncementManage.route)
                    },
                    onOpenCheckins = {
                        navController.navigate(TeacherDestination.CheckinManage.route)
                    }
                )
            }

            // T05 题库管理
            composable(TeacherDestination.QuestionBank.route) {
                TeacherQuestionBankScreen(onBack = { navController.popBackStack() })
            }

            // T06 考试管理
            composable(TeacherDestination.ExamManage.route) {
                TeacherExamManageScreen(onBack = { navController.popBackStack() })
            }

            // T07 学生学习情况
            composable(TeacherDestination.StudentProgress.route) {
                TeacherStudentsScreen(onBack = { navController.popBackStack() })
            }

            // T08 直播管理
            composable(TeacherDestination.LiveManage.route) {
                TeacherLiveManageScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLiveStart = { liveId ->
                        navController.navigate(TeacherDestination.LiveStart.createRoute(liveId))
                    }
                )
            }

            // 教师直播开播页
            composable(
                route = TeacherDestination.LiveStart.route,
                arguments = listOf(
                    navArgument(TeacherDestination.ARG_LIVE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val liveId = entry.arguments
                    ?.getString(TeacherDestination.ARG_LIVE_ID)
                    .orEmpty()
                TeacherLiveStartScreen(
                    liveId = liveId,
                    onBack = { navController.popBackStack() }
                )
            }

            // T09 讨论管理
            composable(TeacherDestination.AnnouncementManage.route) {
                TeacherAnnouncementScreen(onBack = { navController.popBackStack() })
            }

            composable(TeacherDestination.CheckinManage.route) {
                TeacherCheckinScreen(onBack = { navController.popBackStack() })
            }

            composable(TeacherDestination.DiscussionManage.route) {
                TeacherDiscussionManageScreen(onBack = { navController.popBackStack() })
            }

            // T10 教师中心
            composable(TeacherDestination.Profile.route) {
                TeacherCenterScreen(onLogout = onLogout)
            }
        }
    }
}
