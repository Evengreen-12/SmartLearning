package com.zhixing.smartlearning.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zhixing.smartlearning.ui.screens.IdentitySelectScreen
import com.zhixing.smartlearning.ui.screens.LoginScreen
import com.zhixing.smartlearning.ui.screens.SplashScreen
import com.zhixing.smartlearning.ui.screens.StudentRegisterScreen
import com.zhixing.smartlearning.ui.screens.TeacherRegisterScreen

/**
 * 应用导航图：由 MainActivity 承载。
 *
 * 跳转关系：
 * - 启动页 -> 登录页（启动页出栈，返回键不会回到启动页）
 * - 登录页「去注册」-> 身份选择（注册入口）
 * - 登录页「以教师身份继续」-> 教师注册
 * - 身份选择 -> 学生注册 / 教师注册
 * - 学生注册底部链接 -> 教师注册，教师注册底部链接 -> 学生注册
 */
@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController()
) {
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
                // TODO: 接入登录接口后在此跳转首页
                onLoginClick = {},
                // TODO: 忘记密码流程尚未接入
                onForgotPasswordClick = {},
                onRegisterClick = {
                    navController.navigate(AuthDestination.IdentitySelect.route) {
                        launchSingleTop = true
                    }
                },
                onTeacherContinueClick = {
                    navController.navigate(AuthDestination.TeacherRegister.route) {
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
                // TODO: 接入注册接口后替换为空实现（当前仅 UI）
                onRegisterClick = {}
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
                // TODO: 接入注册接口后替换为空实现（当前仅 UI）
                onRegisterClick = {}
            )
        }
    }
}
