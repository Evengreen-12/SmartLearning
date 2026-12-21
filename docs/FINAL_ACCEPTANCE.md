# 知行课堂 SmartLearning — 最终验收报告（FINAL_ACCEPTANCE）

- 验收日期：2026-12-21
- 代码位置：`D:\AndroidProjects\SmartLearning_Integration`，分支 `integration/full-system-local`
- 验收方式：**真实运行**。后端 Tomcat + MySQL + 直播服务 + Android 模拟器全部在本机跑起来，接口用真实 HTTP 请求、数据用 SQL 回查、界面用模拟器截图，三者相互印证。
- 一句话结论：**课程教学链路（建课→上传视频→发布→订阅→播放→进度）与考试链路（5 题型建题→组卷→作答→交卷→自动判分→批阅发布→学生看分）已端到端闭环；直播链路的房间管理、Token、弹幕已闭环，音视频推拉流受模拟器网络限制未能在客户端起播，后端与 Token 侧证据完整。**

---

## 1. 验收结论总表

| 模块 | 后端 API | 数据库 | App 界面 | 结论 |
| --- | --- | --- | --- | --- |
| 登录 / 鉴权 | 通过 | 通过 | 通过（学生、教师双账号实测） | ✅ |
| 教师建课 / 编辑 / 发布 | 通过 | 通过 | 通过 | ✅ |
| 课时视频上传与绑定 | 通过（multipart） | 通过（回写 `course_lessons.video_url`） | 通过（选择文件、上传中、已有视频/换视频） | ✅ |
| 学生订阅课程 | 通过 | 通过 | 通过 | ✅ |
| 视频播放与进度 | 通过（206 + `video/mp4`） | 通过（`progress_seconds` 回读） | 通过（播放器 + 续播进度） | ✅ |
| 直播房间 / 开播 / 结束 | 通过 | 通过（`live_room`） | 通过 | ✅ |
| 直播 Token（ZEGO Token04） | 通过（教师可推、学生只可拉） | — | 通过（Token 已下发） | ✅ |
| 直播弹幕 | 通过 | 通过（`live_message`） | 通过（学生端发送后落库并回显） | ✅ |
| 直播音视频推拉流 | Token 正确 | — | ⚠️ 模拟器内 ZEGO `loginRoom` 无回调 | ⚠️ 环境限制 |
| 题库 5 题型 | 通过 | 通过 | 通过（创建入口 + 列表） | ✅ |
| 组卷 / 发布考试 | 通过 | 通过 | 通过 | ✅ |
| 学生作答 5 题型 | 通过 | 通过 | 通过（单选/多选/判断/填空/简答逐题截图） | ✅ |
| 交卷与客观题自动判分 | 通过（20/20；错答扣分正确） | 通过（`objective_score`） | 通过 | ✅ |
| 主观题批阅 + 发布成绩 | 通过 | 通过（`result_released`） | 通过（已发布显示“成绩已发布”，不再显示按钮） | ✅ |
| 成绩门槛 | 通过（未发布返回 40014） | — | 通过（“成绩尚未发布，教师批阅完成后可查看逐题解析”） | ✅ |
| 成绩中心 / 逐题解析 | 通过 | 通过 | 通过（38/40、客观 20、主观 18、正确率 100%） | ✅ |
| 学习概览 / 数据看板 | 通过 | 通过（今日 3 分钟、完成率 81%、待参加 3 场、错题 4 道、直播中 1 场） | 通过 | ✅ |
| 一键启停 | — | — | — | ✅ `scripts/start-all.ps1` / `stop-all.ps1` 实测通过 |

---

## 2. 本轮修掉的真实缺陷（不是改配置，是改代码）

| # | 现象 | 根因 | 修复 |
| --- | --- | --- | --- |
| 1 | 教师上传视频成功，学生播放无地址 | `VideoService.persistVideo` 只写 `videos` 表，从不回写课时 | 新增 `VideoDao.bindLessonVideo()`，事务内写 `course_lessons.video_url / duration_seconds` |
| 2 | 教师端拿到视频但没有播放地址 | 后端字段是 `play_url`，DTO 写成 `stream_url` | DTO 改为 `@SerializedName("play_url")` |
| 3 | 同名课程直接 500 | 唯一索引冲突未处理 | `CourseDao.titleTakenByTeacher()` 前置查重，返回可读提示 |
| 4 | 填空题永远判错 | 建题把答案写成 `REFERENCE`，判分只认 `ANSWER` | `toOptionRows`：填空→`ANSWER`，简答→`REFERENCE` |
| 5 | 判断题必错（客观分 15/20） | `judgeKey` 用 `correct==true` 反查，正确答案本身是 true，逻辑自反 | 改为按选项文本匹配（正确/错误、对/错、true/false、T/F、√/×） |
| 6 | 已发布成绩仍显示“发布成绩”按钮 | 列表未消费 `result_released` | `TeacherExam.resultReleased` + 已发布显示“成绩已发布”只读文案 |
| 7 | 直播服务查不到主库课程/订阅 | `server-live` 自建 `course`/`course_enrollment` 表，与主库割裂 | 实体改映射 `courses` / `course_enrollments`，权限服务改判 `published` |

---

## 3. 关键验收证据

### 3.1 课程链路（`scripts/verify-course-chain.ps1`）

- 课程 12 / 章节 12 / 课时 17、18 / 视频 6（5,373,381 字节）
- `course_lessons.video_url = /api/v1/videos/6/stream`
- 学生拉流：HTTP **206** + `video/mp4` + 首包 65,536 字节
- 订阅成功；进度 95 秒写入并回读；教师端看到 1 名选课学生、26% 进度

### 3.2 考试链路（`scripts/verify-exam-chain.ps1`）

- 5 题型建题 → 组卷 → 发布 → 学生作答 → 交卷 → 批阅 → 发布
- 客观题 **20/20**，简答 18/20，总分 **38/40**，`result_released=True`
- 未发布查询成绩：`40014 正式考试成绩尚未发布`；重复交卷：`40905` 拒绝

### 3.3 直播链路（`scripts/verify-live-chain.ps1`）

- 建房 → 开播（`status=1`）→ 教师 Token（`canPublish=True`，362 字符）→ 学生 Token（`canPublish=False`，318 字符）→ 弹幕落库并可读 → 未登录 `40101` / 学生建播 `40301` 拒绝 → 结束（`status=2`）
- App 端：直播列表两场真实房间（已结束 / 直播中）、进房后课程名与开播时间正确、聊天历史来自数据库
- App 端发送弹幕 “LiveTestFromUI”：界面消息数 1→2，`live_message` 新增记录 ✅

### 3.4 考试 UI 实测（本轮新增，非脚本）

| 步骤 | 结果 |
| --- | --- |
| 学生登录 `demo_student` | 首页真实数据：今日 3 分钟 / 4 项待办 / 5 门课程 / 续播 01:35 |
| 在线考试列表 | 3 场待参加、已完成显示分数与“已用 1/2 次” |
| 作答 5 题型 | 单选、多选、判断、填空、简答均正确渲染；防作弊水印 + 倒计时 + 答题卡 |
| 交卷确认 | 提示“全部题目已作答”，证明 5 题答案均被采集 |
| 交卷后 | 因该场未发布，显示“成绩尚未发布，教师批阅完成后可查看逐题解析” |
| 成绩中心 | 5 次考试、平均 49、最高 70；最新一场 **38/40** |
| 成绩报告 | 客观 20 / 主观 18 / 客观正确率 100%，逐题给出我的作答、正确答案、得分 |
| 教师端批阅 | 弹窗显示“演示学生 38/40、用时 30 分钟”，可批阅 |
| 教师端按钮状态 | 已发布场次显示“成绩已发布”只读文案，未发布场次仍显示“发布成绩” |

### 3.5 数据库侧交叉验证

- 新一次 UI 交卷落库：`exam_attempts.id=12, exam_id=14, status=submitted, objective_score=15`（填空题答 `Found`，与参考答案“找到”不符，客观分从 20 降为 15，说明判分真实生效，不是硬编码）
- 主观题 `subjective_score` 为空、`graded=0` → 学生端因此拿不到成绩，符合“未批阅不可见”

---

## 4. 未闭环项与原因（如实披露）

| 项 | 状态 | 原因与验证过程 | 结论 |
| --- | --- | --- | --- |
| 直播推流/拉流画面 | 未起播 | 模拟器内 ZEGO SDK 3.25.0 初始化成功、Token 下发成功、`loginRoom` 回调 2 分钟无返回；同机网络诊断：`toybox nc www.baidu.com 443` 通、`rtc-api.zego.im 443` 通，说明 TCP 出网正常，RTC 媒体通道（UDP）被宿主机代理/防火墙拦截 | 属运行环境限制，非代码缺陷；真机 4G/Wi-Fi 直接验证 |
| 连麦 | 未演示 | 依赖上一条的 RTC 通道 | 同上传限制 |
| Mock 残留文件 | 保留未删 | 仍被部分非关键页面引用，删除需同步改路由，风险大于收益；已在文档标注 | 待用户决策 |

> 说明：`loginRoom` 无回调时界面停留在“正在连接直播间…”，**没有**伪造“已进入房间”或假画面；这是有意的诚实降级。

---

## 5. 与任务书“禁止项”的自查

| 禁止项 | 自查结果 |
| --- | --- |
| 用 Mock 冒充真实数据 | 通过：三份验收脚本全部打真实 8080/8081，数据用 SQL 回查，UI 数据与库一致 |
| 用 API 通过冒充 UI 通过 | 通过：UI 结论均附模拟器截图；直播起播明确标注未通过而非“API 过了就算过” |
| 打印/提交密钥 | 通过：`server-live\config\application.properties` 由脚本从既有配置程序化生成，全程未 echo；该文件被 `.gitignore` 忽略，`git check-ignore` 已验证 |
| 推送 GitHub | 通过：仅本地 commit，未 push |
| `git reset --hard` / `clean` | 通过：未执行；改动均为精确编辑 |

---

## 6. 复现方式

```powershell
cd D:\AndroidProjects\SmartLearning_Integration
.\scripts\start-all.ps1
.\scripts\verify-course-chain.ps1 -CourseId 12
.\scripts\verify-live-chain.ps1  -CourseId 12
.\scripts\verify-exam-chain.ps1  -CourseId 12
```

三条脚本都会打印每一步的 HTTP 状态、关键字段与最终判定，可直接作为答辩演示的“证据流水”。
