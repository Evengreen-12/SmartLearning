package com.zhixing.smartlearning.ui.auth

/**
 * 注册成功后的登录账号预填（一次性事件）。
 *
 * 采用「取后即清」语义：注册成功后调用 [request]，登录页进入组合时调用 [consume]
 * 取出并清空，避免重复预填。不使用常驻收集器，便于单元测试与避免跨页面干扰。
 */
object LoginPrefill {

    @Volatile
    private var pending: String? = null

    /** 由注册成功方调用，请求登录页预填账号。 */
    fun request(username: String) {
        pending = username
    }

    /** 由登录页在进入组合时调用，取出并清空预填账号（最多消费一次）。 */
    fun consume(): String? {
        val value = pending
        pending = null
        return value
    }
}
