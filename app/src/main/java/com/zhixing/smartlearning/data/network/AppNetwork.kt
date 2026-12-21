package com.zhixing.smartlearning.data.network

import android.content.Context
import coil.Coil
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.live.LiveRepository
import com.zhixing.smartlearning.data.remote.StudentServiceLocator

/**
 * 网络层热切换入口。
 *
 * 服务器地址变更后：
 * 1. 清空旧服务器签发的登录会话（Access/Refresh Token）；
 * 2. 清空与旧服务器相关的本地缓存（图片缓存、HTTP 缓存目录）；
 * 3. 重建认证、业务、直播三套 Retrofit 客户端，使新地址立即生效。
 *
 * 不在任何地方关闭证书校验：HTTPS 服务器仍按系统信任链验证。
 */
object AppNetwork {

    fun applyServerConfig(context: Context) {
        val app = context.applicationContext

        // 1. 旧会话必须先清掉，避免把旧 Token 发到新服务器
        runCatching { AuthServiceLocator.sessionManager.clear() }

        // 2. 本地缓存（图片 + HTTP 缓存目录）
        runCatching {
            val loader = Coil.imageLoader(app)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        runCatching {
            app.cacheDir.resolve("http").deleteRecursively()
            app.cacheDir.resolve("image_cache").deleteRecursively()
        }

        // 3. 重建网络层
        AuthServiceLocator.reset()
        StudentServiceLocator.reset()
        LiveRepository.reset()
        AuthServiceLocator.init(app)
        StudentServiceLocator.init(app)
    }
}
