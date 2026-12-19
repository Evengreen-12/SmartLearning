# 学生端验收清单

按顺序逐项操作即可复核。默认环境：Windows、JDK 17/21、Tomcat 9、MySQL 8、Android 11+ 模拟器。

## 0. 准备

```powershell
# 1) 确认 MySQL 服务已启动
Get-Service *mysql*

# 2) 初始化 / 升级数据库（幂等，不删除数据）
cd D:\AndroidProjects\SmartLearning\server-java
$env:Path = "$env:SystemRoot\System32\WindowsPowerShell\v1.0;" + $env:Path
.\scripts\init-db.ps1

# 3) 启动后端（构建 + 部署 + 健康检查）
.\scripts\run.ps1
```

预期：输出 `知行课堂后端已就绪`，并给出健康检查地址。

```powershell
curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health
curl.exe --noproxy "*" http://127.0.0.1:8080/api/v1/health/db
```

两项均应为 HTTP 200。

## 1. Android 构建

```powershell
cd D:\AndroidProjects\SmartLearning
.\gradlew.bat :app:assembleDebug
```

APK：`app/build/outputs/apk/debug/app-debug.apk`。
模拟器访问后端使用默认 `http://10.0.2.2:8080/`；真机请用局域网 IP 重新构建：

```powershell
.\gradlew.bat :app:assembleDebug -PapiBaseUrl=http://<电脑IP>:8080/
```

## 2. 登录

| 步骤 | 预期 |
| --- | --- |
| 安装并打开 App | 引导页 → 登录页 |
| 输入 `demo_student / Student123456` | 登录成功进入首页 |

> 演示账号由 `seed.sql` 创建；如数据库已有同名账号，密码以数据库实际为准。
> 真实注册需要配置 SMTP 才能收验证码。

## 3. 首页

- [ ] 问候语显示「上午好/下午好，演示学生」；
- [ ] 统计卡：今日学习、待完成任务、学习课程数量均来自后端；
- [ ] 继续学习卡片显示真实课程/课时，点击进入视频页；
- [ ] 学习待办含考试/视频/直播，点击进入详情；
- [ ] 最新公告可查看全文；
- [ ] 猜你喜欢展示推荐课程，点击进入课程详情；
- [ ] 右下角 AI 助教按钮可进入对话页。

## 4. 课程

- [ ] 课程 Tab 显示分类 Chip（来自 `/course-categories`）；
- [ ] 搜索关键词、切换分类、最新/最热、分页加载正常；
- [ ] 进入课程详情：简介、目标、难度、章节；
- [ ] 未订阅时点击「订阅课程」成功；重复点击不报错；
- [ ] 订阅后「我的课程」出现该课程与进度。

## 5. 视频学习

- [ ] 进入课时页：标题、简介、配套资料来自后端；
- [ ] 显示上次播放位置（服务端进度）；
- [ ] 暂停/退出触发进度上报；
- [ ] 拖动进度条不会直接增加观看覆盖率（服务端按区间并集判断）；
- [ ] MySQL 的 `learning_watch_segments` 有新记录；
- 视频画面：需模拟器可访问外网（样例视频来自 Google 公共存储），否则黑屏属真实网络失败。

## 6. 讨论

- [ ] 课程详情 → 讨论区，可按分类筛选；
- [ ] 发帖成功，帖子显示「我的」标识；
- [ ] 进入详情回复成功；
- [ ] 其他学生无法删除我的帖子（403）。

## 7. 在线考试

- [ ] 学习 Tab → 在线考试，列表显示练习卷/正式卷；
- [ ] 进入答题页：单选/多选/判断/填空/简答均可作答；
- [ ] 中途退出再进入，答案从服务端恢复；
- [ ] 未答完提交会提示；
- [ ] 练习卷交卷：显示客观题得分（含简答题时提示「主观题待批阅」）；
- [ ] 正式卷交卷：提示「成绩待教师发布」；
- [ ] 成绩中心：显示记录，未批阅显示「待批阅」；
- [ ] 重复交卷被拒绝。

## 8. 学情

- [ ] 学习 Tab → 学情总览：时段切换（今日/本周/本月/全部）数据变化；
- [ ] 学习足迹：热力图、柱状图、课程筛选、记录列表；
- [ ] 单课学情：章节进度、任务、成绩趋势、未完成课时。

## 9. 个人中心

- [ ] 我的：昵称、学校、专业、学号来自后端；
- [ ] 编辑资料保存后重新进入仍生效；
- [ ] 学习资产：收藏、笔记（新建/编辑/删除）、我的帖子、学习记录；
- [ ] 设置：消息提醒开关可切换；
- [ ] 退出登录返回登录页。

## 10. AI 助教 / 直播

- [ ] 未配置 AI 时发送消息，界面提示「AI 助教未配置」，不是伪造回答；
- [ ] 配置 `AI_BASE_URL / AI_API_KEY / AI_MODEL` 后可获得真实回答；
- [ ] 直播列表状态正确（直播中/预告/已结束）；
- [ ] 部署 MediaMTX 并写入 `stream_url` 后可播放；未推流时如实失败。

## 11. 数据库核对

```powershell
# 在 MySQL 客户端执行
SELECT id, title FROM courses;
SELECT COUNT(*) FROM course_enrollments;
SELECT COUNT(*) FROM learning_progress;
SELECT COUNT(*) FROM exam_attempts;
SELECT COUNT(*) FROM discussion_replies;
```

预期：与 App 中的操作一致，且中文无乱码。

## 12. 已知限制

| 项 | 说明 |
| --- | --- |
| 视频画面 | 需要模拟器/手机可访问外网；当前环境 Google 存储不可达 |
| AI | 需要真实 API Key，未配置时返回 50301 |
| 直播 | 需要 MediaMTX 或兼容推流服务 |
| 作业 | 后端暂未提供独立作业表/接口，课程页作业 Tab 为空 |
| Lint | `targetSdk=30` 会报 `ExpiredTargetSdkVersion`，属课程约束 |
| API 30 | 本机仅在 API 36 模拟器验证，需在课程指定 API 30 镜像复测 |
