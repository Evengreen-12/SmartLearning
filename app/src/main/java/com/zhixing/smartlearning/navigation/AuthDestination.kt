package com.zhixing.smartlearning.navigation

/**
 * 认证相关页面的路由常量。
 * 页面间跳转统一引用这里的 route，避免手写字符串出错。
 */
sealed class AuthDestination(val route: String) {
    data object Splash : AuthDestination("splash")
    data object Login : AuthDestination("login")
    data object ForgotPassword : AuthDestination("forgot_password")
    data object IdentitySelect : AuthDestination("identity_select")
    data object StudentRegister : AuthDestination("student_register")
    data object TeacherRegister : AuthDestination("teacher_register")
    data object StudentHome : AuthDestination("student_home")
    data object TeacherHome : AuthDestination("teacher_home")
}
