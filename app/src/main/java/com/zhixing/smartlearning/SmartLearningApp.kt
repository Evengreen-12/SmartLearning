package com.zhixing.smartlearning

import android.app.Application
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.settings.AppPreferences

/**
 * 应用入口：在 Activity / ViewModel 创建前初始化认证依赖（真实网络实现 + 加密会话存储）。
 */
class SmartLearningApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthServiceLocator.init(this)
        StudentServiceLocator.init(this)
        AppPreferences.init(this)
    }
}
