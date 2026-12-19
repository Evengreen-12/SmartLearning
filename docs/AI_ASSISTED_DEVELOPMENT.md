# AI 辅助开发记录

本文档记录本次学生端全栈改造中由 AI 生成/修改的模块、人工检查方式、测试证据与仍需人工确认的事项。

## 1. 参与范围

| 层 | 模块 | 生成方式 | 人工检查 |
| --- | --- | --- | --- |
| 数据库 | `migrations/V002__student_business_schema.sql`、`seed.sql`、`init-db.ps1` | AI 生成 | 逐表核对字段/外键；实际执行 init-db 并查询 MySQL |
| 后端 | `BusinessApiServlet`、Service、DAO、DTO | AI 生成 | 编译 + 63 项集成测试 + 真实 HTTP 调用 |
| Android 网络层 | `data/remote/*`、`data/repository/*` | AI 生成 | 对照后端 DTO 字段逐项核对；编译 + 模拟器真实请求 |
| Android UI | 17 个学生端页面替换数据源、考试答题页、AI 助手页 | AI 修改 | 保留原布局与主题；模拟器截图核对首页/视频页 |
| 文档 | docs/*.md | AI 生成 | 与源码、测试输出逐项比对 |

## 2. 人工检查方式

1. **静态核对**：DTO 字段使用 `@SerializedName` 显式映射后端 snake_case，避免默认命名策略差异。
2. **接口核对**：`StudentApi` 的路径与 `BusinessApiServlet` 路由逐条对照。
3. **权限核对**：所有接口身份来自 `AuthFilter` 的 `CurrentAuth`，客户端不提交 `user_id/role`。
4. **测试证据**：
   - 后端 `mvnw.cmd test`：63 项全部通过；
   - Android `testDebugUnitTest`：59 项全部通过；
   - 真实环境：MySQL 持久化、考试交卷、重复交卷 409、AI 未配置 503。
5. **编码核对**：发现 PowerShell 管道导致中文变 `?` 后，改为 cmd 重定向并重新建库校验 HEX 字节。

## 3. 关键测试证据

| 验证项 | 命令/方式 | 结果 |
| --- | --- | --- |
| 后端构建 | `mvnw.cmd test` | 63/63 通过 |
| Android 构建 | `gradlew :app:assembleDebug` | BUILD SUCCESSFUL |
| Android 单测 | `gradlew :app:testDebugUnitTest` | 59/59 通过 |
| Lint | `gradlew :app:lintDebug` | 1 个预期错误（targetSdk=30），其余已修复 |
| 数据库编码 | `SELECT HEX(title) FROM courses` | `E9AB98...`（正确 UTF-8） |
| 考试链路 | 真实 API：start → answers → submit → result | 客观题 40 分，未批阅 `graded=false` |
| AI 未配置 | `POST /ai/chat` | 503 / 50301，未伪造回答 |
| 模拟器 | Pixel 5（API 36）安装 APK | 登录 + 首页真实数据正常 |

## 4. 仍需人工确认

- **教学/答辩口径**：AI 参与实现的比例与说明方式，需按课程要求自行补充。
- **视频播放**：本机模拟器无外网，Google 样例视频未实际播放；需在可联网环境确认。
- **AI 真实回答**：需配置 `AI_BASE_URL / AI_API_KEY / AI_MODEL` 后人工验证一次。
- **直播**：需部署 MediaMTX 并确认 `stream_url` 可播放。
- **UI 设计**：保留队友原设计，未做视觉改版；如需调整请与设计者确认。
- **Android 11（API 30）**：本机仅安装 API 36 模拟器，API 30 兼容性需在课程指定镜像上再跑一次。

## 5. 不允许的行为（本次已遵守）

- 未伪造接口成功、未把未运行功能标注为 PASS；
- 未硬编码 API Key / 数据库密码 / JWT 密钥；
- 未修改包名、applicationId、Gradle 主版本；
- 未合并或推送 main/dev；
- 未 DROP DATABASE，未删除真实用户与认证数据。
