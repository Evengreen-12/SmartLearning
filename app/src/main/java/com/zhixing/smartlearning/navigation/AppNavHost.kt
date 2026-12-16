package com.zhixing.smartlearning.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.model.UserRole
import com.zhixing.smartlearning.data.session.SessionManager
import com.zhixing.smartlearning.ui.screens.ForgotPasswordScreen
import com.zhixing.smartlearning.ui.screens.IdentitySelectScreen
import com.zhixing.smartlearning.ui.screens.LoginScreen
import com.zhixing.smartlearning.ui.screens.SplashScreen
import com.zhixing.smartlearning.ui.screens.StudentRegisterScreen
import com.zhixing.smartlearning.ui.screens.TeacherRegisterScreen
import com.zhixing.smartlearning.ui.student.StudentShell
import com.zhixing.smartlearning.ui.teacher.TeacherShell
import kotlinx.coroutines.launch

/**
 * 应用导航图：由 MainActivity 承载。
 *
 * 跳转关系：
 * - 启动页 -> 登录页（启动页出栈，返回键不会回到启动页）
 * - 应用启动时恢复已有会话，直接进入学生端 / 教师端
 * - 登录成功 -> 依据后端返回 role 进入学生端 / 教师端
 * - 登录页「去注册」-> 身份选择（注册入口）
 * - 登录页「忘记密码」-> 忘记密码页
 * - 身份选择 -> 学生注册 / 教师注册
 * - 学生注册 <-> 教师注册
 * - 注册成功 / 重置密码成功 -> 返回登录页（清掉注册流程页面）
 * - 学生端 / 教师端「退出登录」-> 返回登录页
 */
@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
    sessionManager: SessionManager = AuthServiceLocator.sessionManager
) {
    // 应用启动时检查并恢复已有登录会话
    LaunchedEffect(Unit) {
        sessionManager.load()
        sessionManager.currentSession()?.user?.role?.let { role ->
            navigateToHome(navController, role)
        }
    }

    val scope = rememberCoroutineScope()
    val onLogout: () -> Unit = {
        scope.launch {
            // 无论远端是否撤销成功，本地会话都会被清除
            AuthServiceLocator.authRepository.logout()
            navController.navigate(AuthDestination.Login.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = AuthDestination.Splash.route
    ) {
        composable(AuthDestination.Splash.route) {
            SplashScreen(
                onStartClick = {
                    navController.navigate(AuthDestination.Login.route) {
                        // 启动页只展示一次，跳转后移出返回栈
                        popUpTo(AuthDestination.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(AuthDestination.Login.route) {
            LoginScreen(
                onLoginSuccess = { role -> navigateToHome(navController, role) },
                onForgotPasswordClick = {
                    navController.navigate(AuthDestination.ForgotPassword.route) {
                        launchSingleTop = true
                    }
                },
                onRegisterClick = {
                    navController.navigate(AuthDestination.IdentitySelect.route) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(AuthDestination.ForgotPassword.route) {
            ForgotPasswordScreen(
                onBackToLogin = { navController.popBackStack() },
                // 重置密码成功后回到登录页
                onResetSuccess = {
                    navController.navigate(AuthDestination.Login.route) {
                        popUpTo(AuthDestination.Login.route) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(AuthDestination.IdentitySelect.route) {
            IdentitySelectScreen(
                onBackClick = { navController.popBackStack() },
                onStudentClick = {
                    navController.navigate(AuthDestination.StudentRegister.route)
                },
                onTeacherClick = {
                    navController.navigate(AuthDestination.TeacherRegister.route)
                }
            )
        }

        composable(AuthDestination.StudentRegister.route) {
            StudentRegisterScreen(
                onBackClick = { navController.popBackStack() },
                onGoTeacherRegister = {
                    navController.navigate(AuthDestination.TeacherRegister.route) {
                        launchSingleTop = true
                        // 清掉中间页，回到身份选择之上再进入教师注册
                        popUpTo(AuthDestination.IdentitySelect.route)
                    }
                },
                // 注册成功后回到登录页，清掉注册流程页面
                onRegisterSuccess = {
                    navController.navigate(AuthDestination.Login.route) {
                        popUpTo(AuthDestination.Login.route) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(AuthDestination.TeacherRegister.route) {
            TeacherRegisterScreen(
                onBackClick = { navController.popBackStack() },
                onGoStudentRegister = {
                    navController.navigate(AuthDestination.StudentRegister.route) {
                        launchSingleTop = true
                        // 清掉中间页，回到身份选择之上再进入学生注册
                        popUpTo(AuthDestination.IdentitySelect.route)
                    }
                },
                // 注册成功后回到登录页，清掉注册流程页面
                onRegisterSuccess = {
                    navController.navigate(AuthDestination.Login.route) {
                        popUpTo(AuthDestination.Login.route) { inclusive = false }
                        launchSingleTop = true
                    }
                }
            )
        }

        // 学生端独立导航图（4 个底部 tab + 课程详情 / 视频学习 / 课程讨论 / 帖子详情）
        composable(AuthDestination.StudentHome.route) {
            StudentShell(onLogout = onLogout)
        }

        // 教师端独立导航图（4 个底部 tab）
        composable(AuthDestination.TeacherHome.route) {
            TeacherShell(onLogout = onLogout)
        }
    }
}

/** 依据后端返回的角色进入对应端。 */
private fun navigateToHome(navController: NavHostController, role: UserRole) {
    val route = if (role == UserRole.TEACHER) {
        AuthDestination.TeacherHome.route
    } else {
        AuthDestination.StudentHome.route
    }
    navController.navigate(route) {
        // 清空整个返回栈，避免从首页按返回键回到启动页 / 登录页
        popUpTo(navController.graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
