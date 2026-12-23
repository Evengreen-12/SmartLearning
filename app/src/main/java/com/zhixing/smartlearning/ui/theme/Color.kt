package com.zhixing.smartlearning.ui.theme

import androidx.compose.ui.graphics.Color

// 品牌主色：柔和的蓝色，用于按钮、图标、链接
val BluePrimary = Color(0xFF5B9BD5)
val BluePrimaryDark = Color(0xFF1B4B8F)

// 浅蓝色容器色：用于图标底、装饰色块
val BlueContainer = Color(0xFFDCEBFF)
val BlueBlob = Color(0xFFCFE4FB)

// 启动页浅蓝渐变背景（自上而下由浅到深）
val SplashGradientTop = Color(0xFFF3F8FF)
val SplashGradientBottom = Color(0xFFD8E9FF)

// 文本颜色
val TextPrimary = Color(0xFF1F2A37)
val TextSecondary = Color(0xFF6B7280)

// 描边颜色（输入框、卡片）
val BlueOutline = Color(0xFFD6E4F5)

val ErrorRed = Color(0xFFD14343)

// ---------------- 第三阶段补充的语义色 ----------------
/** 页面底色：比纯白略灰，让白色卡片有层次，避免大片留白显得空。 */
val PageBackground = Color(0xFFF4F6FB)

/** 卡片描边：取代重阴影，视觉更克制。 */
val CardStroke = Color(0xFFE6EBF5)

/** 主色深色文本：用于强调数字与标题，对比度足够。 */
val BrandInk = Color(0xFF14396E)

val TextTertiary = Color(0xFF8A94A6)

val SuccessGreen = Color(0xFF15803D)
val SuccessContainer = Color(0xFFE7F6EC)
val WarningAmber = Color(0xFFB45309)
val WarningContainer = Color(0xFFFDF3E3)
val InfoBlue = Color(0xFF1D4ED8)
val InfoContainer = Color(0xFFE8EFFF)
val DangerContainer = Color(0xFFFDECEC)

/** 教师端主视觉渐变（深蓝），学生端沿用同一品牌色系。 */
val TeacherHeroStart = Color(0xFF1B3F73)
val TeacherHeroEnd = Color(0xFF2F6FB2)
val StudentHeroStart = Color(0xFF2F6FB2)
val StudentHeroEnd = Color(0xFF5B9BD5)
