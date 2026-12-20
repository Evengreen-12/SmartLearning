package com.zhixing.smartlearning.data.remote

import android.content.Context
import com.zhixing.smartlearning.BuildConfig
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.network.ApiClientFactory

/**
 * 学生端业务接口定位器：在认证依赖就绪后构建 [StudentApi]。
 * 与 [AuthServiceLocator] 共用同一个 [com.zhixing.smartlearning.data.session.SessionManager]，
 * 保证请求携带的是当前登录用户的 Access Token。
 */
object StudentServiceLocator {

    @Volatile
    private var apiImpl: StudentApi? = null

    @Volatile
    private var teacherApiImpl: TeacherApi? = null

    val api: StudentApi
        get() = checkNotNull(apiImpl) { "StudentServiceLocator 尚未初始化" }

    val teacherApi: TeacherApi
        get() = checkNotNull(teacherApiImpl) { "StudentServiceLocator 尚未初始化" }

    fun init(context: Context) {
        if (apiImpl != null) return
        synchronized(this) {
            if (apiImpl != null) return
            AuthServiceLocator.init(context)
            apiImpl = ApiClientFactory.buildService(
                BuildConfig.API_BASE_URL,
                AuthServiceLocator.sessionManager,
                StudentApi::class.java
            )
            teacherApiImpl = ApiClientFactory.buildService(
                BuildConfig.API_BASE_URL,
                AuthServiceLocator.sessionManager,
                TeacherApi::class.java
            )
        }
    }
}
