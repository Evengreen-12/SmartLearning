package com.zhixing.smartlearning.data.model

/**
 * 课程实体，对应接口 GET /courses 返回的单条课程。
 *
 * 字段与后端保持一致：
 * id、title、cover_url、description、teacher、category、status
 *
 * 说明：
 * - id 使用稳定的字符串资源 ID（如 UUID），列表跳转详情必须用它，禁止用列表下标。
 * - status 表示课程订阅状态（subscribed / unsubscribed）。
 * - cover_url 为封面的网络地址，接入图片加载库（如 Coil）后渲染。
 */
data class Course(
    val id: String,
    val title: String,
    val coverUrl: String? = null,
    val description: String,
    val teacher: String,
    val category: String,
    val status: CourseSubscriptionStatus,
    /** 推荐理由（仅推荐接口返回，普通列表为 null） */
    val reason: String? = null,
    /** free / paid */
    val courseType: String = "free",
    val price: String = "0",
    /** 是否已拥有观看权限（免费已订阅 / 付费已购买） */
    val buyStatus: Boolean = false,
    /** 是否已订阅关注 */
    val subscribeStatus: Boolean = false
)

/** 课程订阅状态，wireValue 为接口 / 数据库取值 */
enum class CourseSubscriptionStatus(val wireValue: String) {
    SUBSCRIBED("subscribed"),
    NOT_SUBSCRIBED("unsubscribed")
}

/** 课程分类（用于分类 Tab；真实分类应来自后端分类接口） */
data class CourseCategory(
    val id: String,
    val name: String
)

/** 课程排序方式，wireValue 对应接口参数 sort */
enum class CourseSort(val wireValue: String) {
    LATEST("latest"),
    HOT("hot"),
    RECOMMEND("recommend")
}
