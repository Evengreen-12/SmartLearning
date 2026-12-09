package com.zhixing.smartlearning.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zhixing.smartlearning.ui.screens.IdentitySelectScreen
import com.zhixing.smartlearning.ui.screens.StudentRegisterScreen
import com.zhixing.smartlearning.ui.screens.TeacherRegisterScreen

/**
 * 应用导航图：由 MainActivity 承载。
 *
 * 跳转关系：
 * - 身份选择 -> 学生注册 / 教师注册
 * - 学生注册底部链接 -> 教师注册
 * - 教师注册底部链接 -> 学生注册
 * 身份切换时先回到身份选择页，避免注册页在返回栈中反复堆叠。
 */
@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = AuthDestination.IdentitySelect.route
    ) {
        composable(AuthDestination.IdentitySelect.route) {
            IdentitySelectScreen(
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
