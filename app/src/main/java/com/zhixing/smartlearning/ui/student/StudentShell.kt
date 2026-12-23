package com.zhixing.smartlearning.ui.student

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.repository.CourseRepository
import com.zhixing.smartlearning.navigation.StudentDestination
import com.zhixing.smartlearning.ui.student.course.AiAssistantScreen
import com.zhixing.smartlearning.ui.components.FeaturePlaceholderScreen
import com.zhixing.smartlearning.ui.components.ZhxBottomBar
import com.zhixing.smartlearning.ui.components.ZhxBottomItem
import com.zhixing.smartlearning.ui.student.analytics.AnalyticsOverviewScreen
import com.zhixing.smartlearning.ui.student.analytics.CourseAnalyticsScreen
import com.zhixing.smartlearning.ui.student.analytics.LearningFootprintScreen
import com.zhixing.smartlearning.ui.student.course.CourseDetailScreen
import com.zhixing.smartlearning.ui.student.course.CourseMoreScreen
import com.zhixing.smartlearning.ui.student.course.DiscussionDetailScreen
import com.zhixing.smartlearning.ui.student.course.DiscussionScreen
import com.zhixing.smartlearning.ui.student.course.VideoLessonScreen
import com.zhixing.smartlearning.ui.student.community.NoteDetailScreen
import com.zhixing.smartlearning.ui.student.community.NotePublishScreen
import com.zhixing.smartlearning.ui.student.courses.CourseHomeScreen
import com.zhixing.smartlearning.ui.student.courses.MyCoursesScreen
import com.zhixing.smartlearning.ui.student.home.AnnouncementDetailScreen
import com.zhixing.smartlearning.ui.student.home.AnnouncementListScreen
import com.zhixing.smartlearning.ui.student.home.StudentHomeScreen
import com.zhixing.smartlearning.ui.student.home.TaskDetailScreen
import com.zhixing.smartlearning.ui.student.home.TodoListScreen
import com.zhixing.smartlearning.data.model.ExamInfo
import com.zhixing.smartlearning.data.model.ExamStatus
import com.zhixing.smartlearning.ui.student.profile.AssetPostDetailScreen
import com.zhixing.smartlearning.ui.student.profile.LearningAssetsScreen
import com.zhixing.smartlearning.ui.student.profile.ProfileEditScreen
import com.zhixing.smartlearning.ui.student.profile.ProfileScreen
import com.zhixing.smartlearning.ui.student.profile.OrderListScreen
import com.zhixing.smartlearning.ui.student.profile.SettingsScreen
import com.zhixing.smartlearning.ui.student.study.ExamIntroScreen
import com.zhixing.smartlearning.ui.student.study.ExamListScreen
import com.zhixing.smartlearning.ui.student.study.ExamResultScreen
import com.zhixing.smartlearning.ui.student.study.ExamTakingScreen
import com.zhixing.smartlearning.ui.student.study.LiveClassScreen
import com.zhixing.smartlearning.ui.student.study.LiveWatchScreen
import com.zhixing.smartlearning.ui.student.study.ScoreCenterScreen
import com.zhixing.smartlearning.ui.student.study.StudentCheckinScreen
import com.zhixing.smartlearning.ui.student.study.StudyScreen
import com.zhixing.smartlearning.ui.student.study.WrongAnswersScreen

/**
 * 学生端独立导航图：4 个底部 tab + 各 tab 下的二级页面。
 * 二级页（详情 / 播放 / 讨论 / AI）隐藏底部导航。
 * 由根导航在登录成功且角色为学生时进入。
 */
@Composable
fun StudentShell(onLogout: () -> Unit) {
    val navController = rememberNavController()

    // 进入学生端后预取课程分类与课程，供详情 / 讨论页同步展示课程标题
    LaunchedEffect(Unit) {
        CourseRepository.prefetch()
    }

    val tabs = listOf(
        ZhxBottomItem(StudentDestination.Home.route, stringResource(R.string.student_tab_home), Icons.Outlined.Home),
        ZhxBottomItem(StudentDestination.Courses.route, stringResource(R.string.student_tab_courses), Icons.Outlined.School),
        ZhxBottomItem(StudentDestination.Study.route, stringResource(R.string.student_tab_study), Icons.Outlined.AutoStories),
        ZhxBottomItem(StudentDestination.Profile.route, stringResource(R.string.student_tab_profile), Icons.Outlined.Person)
    )

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = tabs.any { it.route == currentRoute }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            // 切换 tab 时保存 / 恢复各 tab 状态，且不堆叠返回栈
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                ZhxBottomBar(
                    items = tabs,
                    selectedRoute = currentRoute,
                    onItemClick = { item ->
                        navController.navigate(item.route) {
                            // 切换 tab 时保存 / 恢复各 tab 状态，且不堆叠返回栈
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = StudentDestination.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // 首页：问候栏、学习统计、继续学习、学习待办、最新公告、猜你喜欢
            composable(StudentDestination.Home.route) {
                StudentHomeScreen(
                    onOpenVideo = { cid, lessonId ->
                        navController.navigate(
                            StudentDestination.VideoLesson.createRoute(cid, lessonId)
                        )
                    },
                    onOpenTask = { taskId ->
                        navController.navigate(StudentDestination.TaskDetail.createRoute(taskId))
                    },
                    onOpenAllTasks = {
                        navController.navigate(StudentDestination.TodoList.route)
                    },
                    onOpenAnnouncement = { announcementId ->
                        navController.navigate(
                            StudentDestination.AnnouncementDetail.createRoute(announcementId)
                        )
                    },
                    onOpenAllAnnouncements = {
                        navController.navigate(StudentDestination.AnnouncementList.route)
                    },
                    onOpenCourse = { courseId ->
                        navController.navigate(
                            StudentDestination.CourseDetail.createRoute(courseId)
                        )
                    },
                    onOpenCourses = { navigateToTab(StudentDestination.Courses.route) },
                    onOpenStudy = { navigateToTab(StudentDestination.Study.route) },

                    // 调用回调函数，AI 助手，将课程ID传入跳转到AiAssistantScreen
                    onOpenAiAssistant = { cid ->
                        navController.navigate(StudentDestination.AiAssistant.createRoute(cid))
                    }
                )
            }

            // 学习待办列表
            composable(StudentDestination.TodoList.route) {
                TodoListScreen(
                    onBack = { navController.popBackStack() },
                    onOpenTask = { taskId ->
                        navController.navigate(StudentDestination.TaskDetail.createRoute(taskId))
                    }
                )
            }

            // 待办详情
            composable(
                route = StudentDestination.TaskDetail.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_TASK_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val taskId = entry.arguments
                    ?.getString(StudentDestination.ARG_TASK_ID)
                    .orEmpty()
                TaskDetailScreen(
                    taskId = taskId,
                    onBack = { navController.popBackStack() },
                    onOpenVideo = { cid, lessonId ->
                        navController.navigate(
                            StudentDestination.VideoLesson.createRoute(cid, lessonId)
                        )
                    },
                    onOpenExam = { examId ->
                        navController.navigate(
                            StudentDestination.StudyExamIntro.createRoute(examId)
                        )
                    }
                )
            }

            // 全部公告
            composable(StudentDestination.AnnouncementList.route) {
                AnnouncementListScreen(
                    onBack = { navController.popBackStack() },
                    onOpenAnnouncement = { announcementId ->
                        navController.navigate(
                            StudentDestination.AnnouncementDetail.createRoute(announcementId)
                        )
                    }
                )
            }

            // 公告详情
            composable(
                route = StudentDestination.AnnouncementDetail.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_ANNOUNCEMENT_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val announcementId = entry.arguments
                    ?.getString(StudentDestination.ARG_ANNOUNCEMENT_ID)
                    .orEmpty()
                AnnouncementDetailScreen(
                    announcementId = announcementId,
                    onBack = { navController.popBackStack() }
                )
            }

            // 课程：我的课程 / 发现课程
            composable(StudentDestination.Courses.route) {
                CourseHomeScreen(
                    onCourseClick = { courseId ->
                        // 列表 -> 详情传稳定课程 ID，禁止使用列表下标
                        navController.navigate(
                            StudentDestination.CourseDetail.createRoute(courseId)
                        )
                    },
                    onNoteClick = { noteId ->
                        navController.navigate(StudentDestination.NoteDetail.createRoute(noteId))
                    }
                )
            }

            // 学习：学习概览、本周目标、课程入口、考试 / 成绩 / 错题 / 直播工具
            composable(StudentDestination.Study.route) {
                StudyScreen(
                    onOpenMyCourses = {
                        navController.navigate(StudentDestination.MyCourses.route)
                    },
                    onOpenCourse = { courseId ->
                        navController.navigate(
                            StudentDestination.CourseDetail.createRoute(courseId)
                        )
                    },
                    onOpenExams = { navController.navigate(StudentDestination.StudyExams.route) },
                    onOpenScores = { navController.navigate(StudentDestination.StudyScores.route) },
                    onOpenWrongAnswers = {
                        navController.navigate(StudentDestination.StudyWrongAnswers.route)
                    },
                    onOpenLive = { navController.navigate(StudentDestination.StudyLive.route) },
                    onOpenCheckins = { navController.navigate(StudentDestination.Checkins.route) }
                )
            }

            // 我的课程（从学习中心进入）
            composable(StudentDestination.MyCourses.route) {
                MyCoursesScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCourse = { courseId ->
                        navController.navigate(
                            StudentDestination.CourseDetail.createRoute(courseId)
                        )
                    },
                    onGoDiscover = { navigateToTab(StudentDestination.Courses.route) }
                )
            }

            // 在线考试列表
            composable(StudentDestination.StudyExams.route) {
                ExamListScreen(
                    onBack = { navController.popBackStack() },
                    onOpenExam = { exam ->
                        // 有进行中的答卷直接续考，其余先看考前须知
                        if (exam.status == ExamStatus.IN_PROGRESS) {
                            navController.navigate(
                                StudentDestination.StudyExamTaking.createRoute(exam.id)
                            )
                        } else {
                            navController.navigate(
                                StudentDestination.StudyExamIntro.createRoute(exam.id)
                            )
                        }
                    },
                    onOpenScores = {
                        navController.navigate(StudentDestination.StudyScores.route)
                    }
                )
            }

            // 考前确认
            composable(
                route = StudentDestination.StudyExamIntro.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_EXAM_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val examId = entry.arguments
                    ?.getString(StudentDestination.ARG_EXAM_ID)
                    .orEmpty()
                ExamIntroScreen(
                    examId = examId,
                    onBack = { navController.popBackStack() },
                    onStartExam = {
                        navController.navigate(
                            StudentDestination.StudyExamTaking.createRoute(examId)
                        ) {
                            popUpTo(StudentDestination.StudyExamIntro.route) { inclusive = true }
                        }
                    }
                )
            }

            // 在线考试答题
            composable(
                route = StudentDestination.StudyExamTaking.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_EXAM_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val examId = entry.arguments
                    ?.getString(StudentDestination.ARG_EXAM_ID)
                    .orEmpty()
                ExamTakingScreen(
                    examId = examId,
                    onBack = { navController.popBackStack() },
                    onFinished = { attemptId ->
                        // 交卷成功直接进入成绩详情报告（未发布的正式卷会显示待批阅说明）
                        navController.navigate(
                            StudentDestination.StudyExamResult.createRoute(attemptId)
                        ) {
                            popUpTo(StudentDestination.StudyExams.route)
                        }
                    }
                )
            }

            // 成绩详情报告（逐题解析）
            composable(
                route = StudentDestination.StudyExamResult.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_ATTEMPT_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val attemptId = entry.arguments
                    ?.getString(StudentDestination.ARG_ATTEMPT_ID)
                    .orEmpty()
                ExamResultScreen(
                    attemptId = attemptId,
                    onBack = { navController.popBackStack() },
                    onOpenScores = {
                        navController.navigate(StudentDestination.StudyScores.route) {
                            popUpTo(StudentDestination.StudyExams.route)
                        }
                    }
                )
            }

            // 成绩中心
            composable(StudentDestination.StudyScores.route) {
                ScoreCenterScreen(
                    onBack = { navController.popBackStack() },
                    onOpenResult = { attemptId ->
                        navController.navigate(
                            StudentDestination.StudyExamResult.createRoute(attemptId)
                        )
                    }
                )
            }

            // 错题中心
            composable(StudentDestination.StudyWrongAnswers.route) {
                WrongAnswersScreen(onBack = { navController.popBackStack() })
            }

            // 直播课堂
            // 课堂签到
            composable(StudentDestination.Checkins.route) {
                StudentCheckinScreen(onBack = { navController.popBackStack() })
            }

            composable(StudentDestination.StudyLive.route) {
                LiveClassScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLive = { liveId ->
                        navController.navigate(StudentDestination.LiveWatch.createRoute(liveId))
                    }
                )
            }

            // 直播观看
            composable(
                route = StudentDestination.LiveWatch.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_LIVE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val liveId = entry.arguments
                    ?.getString(StudentDestination.ARG_LIVE_ID)
                    .orEmpty()
                LiveWatchScreen(
                    liveId = liveId,
                    onBack = { navController.popBackStack() }
                )
            }

            // 我的：个人中心
            composable(StudentDestination.Profile.route) {
                ProfileScreen(
                    onOpenEdit = {
                        navController.navigate(StudentDestination.ProfileEdit.route)
                    },
                    onOpenAssets = { tab ->
                        navController.navigate(StudentDestination.LearningAssets.createRoute(tab))
                    },
                    onOpenAnalytics = {
                        navController.navigate(StudentDestination.AnalyticsOverview.route)
                    },
                    onOpenSettings = {
                        navController.navigate(StudentDestination.Settings.route)
                    },
                    onOpenOrders = {
                        navController.navigate(StudentDestination.Orders.route)
                    }
                )
            }

            // 个人资料编辑
            composable(StudentDestination.ProfileEdit.route) {
                ProfileEditScreen(onBack = { navController.popBackStack() })
            }

            // 个人学习资产：收藏 / 笔记 / 我的帖子
            composable(
                route = StudentDestination.LearningAssets.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_ASSET_TAB) { type = NavType.IntType }
                )
            ) { entry ->
                val tab = entry.arguments?.getInt(StudentDestination.ARG_ASSET_TAB) ?: 0
                LearningAssetsScreen(
                    initialTab = tab,
                    onBack = { navController.popBackStack() },
                    onOpenCourse = { courseId ->
                        navController.navigate(
                            StudentDestination.CourseDetail.createRoute(courseId)
                        )
                    },
                    onOpenPost = { postId ->
                        navController.navigate(StudentDestination.AssetPostDetail.createRoute(postId))
                    },
                    onPublishNote = {
                        navController.navigate(StudentDestination.NotePublish.route)
                    }
                )
            }

            // 个人帖子详情
            composable(
                route = StudentDestination.AssetPostDetail.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_POST_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val postId = entry.arguments
                    ?.getString(StudentDestination.ARG_POST_ID)
                    .orEmpty()
                AssetPostDetailScreen(
                    postId = postId,
                    onBack = { navController.popBackStack() }
                )
            }

            // 设置与账号安全
            composable(StudentDestination.Settings.route) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onLogout = onLogout
                )
            }

            // 购买记录
            composable(StudentDestination.Orders.route) {
                OrderListScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCourse = { courseId ->
                        navController.navigate(
                            StudentDestination.CourseDetail.createRoute(courseId)
                        )
                    }
                )
            }

            // 发布学习种草笔记（需注册在参数路由之前）
            composable(StudentDestination.NotePublish.route) {
                NotePublishScreen(
                    onBack = { navController.popBackStack() },
                    onPublished = { navController.popBackStack() }
                )
            }

            // 种草笔记详情
            composable(
                route = StudentDestination.NoteDetail.route,
                arguments = listOf(
                    navArgument("noteId") { type = NavType.StringType }
                )
            ) { entry ->
                val noteId = entry.arguments?.getString("noteId").orEmpty()
                NoteDetailScreen(
                    noteId = noteId,
                    onBack = { navController.popBackStack() },
                    onOpenCourse = { courseId ->
                        navController.navigate(
                            StudentDestination.CourseDetail.createRoute(courseId)
                        )
                    }
                )
            }

            // 学情总览（S28）
            composable(StudentDestination.AnalyticsOverview.route) {
                AnalyticsOverviewScreen(
                    onBack = { navController.popBackStack() },
                    onOpenCourseAnalytics = { courseId ->
                        navController.navigate(
                            StudentDestination.CourseAnalytics.createRoute(courseId)
                        )
                    },
                    onOpenFootprint = {
                        navController.navigate(StudentDestination.LearningFootprint.route)
                    },
                    onOpenScores = {
                        navController.navigate(StudentDestination.StudyScores.route)
                    },
                    onOpenWrongAnswers = {
                        navController.navigate(StudentDestination.StudyWrongAnswers.route)
                    }
                )
            }

            // 学习足迹与时长统计（S29）
            composable(StudentDestination.LearningFootprint.route) {
                LearningFootprintScreen(
                    onBack = { navController.popBackStack() },
                    onOpenLesson = { cid, lessonId ->
                        navController.navigate(
                            StudentDestination.VideoLesson.createRoute(cid, lessonId)
                        )
                    },
                    onOpenCourseAnalytics = { courseId ->
                        navController.navigate(
                            StudentDestination.CourseAnalytics.createRoute(courseId)
                        )
                    }
                )
            }

            // 单门课程学情（S30）
            composable(
                route = StudentDestination.CourseAnalytics.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_COURSE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments
                    ?.getString(StudentDestination.ARG_COURSE_ID)
                    .orEmpty()
                CourseAnalyticsScreen(
                    courseId = courseId,
                    onBack = { navController.popBackStack() },
                    onOpenLesson = { cid, lessonId ->
                        navController.navigate(
                            StudentDestination.VideoLesson.createRoute(cid, lessonId)
                        )
                    }
                )
            }

            // 课程详情
            composable(
                route = StudentDestination.CourseDetail.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_COURSE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments
                    ?.getString(StudentDestination.ARG_COURSE_ID)
                    .orEmpty()
                CourseDetailScreen(
                    courseId = courseId,
                    onBack = { navController.popBackStack() },
                    onLessonClick = { cid, lessonId ->
                        navController.navigate(
                            StudentDestination.VideoLesson.createRoute(cid, lessonId)
                        )
                    },
                    onOpenMore = { cid ->
                        navController.navigate(StudentDestination.CourseMore.createRoute(cid))
                    },
                    onOpenAiAssistant = { cid ->
                        navController.navigate(StudentDestination.AiAssistant.createRoute(cid))
                    }
                )
            }

            // 课程更多：讨论 / 作业 / 考试
            composable(
                route = StudentDestination.CourseMore.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_COURSE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments
                    ?.getString(StudentDestination.ARG_COURSE_ID)
                    .orEmpty()
                CourseMoreScreen(
                    courseId = courseId,
                    onBack = { navController.popBackStack() },
                    onOpenDiscussion = { cid, discussionId ->
                        navController.navigate(
                            StudentDestination.DiscussionDetail.createRoute(cid, discussionId)
                        )
                    },
                    onOpenDiscussionList = { cid ->
                        navController.navigate(StudentDestination.Discussion.createRoute(cid))
                    },
                    onOpenTask = { taskId ->
                        navController.navigate(StudentDestination.TaskDetail.createRoute(taskId))
                    }
                )
            }

            // 视频学习
            composable(
                route = StudentDestination.VideoLesson.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_COURSE_ID) { type = NavType.StringType },
                    navArgument(StudentDestination.ARG_LESSON_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments
                    ?.getString(StudentDestination.ARG_COURSE_ID)
                    .orEmpty()
                val lessonId = entry.arguments
                    ?.getString(StudentDestination.ARG_LESSON_ID)
                    .orEmpty()
                VideoLessonScreen(
                    courseId = courseId,
                    lessonId = lessonId,
                    onBack = { navController.popBackStack() },
                    onOpenLesson = { cid, lid ->
                        navController.navigate(
                            StudentDestination.VideoLesson.createRoute(cid, lid)
                        ) {
                            // 保持详情页在栈底，返回时回到课程详情
                            popUpTo(StudentDestination.CourseDetail.route)
                            launchSingleTop = true
                        }
                    },
                    onOpenAiAssistant = { cid ->
                        navController.navigate(StudentDestination.AiAssistant.createRoute(cid))
                    },
                    onOpenPublishNote = {
                        navController.navigate(StudentDestination.NotePublish.route)
                    }
                )
            }

            // 课程讨论
            composable(
                route = StudentDestination.Discussion.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_COURSE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments
                    ?.getString(StudentDestination.ARG_COURSE_ID)
                    .orEmpty()
                DiscussionScreen(
                    courseId = courseId,
                    onBack = { navController.popBackStack() },
                    onOpenDiscussion = { cid, discussionId ->
                        navController.navigate(
                            StudentDestination.DiscussionDetail.createRoute(cid, discussionId)
                        )
                    }
                )
            }

            // 帖子详情
            composable(
                route = StudentDestination.DiscussionDetail.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_COURSE_ID) { type = NavType.StringType },
                    navArgument(StudentDestination.ARG_DISCUSSION_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments
                    ?.getString(StudentDestination.ARG_COURSE_ID)
                    .orEmpty()
                val discussionId = entry.arguments
                    ?.getString(StudentDestination.ARG_DISCUSSION_ID)
                    .orEmpty()
                DiscussionDetailScreen(
                    courseId = courseId,
                    discussionId = discussionId,
                    onBack = { navController.popBackStack() }
                )
            }

            // AI 课程助教
            composable(
                route = StudentDestination.AiAssistant.route,
                arguments = listOf(
                    navArgument(StudentDestination.ARG_COURSE_ID) { type = NavType.StringType }
                )
            ) { entry ->
                val courseId = entry.arguments
                    ?.getString(StudentDestination.ARG_COURSE_ID)
                    .orEmpty()
                AiAssistantScreen(
                    courseId = courseId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
