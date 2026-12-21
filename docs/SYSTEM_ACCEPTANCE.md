# 知行课堂 SmartLearning 系统验收报告

- 验收日期：2026-12-21
- 验收环境：Windows + Tomcat 9.0.115 + MySQL 8.4.8 + Android 模拟器 Pixel_5（API 30, Android 11）
- 验收方式：真实后端 + 真实数据库 + 模拟器人工点测，逐个页面截图留证
- 账号：学生 `demo_student / Student123456`，教师 `demo_teacher / Teacher123456`

结论：**核心教学闭环通过**；直播、AI 助教标为“未验证”，教师端课程/资料建设标为“部分验证”。以下逐项给出结论与证据。

---

## 1. 环境与部署验收

| 编号 | 验收项 | 判定 | 证据 |
| --- | --- | --- | --- |
| E-01 | 后端可离线构建，63 个单元测试全绿 | 通过 | `mvnw.cmd -B -o clean package`，surefire 报告合计 Tests run: 63 |
| E-02 | WAR 可部署到 Tomcat 9 并启动 | 通过 | `scripts/deploy.ps1` + `scripts/start.ps1`，`catalina.2026-12-21.log` 无启动异常 |
| E-03 | 健康检查与数据库连通 | 通过 | `GET /api/v1/health`、`GET /api/v1/health/db` 返回正常 |
| E-04 | 数据库迁移可重复执行 | 通过 | `init-db.ps1` 重复执行无报错（V004 为幂等迁移） |
| E-05 | Android 可构建并安装 | 通过 | `gradlew assembleDebug` + `adb install -r` 成功 |

## 2. 学生端验收

| 编号 | 验收项 | 判定 | 实测现象 |
| --- | --- | --- | --- |
| S-01 | 登录 / 退出 | 通过 | `demo_student` 登录进入首页；个人中心退出后回到登录页 |
| S-02 | 首页数据真实 | 通过 | 今日学习、待完成 3 项、3 门课程、继续学习、最新公告均来自后端 |
| S-03 | 待办详情-考试分流 | 通过（本次修复） | 点“参加《自动验收考试》”→ 详情显示考试信息 + “去考试”按钮，可进入考前须知 |
| S-04 | 考试作答 | 通过 | 显示倒计时、考生水印、题目卡、答题卡；客观题可选中，简答可输入 |
| S-05 | 交卷 | 通过 | 二次确认后提交，跳转成绩报告页；未发布时提示“成绩尚未发布” |
| S-06 | 成绩查看 | 通过 | 教师发布后显示 70 分、客观 50 / 主观 20、逐题我的答案与正确答案、解析 |
| S-07 | 课程 / 学习 / 社区 / 我的 | 通过（抽样） | 各 Tab 可进入，列表有真实数据；未逐条校验每门课内容 |
| S-08 | 待办详情-直播类型 | 通过（提示态） | 显示“请在课程详情 → 直播入口进入” |

## 3. 教师端验收

| 编号 | 验收项 | 判定 | 实测现象 |
| --- | --- | --- | --- |
| T-01 | 工作台 | 通过 | 4 门课程 / 1 名学生 / 7 场考试 / 1 场直播 / 近期课程 / 暂无待处理讨论 |
| T-02 | 题库管理 | 通过 | 列表为真实题目；5 种题型筛选；简答题不再错显“A. 参考答案” |
| T-03 | 考试管理列表 | 通过 | 7 场考试，状态（已发布/草稿）、人数正确 |
| T-04 | 查看成绩 | 通过 | 显示学生、分数、格式化的提交时间“2026-12-21 08:37”、用时 20 分钟 |
| T-05 | 待批阅标识 | 通过（本次修复） | 未批阅答卷显示“待批阅 · 客观题 50”，不再显示 0/100 |
| T-06 | 批阅答卷 | 通过 | 客观题显示“系统判分 正确·得分 50/50”，主观题输入得分，含参考答案对照 |
| T-07 | 保存批阅 | 通过 | 输入 20 分保存后列表变为 70/100 |
| T-08 | 发布成绩 | 通过（接口验证） | `POST /teacher/exams/10/release` 返回“成绩已发布”，学生端随即可见 |
| T-09 | 学生学习情况 | 通过 | 3 条选课记录，含平均分与进度条；进度口径已改为按观看比例计算 |
| T-10 | 讨论管理 | 通过 | 列表显示待回复/已回复标签与回复数；详情可查看学生提问与回复、可隐藏/删除 |
| T-11 | 直播管理 | 未验证 | `server-live`（8081）未启动，开播与连麦未测 |
| T-12 | 课程建设（建课/章节/课时/资料上传） | 部分验证 | 页面可达、接口存在；未逐流程点击验收 |

## 4. 接口级验收（PowerShell 冒烟，真实响应）

| 步骤 | 接口 | 结果 |
| --- | --- | --- |
| 教师登录 | `POST /auth/login/password` | 返回 access_token |
| 工作台 | `GET /teacher/dashboard` | course=4 student=1 exam=7 pending=0 |
| 建单选/简答题 | `POST /teacher/questions`（含 options / answer_key） | 创建成功，id 返回 |
| 建卷并发布 | `POST /teacher/exams`、`/publish` | 成功；重复题目返回 400 业务提示 |
| 学生可见考试 | `GET /exams` | 能看到新建考试 |
| 开始作答 | `POST /exams/{id}/start` | 返回 attempt |
| 提交 | `PUT /exam-attempts/{id}/answers`、`POST /submit` | 客观题自动得分 |
| 教师阅卷 | `GET /teacher/attempts/{id}`、`POST .../grade` | 主观分写入，总分 = 客观 + 主观 |
| 发布成绩 | `POST /teacher/exams/{id}/release` | 成功 |
| 学生查成绩 | `GET /exam-attempts/{id}/result` | score=70, graded=true, result_released=true |
| 讨论闭环 | 学生发帖 → 教师列表 PENDING → 回复后 REPLIED | 通过 |

## 5. 缺陷清单与处理结果

| 编号 | 缺陷 | 影响 | 处理 |
| --- | --- | --- | --- |
| D-01 | 教师端 7 个页面全部使用 Mock 数据 | 教师操作不落库，学生端看不到 | 新增 `TeacherRepository`，全部切换真实 API |
| D-02 | `questions` 缺 `enabled` 列 | 题库接口 500 | 新增幂等迁移 V004 |
| D-03 | 新建填空/简答无法保存参考答案 | 阅卷无参照 | `CreateQuestionRequest` 增加 `answerKey` |
| D-04 | 考试无法设置时间窗 | 学生可无限期作答 | 增加 `startAt/endAt`，统一转 UTC |
| D-05 | 同一题重复入卷导致 500 | 教师端白屏/报错 | 改为 400 业务提示 |
| D-06 | 简答题答案解析把“参考答案”当成选项 A | 题库列表显示错误 | 填空/简答不再返回选项，参考答案单列 |
| D-07 | 成绩弹窗显示原始 ISO 时间 | 可读性差 | 客户端格式化为本地 `yyyy-MM-dd HH:mm` |
| D-08 | 未批阅答卷显示 0/100 | 误判学生零分 | 显示“待批阅 · 客观题 N 分” |
| D-09 | 学生待办详情为“建设中”占位 | 无法从待办进入考试 | 按任务类型分流，考试直达考前须知 |
| D-10 | 学情进度按“已完成课时”计算，普遍 0% | 与学生端进度口径不一致 | 改为按观看比例折算 |
| D-11 | 教师“消息提醒”开关重启即失效 | 设置不持久 | 改为 `SharedPreferences` 持久化 |
| D-12 | 批阅弹窗复选框仅小方框可点 | 易误操作 | 整行可点击切换 |

## 6. 遗留问题（不阻塞验收）

1. 直播服务未启动，直播相关功能未验证。
2. AI 助教与推荐接口未实测（`AI_MODEL` 配置合法性待确认）。
3. 未执行 `lintDebug` 与 `testDebugUnitTest`，无 Android 侧静态与单测报告。
4. 学生端各业务页仅抽样验收，未逐页做边界用例（空数据、超时、断网）。
5. 库中存在验收测试数据，可按附录清理。

## 附录：验收测试数据清理（可选，执行前请备份）

```sql
-- 仅清理本次验收产生的考试与题目，请先备份
DELETE ea FROM exam_answers ea JOIN exam_attempts a ON a.id=ea.attempt_id
  JOIN exams e ON e.id=a.exam_id WHERE e.title LIKE '自动验收考试%';
DELETE a FROM exam_attempts a JOIN exams e ON e.id=a.exam_id WHERE e.title LIKE '自动验收考试%';
DELETE eq FROM exam_questions eq JOIN exams e ON e.id=eq.exam_id WHERE e.title LIKE '自动验收考试%';
DELETE FROM exams WHERE title LIKE '自动验收考试%';
DELETE qo FROM question_options qo JOIN questions q ON q.id=qo.question_id
  WHERE q.stem LIKE '自动验收题%';
DELETE FROM questions WHERE stem LIKE '自动验收题%';
DELETE FROM discussions WHERE title LIKE '自动验收%';
```
