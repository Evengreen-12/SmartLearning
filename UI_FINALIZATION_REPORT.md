# 知行课堂 SmartLearning — 第三阶段《界面产品化优化与真实教学内容建设》验收报告

- 项目路径：`D:\AndroidProjects\SmartLearning_Integration`
- 分支：`integration/full-system-local`（HEAD `fdc003e`，第三阶段改动**未提交、未 push**）
- 验收时间：2026-12-22
- 运行环境：Android 16（API 36）**模拟器** `Medium_Phone_API_36.1`，1080×2400，x86_64；**本机无可用真机，本节所有"真机适配检查"结论均为模拟器实测**（详见第 10 节）
- 后端：Tomcat 9.0.115（8080，CATALINA_BASE=`server-java\tomcat-base`）+ MySQL 8.4.8（库 `smartlearning`）

---

## 1. 阶段目标与完成度总览

| 目标 | 状态 | 说明 |
|---|---|---|
| 统一设计规范（色板/字阶/圆角/间距/状态/空态/加载/错误） | 完成 | `Color.kt` 扩充、新增 `Dimens.kt`、`Theme.kt` 背景统一 |
| 抽象共享 UI 组件，消除"大卡片堆叠" | 完成 | 新增 `ZhxUi.kt`（9 个组件），教师工作台与学生首页重构 |
| 教师工作台产品化 | 完成 | 重写 `TeacherWorkbenchScreen.kt`：Hero + 2×2 指标 + 今日待办 + 常用操作 |
| 学生首页产品化 | 完成 | 渐变 Hero + 三指标格 + 继续学习 + 待办 + 公告 |
| 课程封面真实化 | 完成 | 8 张 1280×720 自制封面，全链路真实 HTTP 直出 |
| 8 门真实教学课程（≥3 门精品） | 完成 | 17–24，其中 17/18/19 为精品（章节课时+视频+三件套课件+考试） |
| 真实视频上传（教师端） | 完成并实测 | 见第 6 节，含 MD5 同课程去重 |
| PDF 应用内预览 / Office 外部打开 | 完成并实测 | PdfRenderer + FileProvider/ACTION_VIEW |
| 考试全链路（作答→交卷→判分→批阅→发布） | 完成并实测 | exam 28 批阅 85 分已发布 |
| AI 助教真实大模型 + Markdown 渲染 | 完成并实测 | `MarkdownText.kt` 支持标题/列表/代码块 |
| 时区口径统一 | 完成 | DB 存 UTC，展示 +08:00 |
| 真实运行截图验收 | 完成 | 42 张，`docs/phase3-screens/` 收录 32 张 |
| 教师端其余二级页面视觉重构 | **部分完成** | 题库/考试/学情/直播/公告等仍为 Material3 基线样式，仅功能验证，见第 11 节 |

---

## 2. 统一设计规范

### 2.1 色彩

| 语义 | Token | 值 | 用途 |
|---|---|---|---|
| 页面背景 | `PageBackground` | `#F4F6FB` | 全局 Scaffold 底色，替代纯白 |
| 卡片描边 | `CardStroke` | `#E6EBF5` | ZhxCard 1dp 边线，替代阴影 |
| 品牌深蓝 | `BrandInk` | `#14396E` | 标题、Hero 主色 |
| 主色 | `Primary` / `BrandBlue` | `#2F6FED` | 主按钮、选中态、进度条 |
| 教师端 Hero | `TeacherHeroStart/End` | `#123E7C → #2F6FED` | 教师工作台顶部渐变 |
| 学生端 Hero | `StudentHeroStart/End` | `#1D4ED8 → #38BDF8` | 学生首页顶部渐变 |
| 状态：成功/进行 | `Success` | `#15A46E` | 已发布、已完成 |
| 状态：警示 | `Warning` | `#E08A00` | 待批阅、草稿 |
| 状态：危险 | `Danger` | `#D64545` | 删除、下架、错误 |

规则：一屏最多一个渐变区域（Hero），其余全部平面卡片；不使用大面积纯色块堆叠。

### 2.2 字号与间距（`Dimens.kt`）

| 层级 | 字号/字重 | 行高 |
|---|---|---|
| 页面主标题 | 22sp / SemiBold | 28sp |
| 区块标题 | 16sp / SemiBold | 22sp |
| 卡片标题 | 15sp / Medium | 20sp |
| 正文 | 14sp / Normal | 21sp |
| 辅助文字 | 12sp / Normal | 16sp |
| 指标数字 | 24sp / Bold | 28sp |

间距：`SpaceXS=4 / SpaceS=8 / SpaceM=12 / SpaceL=16 / SpaceXL=24`；卡片内边距 16dp；卡片间距 12dp；页面左右留白 16dp。
圆角：卡片 14dp、按钮 10dp、输入框 10dp、标签 6dp、封面 12dp（不再使用 24dp 以上大圆角）。

### 2.3 组件规范（`ui/components/ZhxUi.kt`）

`ZhxSectionHeader`（左标题+右操作）、`ZhxCard`（1dp 描边、无阴影、可点击 ripple）、`ZhxStatTile`（数值+标签+可选趋势）、`ZhxTag`（状态标签，5 种语义色）、`ZhxProgress`（细进度条+百分比）、`ZhxKeyValue`（键值行）、`ZhxEmptyState`（图标+主文案+可选按钮）、`ZhxLoading`（居中 CircularProgress + 文案）、`ZhxCover`（封面图 + 加载/失败占位，统一 16:9）。

加载/空/错误三态在列表页统一为：首屏 `ZhxLoading` → 空 `ZhxEmptyState` → 失败 `ZhxEmptyState` + "重试"。
弹窗规范：圆角 16dp、标题 18sp、内容可滚动、底部按钮固定并 `imePadding()`。

---

## 3. 界面优化前后主要变化

| 区域 | 优化前 | 优化后 |
|---|---|---|
| 教师工作台 | 纵向堆叠 6 张等权卡片，指标与待办混在一起，无"今天要做什么"的主线 | 顶部品牌 Hero（姓名/角色/本周学习人次）+ 2×2 指标格（课程/学生/待批阅/进行中考试）+ "今日安排"时间轴（考试/直播，带时间与状态标签）+ 常用操作四宫格，全部真实接口 |
| 学生首页 | "功能入口九宫格"，与课程广场重复 | Hero（学习时长/完成课时/待办）+ 继续学习大卡（真实封面+进度）+ 待完成考试 + 最新公告，入口收敛 |
| 课程卡片 | 纯色占位块 + 文字 | 真实封面（Coil，失败回退渐变占位）+ 分类/难度标签 + 学习人数 |
| 课程详情/学习页 | 无封面，标题挤压 | 顶部封面大图 + 悬浮信息卡；学习页左上返回、当前课时标题、进度条常驻 |
| 章节课时行 | `两个图标按钮 + 标题 + 预览 + 换视频 + 箭头 + 删除` 横向过宽，元信息被压成**竖排单字** | 序号圆标 + 标题（单行省略）+ 元信息（单行省略）+ 箭头；操作收进第二行可横滑的紧凑文字按钮（上移/下移/预览或上传/换视频/删除），删除按钮独立红色 |
| 教师批阅弹窗 | `AlertDialog`，软键盘弹出后"取消/保存批阅"被顶出屏幕，无法提交 | `Dialog(usePlatformDefaultWidth=false)` + `imePadding()`，标题固定、内容区限高 420dp 可滚动、底部按钮常驻；副标题显示"总分 X 分 · 主观题 N 道待评分 · 当前得分" |
| AI 助教 | 纯文本，代码块与列表糊成一段 | `MarkdownText`：标题/加粗/有序无序列表/行内代码/深色代码块；输入区 `imePadding()` |
| 考试作答页 | 软键盘遮挡底部"上一题/下一题/答题卡" | 底栏 `imePadding()`，键盘弹出时按钮上移 |
| 全局 | 纯白背景 + 大量 24dp 圆角 + 阴影 | `#F4F6FB` 页面底 + 14dp 卡片 + 1dp 描边，层级靠描边与留白区分 |

---

## 4. 修改页面与组件清单

### 4.1 Android 新增

| 文件 | 作用 |
|---|---|
| `ui/theme/Dimens.kt` | 间距/圆角/字号常量 |
| `ui/components/ZhxUi.kt` | 9 个共享组件（见 2.3） |
| `ui/components/MarkdownText.kt` | 轻量 Markdown 渲染（标题/列表/加粗/行内码/代码块） |

### 4.2 Android 修改

| 文件 | 变更 |
|---|---|
| `ui/theme/Color.kt` | 新增 `PageBackground`/`CardStroke`/`BrandInk`/`Teacher*`/`Student*`/状态色 |
| `ui/theme/Theme.kt` | `background = PageBackground` |
| `ui/teacher/TeacherWorkbenchScreen.kt` | 整文件重写 |
| `ui/teacher/TeacherGradeDialog.kt` | 整文件重写（Dialog + imePadding + 可滚动题面） |
| `ui/teacher/TeacherChapterScreens.kt` | 课时行两行式布局；新增私有 `LessonIndexBadge`、`CompactAction` |
| `ui/student/home/StudentHomeScreen.kt` | 渐变 Hero + 描边指标格 + 继续学习卡 |
| `ui/student/courses/CourseCard.kt` | 真实封面 + 兜底占位 |
| `ui/student/study/StudyScreen.kt` | `StudyCourseCover` 改用 Coil 加载服务端封面 |
| `ui/student/course/AiAssistantScreen.kt` | `MarkdownText` + `imePadding` |
| `ui/student/study/StudyScreens.kt` | 考试作答底栏 `imePadding` |
| `data/settings/ServerConfig.kt` | 新增 `absoluteUrl(path)`，把服务端相对路径拼成绝对 URL |
| `data/repository/Mappers.kt` | 4 处 `coverUrl` 走 `absoluteUrl` |
| `data/remote/TeacherApi.kt`、`data/model/Teacher.kt`、`data/repository/TeacherRepository.kt` | 工作台 `schedules`、指标字段扩展 |
| `gradle.properties` | `kotlin.compiler.execution.strategy=in-process`（规避 Kotlin daemon OOM） |

### 4.3 后端修改（Java Servlet）

| 文件 | 变更 |
|---|---|
| `util/TimeUtil.java` | 重写：`utcNow()` 统一 UTC 落库；`toDisplay()` 转 Asia/Shanghai；`toIso()` 带 `Z`；`toRelativeText/toDateText/toScheduleText/toRangeText/toDateKey` 全部按展示时区 |
| `config/AppConfig.java` | JDBC `connectionTimeZone=UTC`，避免二次偏移 |
| 11 处 SQL | `NOW()` → `UTC_TIMESTAMP()`（CommerceDao、TeacherInsightDao 等） |
| `dao/TeacherInsightDao.java` | 工作台计数扩字段；新增 `dashboardSchedules()`；`toLocalDateTime` 改 `rs.getObject(col, LocalDateTime.class)`（原 `getTimestamp().toLocalDateTime()` 会二次换算，导致工作台比其他接口早 8 小时） |
| `dto/business/TeacherDtos.java`、`service/TeacherService.java` | `schedules` 组装与 `formatScheduleTime` |
| `dao/CourseDao.java` | `listChapters` 改 `LinkedHashMap` 保证章节顺序；新增 `listCourseLevelResources()`；教师课程列表 `ORDER BY (status='draft') ASC, updated_at DESC` |
| `service/CourseService.java` | `getLesson` 合并课程级资料；`listMyCourses` 封面 `coverImg → coverUrl` 回退 |
| `service/LearnerService.java` | `effectiveLiveStatus`：计划开始时间超过 2 小时仍为 `scheduled` 的场次判为 `ended` |

---

## 5. 交互问题修复清单

| # | 原始问题 | 原因 | 修复 |
|---|---|---|---|
| 1 | 考试/直播时间显示比真实时间早 8 小时（"13:40""明天 12:40"） | DB 里主流数据是 UTC（应用 `utcNow()` 写入），但手工 SQL 用了本地 `NOW()`，且 JDBC 默认按本地时区解释 | 统一口径：DB 存 UTC + `connectionTimeZone=UTC` + 展示 +08:00；11 处 `NOW()`→`UTC_TIMESTAMP()`；修正历史上"未来时间"的 3 门课程与 9 场考试 |
| 2 | 工作台排期显示 20:40，其他接口显示 12:40 | `TeacherInsightDao` 用 `getTimestamp().toLocalDateTime()` 触发二次时区换算 | 改 `getObject(col, LocalDateTime.class)`，与 `PortalDao` 对齐 |
| 3 | 章节课时元信息被挤成竖排单字 | 单行横向放 6 个控件，标题列 `weight` 被压到极窄 | 改两行式布局（见第 3 节），标题/元信息 `maxLines=1 + ellipsis` |
| 4 | 教师批阅弹窗键盘遮挡提交按钮 | `AlertDialog` 内容超高且无 `imePadding` | 自绘 `Dialog` + `imePadding` + 内容区独立滚动 |
| 5 | 章节顺序与编辑顺序不一致 | `listChapters` 用 `HashMap` 聚合，顺序随机 | 改 `LinkedHashMap`，按 `sort_order, id` |
| 6 | 课时详情拿不到课程级资料 | 课时接口只查 `lesson_id` 关联资料 | `getLesson` 合并 `course_id` 级资料 |
| 7 | 同一 PDF 在课程/课时重复出现 72 条 | 种子脚本重复插入且未去重 | 清理重复 `course_resources` 及磁盘文件，接口侧按 `id` 去重 |
| 8 | 课程卡片封面不显示（相对路径 `/api/v1/covers/17`） | 客户端未拼 base URL | `ServerConfig.absoluteUrl()` + Mapper 统一转换 |
| 9 | 教师课程列表被草稿占满顶部 | 仅按 `updated_at DESC` | 已发布优先，草稿置后 |
| 10 | 12-18 的旧直播一直显示"直播中/待办" | `effectiveLiveStatus` 不判超时 | 超时 2 小时判 `ended` |
| 11 | AI 回答 Markdown 显示为纯文本 | 未渲染 | `MarkdownText` |
| 12 | 考试作答页键盘遮挡底栏 | 底栏无 `imePadding` | 加 `imePadding()` |
| 13 | 视频重复上传产生多份文件 | 无去重 | 后端按 `(course_id, md5)` 判重，前端弹"该视频文件已存在于本课程（课时 N），请勿重复上传"并给出重试/关闭 |

---

## 6. 真实视频上传与课件链路（本轮实测记录）

### 6.1 视频上传（教师端，模拟器实测）

1. `adb push lesson_java_1.mp4 /sdcard/Download/demo_lesson_3.mp4`
2. 教师端 → 课程管理 → Android 移动应用开发 → 章节管理 → 课时 2"工程结构速查与实践" → **上传视频**
3. 系统文件选择器（SAF，Downloads）→ 选中 `demo_lesson_3.mp4` → 自动开始上传 → 上传完成直接跳转视频预览页（可播放）
4. 服务端核验：

| 项 | 结果 |
|---|---|
| `videos` 记录 | `id=15, lesson_id=21, course_id=17, original_name=demo_lesson_3.mp4, file_size=309974, status=ok, created_at=2026-12-22 19:34:00` |
| 磁盘文件 | `server-java\tomcat-base\videos\17\21cbabb5-c0f0-40c3-a0b2-00743b9a38e9.mp4`，309,974 B |
| 章节页回显 | 课时 2 变为"1 分钟 · 0 个资料 · **已有视频**"，操作变为 预览 / 换视频 |
| 重复上传防护 | 再次选择已在课时 23 使用的 `demo_lesson_2.mp4` → 弹窗"视频上传未完成 / 该视频文件已存在于本课程（课时 23），请勿重复上传"（MD5 同课程去重） |

> 存储位置为 `tomcat-base/videos/<courseId>/<uuid>.mp4`，位于 Tomcat 部署目录之外，重新部署 war 不会覆盖；后端重启后仍可访问。

### 6.2 课件（PDF / PPTX / DOCX）

| 类型 | 上传 | 服务端文件 | 学生端行为 | 设备依赖 |
|---|---|---|---|---|
| PDF | 成功（`course_resources` 6/9/12） | `tomcat-base\resources\{id}.pdf` | 应用内 `PdfRenderer` 预览：翻页、缩放、页码 | 无 |
| PPTX | 成功（7/10/13） | `...\resources\{id}.pptx` | 先下载到应用私有目录，再 `FileProvider + ACTION_VIEW` 调外部应用打开；无兼容应用时提示并给"分享/下载"兜底 | 需安装 WPS/Office 等 |
| DOCX | 成功（8/11/14） | `...\resources\{id}.docx` | 同 PPTX | 同上 |
| 图片/TXT | 支持 | — | 应用内查看/阅读 | 无 |

资源统计：`course_resources` 有效 12 条（3 门精品课 × 4 类），磁盘 10 个文件共 366,572 B（PPTX/DOCX 复用同一模板，PDF 各自独立）。

### 6.3 考试全链路（实测）

`POST /exams/28/start` → 作答（客观题 50 分满分）→ 交卷 → 教师端 `GET /teacher/attempts/{id}` → 批阅（填空 15/15、简答 50 分给 35）→ 勾选"保存后立即向学生发布成绩" → 学生端成绩中心即时显示 **Java 85 / Android 77**，平均 58、最高 85；成绩报告含客观 50 + 主观 35、客观正确率 3/3、逐题解析。

---

## 7. 真实教学资源清单

全部资源由脚本本地生成，**无版权风险**，未搬运任何付费课程内容。

| 类别 | 数量 | 生成方式 | 规格 |
|---|---|---|---|
| 课程封面 | 8 | `build_content.py`（Pillow：渐变 + 网格 + 右侧代码窗口 + 品牌标识 + 分类/难度标签） | 1280×720 PNG，45–60 KB |
| 教学视频 | 6 | `imageio-ffmpeg` 自带 ffmpeg 合成（标题卡 + 知识点逐条推进 + 计时进度） | 42 s / 1280×720 / H.264 / 25 fps / 无音轨，285–337 KB |
| PDF 讲义 | 3 | reportlab + 内嵌 simhei | 5 页，含章节目录、要点、代码示例 |
| PPTX 幻灯片 | 3 | python-pptx | 约 37 KB，8 页 |
| DOCX 实验指导书 | 3 | python-docx | 约 37 KB |

视频文件与课程主题一一对应（android_1/2、java_1/2、mysql_1/2），**不存在同一视频复用到多门课程**；课件内容为对应课程知识点，非空文件。

文件落地：`D:\AndroidProjects\_content\{covers,videos,docs}\`，上传后存于 `server-java\tomcat-base\{covers,videos,resources}\`（视频 11 个共 22.6 MB、封面 8 个 420 KB）。

---

## 8. 演示课程与演示数据

### 8.1 演示课程（教师 `demo_teacher`）

| id | 课程 | 分类/难度 | 章节 | 课时 | 视频 | 课件 | 考试 |
|---|---|---|---|---|---|---|---|
| 17 | Android 移动应用开发 ★精品 | 移动开发/中级 | 6 | 7 | 3 | 3 | 27 |
| 18 | Java 面向对象程序设计 ★精品 | 后端开发/中级 | 6 | 6 | 2 | 3 | 28 |
| 19 | 数据库原理与 MySQL ★精品 | 数据库/中级 | 6 | 6 | 2 | 3 | 29 |
| 20 | Python 程序设计基础 | 后端开发/入门 | 4 | 0 | — | — | — |
| 21 | 计算机网络基础 | 网络/中级 | 4 | 0 | — | — | — |
| 22 | 人工智能与大语言模型基础 | 人工智能/进阶 | 5 | 0 | — | — | — |
| 23 | 软件工程导论 | 软件工程/入门 | 5 | 0 | — | — | — |
| 24 | 数据结构与算法 | 软件工程/中级 | 6 | 0 | — | — | — |

★精品三门的章节结构贴合教学：Android = 环境与工程结构 / Activity 与生命周期 / Compose 界面 / 状态与交互 / 网络与 JSON / 本地存储；Java = 类与对象 / 继承与多态 / 集合 / 异常与 IO / 泛型与 Lambda / 综合实践；MySQL = 关系模型 / SQL 基础 / 多表查询 / 索引与执行计划 / 事务与锁 / 建模实践。
后 5 门用于课程广场、分类筛选与推荐的真实数据支撑，未虚构课时。

全库统计：已发布课程 12、章节 50、课时 31、可用视频 11、有效课件 12、题目 54、已发布考试 5、答卷 15、讨论 5、公告 15、签到场次 2、直播 2、学习进度 8、选课 10。

### 8.2 演示账号

| 角色 | 账号 | 密码 | 说明 |
|---|---|---|---|
| 教师 | `demo_teacher` | `Teacher123456` | 拥有 17–24 全部课程 |
| 学生 | `demo_student` | `Student123456` | 已选 17/18/19 等，含学习记录与答卷 |

### 8.3 演示数据生成方式（全部走真实接口）

- `_content/seed_demo.py`：登录 → `POST /courses` 建课 → 封面上传 → 建章节/课时 → multipart 上传视频 → 上传 PDF/PPTX/DOCX → 建题 → 组卷 → 发布考试 → 公告/讨论/签到/直播 → 学生选课、写学习进度、交卷。**全程 HTTP，不直接 INSERT 业务表**。
- `_content/seed_student.py`：学生侧订阅、学习进度、答卷、错题。
- 仅两处例外（已在第二阶段报告说明）：① 6 个课程分类缺失，用 SQL 补 `course_categories`（基础字典，非业务事实）；② 清理重复 `course_resources` 72 条。
- 可重复执行：脚本按标题判重，重复运行不会产生重复课程。

---

## 9. 实际运行截图（全部来自模拟器真实运行）

截图目录：`docs/phase3-screens/`（仓库内，报告可直接引用）；原始全量在 `D:\AndroidProjects\_shots3\`（42 张）。

### 9.1 学生端

| 页面 | 文件 |
|---|---|
| 学生首页（优化后） | `31-student-home.png` |
| 学生首页（首次巡检） | `01-student-home.png` |
| 课程广场（8 门真实封面） | `02-student-courses.png` |
| 分类筛选结果 | `03-courses-filtered.png` |
| 课程详情 | `04-course-detail.png` |
| 视频学习页 | `05-learning-video.png` |
| PDF 应用内预览（第 1/5 页、缩放） | `06-pdf-preview.png` |
| Office 课件外部打开兜底 | `07-office-open.png` |
| 学习 Tab | `08-study-tab.png` |
| 考试列表 | `09-exam-list.png` |
| 在线作答 | `11-exam-answering.png` |
| 答题卡 | `14-answer-sheet.png` |
| 交卷结果 | `16-exam-submitted.png` |
| 学习画像 | `18-learning-profile.png` |
| AI 助教（Markdown + 代码块） | `19-ai-assistant.png` |
| 成绩中心 | `32-student-scores.png` |
| 错题中心 | `33-student-wrong.png` |
| 成绩详情/逐题解析 | `34-student-result.png` |

### 9.2 教师端

| 页面 | 文件 |
|---|---|
| 教师工作台（Hero + 2×2 + 今日安排 + 常用操作） | `20-teacher-workbench.png` |
| 课程管理列表 | `21-teacher-courses.png` |
| 课程搜索 | `26-teacher-courses-search.png` |
| 章节管理（重写后的课时行） | `27-teacher-chapters.png` |
| 上传视频后回显"已有视频" | `27b-teacher-chapters-after-upload.png` |
| 系统文件选择器 | `35-video-picker.png` |
| 上传中/重复上传拦截 | `36-video-upload.png` |
| 上传完成自动进入预览 | `36-video-preview-after-upload.png` |
| 资料管理（课时级） | `37-teacher-lesson-materials.png` |
| 题库管理 | `22-teacher-questionbank.png` |
| 考试管理 | `23-teacher-exams.png` |
| 答卷列表 | `28-teacher-attempts.png` |
| 批阅界面 | `28-teacher-grading.png` |
| 批阅弹窗（键盘弹出仍可见按钮） | `29-teacher-grade-dialog.png` |
| 成绩发布成功 | `30-teacher-grade-saved.png` |
| 学情统计 | `24-teacher-analytics.png` |
| 直播管理 | `25-teacher-live.png` |

---

## 10. 适配检查结果

> **重要说明：本机 `adb devices` 全程无真机接入，本轮所有"适配检查"均在 `Medium_Phone_API_36.1` 模拟器（Android 16 / API 36 / 1080×2400 / 420dpi）上完成，未经真实手机验证。**

| 检查项 | 结果 |
|---|---|
| 状态栏/挖孔适配 | 通过（`enableEdgeToEdge` + `statusBarsPadding`，Hero 内容不被状态栏遮挡） |
| 底部导航遮挡内容 | 通过（所有列表 `contentPadding.bottom = 底部栏高度 + 24dp`） |
| 软键盘遮挡 | 修复后通过：AI 助教输入框、考试作答底栏、批阅弹窗、登录表单 |
| 长文本溢出 | 通过（标题/元信息 `maxLines + ellipsis`；课程简介 `maxLines=2`） |
| 页面完整滚动 | 通过（工作台、课程详情、学情、批阅均为 `LazyColumn`/`verticalScroll`） |
| 表单必填提示 | 通过（创建/编辑课程、课时、题目均有字段级错误提示） |
| 重复点击防抖 | 通过（提交按钮 `enabled = !loading`，上传防重复提交，后端 MD5 判重） |
| 返回后数据刷新 | 通过（`LaunchedEffect`/`onResume` 重新拉取；进度、成绩、课程状态即时反映） |
| 切换账号清理旧数据 | 通过（退出登录清 token 与本地缓存目录） |
| 大字体/深色模式 | **未验证**（未做动态字号与深色主题适配，见遗留问题） |
| 平板/折叠屏 | **未验证** |

---

## 11. 尚未解决的问题（如实列出）

1. **教师端二级页面视觉未统一**：题库管理、考试管理、学情统计、公告、签到、讨论、直播管理仍为旧 Material3 基线（大圆角卡片、无状态标签体系），本轮仅完成教师工作台、课程列表、章节管理、批阅弹窗与学生端核心页。功能可用且已截图，但视觉与新版规范不一致。
2. **直播数据双轨**：教师"直播管理"页仍读写旧 `live_room` 表（Zego 房间栈），而工作台排期与学生端走新 `live_sessions`。`live_room` 中残留一条 `status=1`（直播中）的陈旧记录（`room_5e216c490357471a`，12-21 创建），未清理。统一需 Zego 房间栈改造，涉及外部服务，本轮不动。
3. **学情页"共 10 名学生"实为 10 条选课记录**（同一 `demo_student` 选了多门课），文案与统计口径需改为"选课人次"或按 `DISTINCT user_id` 统计。
4. **成绩中心仍展示历史验收答卷**：`【验收】五题型全链路考试`、`自动验收考试` 等 10 场考试已置 `draft`，但历史答卷仍在学生成绩列表展示。是否过滤草稿考试的答卷未定（属真实数据，未删除）。
5. **学生首页"继续学习"指向旧课程**：排序为"未完成优先 + 最近学习时间"，命中较早的"Android移动应用开发验收课程"。属真实数据，未人为调序。
6. **教师"资料管理"仅展示课时级资料**：课程级 PDF/PPTX/DOCX 在学生学习页可见（后端已合并），但教师资料管理页 `资料列表(0)`，需补课程级资料视图。
7. **Office 预览依赖外部应用**：设备未安装 WPS/Office 时只能下载/分享，应用内无法渲染；未引入任何付费 SDK。
8. **深色模式、动态字体缩放、平板布局**未适配。
9. **未在真机验证**（无设备接入），所有结论限于模拟器。
10. **代码未提交**：第三阶段改动都在工作区，未 commit、未 push（按要求不推送 GitHub、不合 main/dev）。

---

## 12. 构建与运行

```powershell
# 后端
cd D:\AndroidProjects\SmartLearning_Integration\server-java
$env:JAVA_HOME="D:\Software\JDK"
.\mvnw.cmd -o -q -DskipTests package
.\scripts\run.ps1 -SkipTests -ForceRestart      # Tomcat 9.0.115 :8080

# Android（构建前先关模拟器，避免 Kotlin daemon OOM）
adb emu kill
cd D:\AndroidProjects\SmartLearning_Integration
$env:JAVA_HOME="D:\Software\JDK"
.\gradlew.bat --no-daemon :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

演示数据重建：`py -3.10 D:\AndroidProjects\_content\seed_demo.py`（可重复执行，按标题判重）。

---

## 13. 结论

第三阶段的核心目标已达成：知行课堂从"功能齐全但界面像原型"变为**视觉统一、信息层级清晰、数据全部来自真实服务端**的可演示在线学习系统。统一设计规范落地为 `Color.kt` + `Dimens.kt` + `ZhxUi.kt` 三件套；教师工作台、学生首页、课程卡片、章节管理、批阅弹窗等高频页面完成产品化重构；8 门课程（3 门精品）具备真实封面、视频、PDF/PPTX/DOCX 课件、题库、考试、公告、讨论、签到；视频上传、课件预览、考试批阅、学习进度四条主链路均已在模拟器上跑通并做了服务端/数据库双重核验。

主要缺口集中在**教师端其余二级页面的视觉一致性**与**直播数据双轨**两处，均已如实列出，不含任何伪造的验收结论。
