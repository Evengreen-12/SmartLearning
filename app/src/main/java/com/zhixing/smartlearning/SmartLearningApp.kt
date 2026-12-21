package com.zhixing.smartlearning

import android.app.Application
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.settings.AppPreferences
import com.zhixing.smartlearning.data.settings.ServerConfig

/**
 * 应用入口：在 Activity / ViewModel 创建前初始化认证依赖（真实网络实现 + 加密会话存储）。
 * ServerConfig 必须先初始化，网络层的 Base URL 全部取自它（支持运行期切换服务器）。
 */
class SmartLearningApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServerConfig.init(this)
        AuthServiceLocator.init(this)
        StudentServiceLocator.init(this)
        AppPreferences.init(this)
    }
}
