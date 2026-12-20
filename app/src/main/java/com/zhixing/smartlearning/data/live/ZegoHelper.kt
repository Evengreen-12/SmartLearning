package com.zhixing.smartlearning.data.live

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import im.zego.zegoexpress.ZegoExpressEngine
import im.zego.zegoexpress.callback.IZegoEventHandler
import im.zego.zegoexpress.constants.ZegoScenario
import im.zego.zegoexpress.entity.ZegoEngineProfile

/** ZEGO Express SDK 引擎创建 / 销毁与主线程回调工具。 */
object ZegoHelper {

    fun createEngine(
        context: Context,
        appId: Long,
        eventHandler: IZegoEventHandler
    ): ZegoExpressEngine {
        val profile = ZegoEngineProfile().apply {
            this.appID = appId
            appSign = ""
            scenario = ZegoScenario.BROADCAST
            application = context.applicationContext as Application
        }
        return ZegoExpressEngine.createEngine(profile, eventHandler)
    }

    fun destroyEngine() {
        runCatching { ZegoExpressEngine.destroyEngine(null) }
    }

    fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            Handler(Looper.getMainLooper()).post { block() }
        }
    }
}
