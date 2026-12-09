package com.zhixing.smartlearning.navigation

/**
 * 注册流程的路由常量。
 * 页面间跳转统一引用这里的 route，避免手写字符串出错。
 */
sealed class AuthDestination(val route: String) {
    data object IdentitySelect : AuthDestination("identity_select")
    data object StudentRegister : AuthDestination("student_register")
    data object TeacherRegister : AuthDestination("teacher_register")
}
