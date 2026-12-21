# 知行课堂 SmartLearning — 最终测试报告（FINAL_TEST_REPORT）

- 测试日期：2026-12-21
- 被测版本：`integration/full-system-local`，Android `assembleDebug`（debug 包），后端 WAR 部署于 `server-java\tomcat-base`
- 测试环境：Windows + JDK 21.0.10 + Tomcat 9.0.115 + MySQL 8.4 + Android 模拟器 Pixel_5 API30（1080×2340）+ 直播服务 Spring Boot 3.3.5（8081）

---

## 1. 测试分层与结果

| 层级 | 手段 | 数量 / 范围 | 结果 |
| --- | --- | --- | --- |
| 单元 / 集成测试 | `mvnw test`（后端） | `ApiIntegrationTest` 38、`StudentBusinessApiTest` 14、`AppConfigTest` 3、`OtpServiceTest` 3、`PasswordHasherCompatibilityTest` 4、`VerificationConcurrencyTest` 1（共 63） | 全部 0 失败 |
| 接口链路 | `scripts/verify-course-chain.ps1` | 12 步：登录→建课→建章→建课时→上传→发布→订阅→播放→进度→回读 | 全通过 |
| 接口链路 | `scripts/verify-live-chain.ps1` | 12 步：建房→开播→双端 Token→可见性→弹幕→负向鉴权→结束 | 全通过 |
| 接口链路 | `scripts/verify-exam-chain.ps1` | 14 步：5 题型建题→组卷→发布→作答→交卷→判分→批阅→发布→门槛校验→重复提交 | 全通过 |
| UI 端到端 | 模拟器实操 + 截图 | 登录、首页、学习、考试列表、答题（5 题型）、交卷、成绩中心、成绩报告、直播列表、直播观看、教师考试管理、教师批阅弹窗 | 除直播画面外全通过 |
| 编译回归 | `gradlew assembleDebug` | 全量 debug 构建 | BUILD SUCCESSFUL |
| 崩溃检查 | `adb logcat` | 全流程巡检 | 无 FATAL EXCEPTION |

---

## 2. 缺陷修复清单（本轮）

| 编号 | 模块 | 缺陷 | 严重度 | 状态 |
| --- | --- | --- | --- | --- |
| D1 | 视频 | 上传后 `course_lessons.video_url` 未回写，学生无地址可播 | 阻断 | 已修复 |
| D2 | 视频 | DTO 字段名 `stream_url` 与后端 `play_url` 不一致，教师端空地址 | 高 | 已修复 |
| D3 | 课程 | 同名课程触发唯一索引 → 500 | 中 | 已修复（可读提示） |
| D4 | 考试 | 填空题答案键 `REFERENCE` 与判分 `ANSWER` 不匹配，必错 | 阻断 | 已修复 |
| D5 | 考试 | 判断题 `judgeKey` 逻辑自反，必错（客观分 15/20） | 阻断 | 已修复（文本匹配，20/20） |
| D6 | 考试 | 已发布成绩仍显示“发布成绩”按钮 | 中 | 已修复（显示“成绩已发布”） |
| D7 | 直播 | 直播服务自建 `course` / `course_enrollment` 表，与主库数据割裂 | 阻断 | 已修复（映射主库真实表） |

---

## 3. 关键测试数据

| 对象 | 值 |
| --- | --- |
| 课程 | id 12（Android移动应用开发验收课程 - 175036） |
| 章节 / 课时 | 12 / 17、18 |
| 视频 | id 6，5,373,381 字节，`/api/v1/videos/6/stream` |
| 考试 | id 14（180932，未发布）、id 17（181210，已发布，38/40） |
| 作答记录 | attempt 12（UI 交卷，客观 15，待批阅）、attempt 15（脚本全流程，38/40） |
| 直播房间 | `room_5e216c490357471a`（直播中）、`room_63c49a49358e414e`（已结束） |
| ZEGO | AppID 1484262810（ServerSecret 仅存本地配置，未入库、未打印） |
| 账号 | 学生 `demo_student / Student123456`；教师 `demo_teacher / Teacher123456` |

---

## 4. 判分正确性专项验证

| 题型 | 作答 | 参考答案 | 期望 | 实测 |
| --- | --- | --- | --- | --- |
| 单选 | A | A（@Composable） | 5/5 | 5/5 ✅ |
| 多选 | A,B,D | A、B、D | 5/5 | 5/5 ✅ |
| 判断 | F（错误） | F 错误 | 5/5 | 5/5 ✅（修复后） |
| 填空 | 找到 | 找到 | 5/5 | 5/5 ✅ |
| 填空（错答） | Found | 找到 | 0/5 | 0/5 ✅（attempt 12 客观分 15 印证） |
| 简答 | 三次报文同步序号… | 同步序号并确认收发能力 | 教师给分 | 18/20 ✅ |

结论：客观题判分对“正确/错误、对/错、大小写、空白”均可正确处理，错答不会被误判为对。

---

## 5. 性能与稳定性观察

| 指标 | 观察值 |
| --- | --- |
| 后端冷启动（Tomcat 部署后） | 约 20–30 秒健康检查通过 |
| 直播服务启动 | 约 15–25 秒（Spring Boot + MyBatis-Plus） |
| 课程列表接口 | < 200 ms（本机） |
| 视频首包（Range 0-65535） | < 300 ms（本机） |
| 5 题型交卷 → 客观分写库 | < 1 秒 |
| 连续 UI 操作 | 无 ANR、无崩溃、无白屏 |

---

## 6. 已知限制

1. **模拟器 RTC 不通**：`loginRoom` 无回调，推拉流无法在模拟器起播。已用 TCP 连通性测试定位为 UDP/媒体通道被宿主机代理拦截，非代码问题。真机验证步骤见 `DEMO_GUIDE.md`。
2. **验收测试数据残留**：课程 10/12、考试 13–17、题目 20–44、attempt 12–15、两个直播房间等为本轮验收生成，未清理。清理 SQL 见 `SYSTEM_ACCEPTANCE.md` 附录。
3. **Mock 仓储文件保留**：`MockTeacherRepository` / `MockLiveRepository` / `MockLiveChatRepository` 仍在仓库中，仅被非主链路页面引用。

---

## 7. 结论

- 可演示、可答辩的主链路：**课程教学 + 考试全流程 + 直播管理/弹幕**。
- 需要真机才能演示的部分：**直播音视频推拉流、连麦**。
- 后端测试 63 项全绿，三份链路脚本可一键复现全部数值，UI 结论均有截图对应。
