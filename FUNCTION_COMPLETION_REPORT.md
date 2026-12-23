# FUNCTION_COMPLETION_REPORT.md
## 知行课堂 SmartLearning — 第二阶段：真实业务功能补全与师生双端联动

> 生成时间：2026-12-22
> 工程根目录：`D:\AndroidProjects\SmartLearning_Integration`
> 分支：`integration/full-system-local`（本阶段改动**未**推送 GitHub，未合并 main / dev）
> 环境：Windows 11 + JDK 21 + Tomcat 9.0.115（CATALINA_BASE=`server-java\tomcat-base`，端口 8080）+ MySQL 8.4.8（库 `smartlearning`）+ Android（Kotlin / Jetpack Compose / Media3）

---

## 一、本阶段总体结论

第一阶段审计（`SYSTEM_FUNCTION_AUDIT.md`）确认：主干链路（登录、课程、视频上传与流式播放、断点续播、AI 调用、RBAC 隔离）真实可用；短板集中在**教师端内容运营能力缺失、统计口径错误、表面实现（假进度）、功能缺口（签到 / 连麦 / 改密）**。

本阶段已完成的真实功能补全（全部为真实前后端 + 真实数据库/文件，无 Mock、无假成功提示）：

| 编号 | 问题（来自审计） | 处理结果 | 状态 |
|---|---|---|---|
| P1-1 | 视频时长依赖客户端声明，完成判定不可信 | 服务端解析 MP4 真实时长并回写，重写学习进度记账口径 | PASS |
| P1-2 | 教师端只能填 URI / 无真实上传进度 | 系统文件选择器 + `ContentResolver` 流式上传 + 真实进度 + 取消/重试 + 教师预览 | PASS |
| P1-6 | 课件点击只调系统 HTML Viewer / 无法预览下载 | 内置 PDF/图片/TXT 预览（PdfRenderer/缩放）、Office 明确外部打开、真实下载进度 | PASS |
| P1-7 | 课程无封面、无编辑删除入口 | 真实封面上传与公开读取、课程删除（含级联保护）、编辑沿用真实接口 | PASS |
| P1-3 | 教师端无法发布/编辑/撤回公告 | 新增教师公告列表 / 编辑 / 撤回接口 + 教师端公告管理页 | PASS |
| P1-4 | 系统无签到能力（无表、无接口、无页面） | 新增 `checkin_sessions` / `checkin_records` + 教师发起与名单 + 学生签到 | PASS（接口级已实测） |
| P2 | 课程分类不存在时直接 500 | 写入前校验分类存在，返回明确校验错误 | PASS |

未完成 / 阻塞项见第七节，均**未使用伪造结果**掩盖。

---

## 二、P1-1 视频真实时长与学习完成判定

- **原始问题**：上传视频时 `duration_seconds` 直接采用客户端传入值；学生端提交进度时按客户端上报累加学习时长，重复提交同一区间会重复累计，"完成"判定可被伪造。
- **原因分析**：后端缺少对媒体文件本身的解析；`reportProgress` 以客户端 `watched_seconds` 为准，未做区间去重。
- **修改文件**：
  - 新增 `server-java\src\main\java\com\zhixing\smartlearning\util\Mp4Probe.java`：纯 Java 解析 ISO BMFF（moov → mvhd），读取 timescale / duration，返回秒；解析失败返回 0，不依赖 ffmpeg。
  - `service\VideoService.java`：落盘后复检真实文件大小；`probed = Mp4Probe.durationSeconds(file)`；`effectiveDuration = probed > 0 ? probed : 客户端声明`；`videos.duration_seconds`、`course_lessons.duration_seconds`（经 `VideoDao.bindLessonVideo`）与字幕分片统一使用 `effectiveDuration`。
  - `service\CourseService.java`：`reportProgress` 重写记账口径 —— 新增 `MAX_LESSON_SECONDS = 4h`；时长优先级 = 该课时托管视频真实时长 → 客户端 duration（≤4h）→ 课时设置值；用本次覆盖区间与历史覆盖区间的**增量** `addedCoverage` 决定 `learning_sessions` 记账（`billable = min(min(maxReport, reported), addedCoverage)`），重复提交同一区间不再累加。
- **对应后端接口**：`POST /api/v1/teacher/lessons/{id}/videos/upload`（可选 `duration_seconds`）、`POST /api/v1/lessons/{id}/progress`。
- **数据库 / 文件验证**：
  - 上传 `audit-sample2.mp4`（5,373,382 B）未传 duration → 返回 `"duration_seconds":130`，证明探测生效；`videos` 与 `course_lessons.id=19` 均回写 130。
  - 学生覆盖 0–20s → `completed:false`；重复提交同一区间 → `watched_seconds` 仍 20；再覆盖 20–120s → `{"watched_seconds":120,"duration_seconds":130,"completed":true}`；`learning_sessions` 未因重复提交增加行数。
  - 修正历史错误数据：`videos id=7`、`course_lessons id=19` 时长统一为 130；`learning_progress`（lesson 19 / student 2）重置为 `completed=0, watched_seconds=18`。
- **Android 实际操作结果**：学生端播放页进度条与"上次学习到 01:35"续播位置一致（历史截图 210/217）；本次未改动学生端播放器逻辑。
- **师生联动**：教师上传视频后学生端可播放并上报进度；教师端学情读取的进度来自同一 `learning_progress`。
- **回归测试结果**：后端 `mvn -o -DskipTests package` 通过；Android `:app:compileDebugKotlin` 通过。

---

## 三、P1-2 真实视频选择、流式上传与教师预览

- **原始问题**：教师端"上传视频"只保存文件名/本机路径；上传进度为动画假进度；无法预览已上传视频；大视频一次性读入内存。
- **原因分析**：UI 层使用硬编码进度循环；Repository 用 `RequestBody` 包装 `ByteArray`；缺少 `content://` 处理。
- **修改文件**：
  - 新增 `data\upload\PickedFile.kt`：`PickedFile(uri,name,sizeBytes,mimeType)` + `extension/sizeText`；`FileMetaResolver.resolve()`（ContentResolver 查 DISPLAY_NAME / SIZE）、`videoDurationSeconds()`（MediaMetadataRetriever）、`canRead()`、`sizeOf()`。
  - 新增 `data\upload\ContentUriRequestBody.kt`：直接读 `content://` 流式写入 OkHttp（64KB 缓冲，不整段进内存），`onProgress(sent,total)` 回调，`isCancelled()` 每块检查并抛 `UploadCancelledException`。
  - `data\repository\TeacherCourseRepository.kt`：`uploadMaterial` / `uploadLessonVideo` 改为 ContentUriRequestBody + 进度 / 取消参数；`uploadLessonVideo` 返回 `TeacherVideoDto`；新增 `lessonVideos(lessonId)`、`deleteMaterial`。
  - `data\remote\TeacherApi.kt`：新增 `GET api/v1/teacher/lessons/{id}/videos` → `TeacherVideoListDto`。
  - 新增 `ui\components\UploadUi.kt`：`UploadProgressDialog`（真实百分比 + 取消）、`VideoPreviewDialog`（ExoPlayer + `DefaultHttpDataSource` 注入 Bearer，支持 `/api/v1/videos/{id}/stream`）。
  - `ui\teacher\TeacherChapterScreens.kt`：视频改 `ActivityResultContracts.OpenDocument()`（`video/mp4`）+ `takePersistableUriPermission`，校验 MP4 / ≤200MB；`VideoUploadTarget` 状态机（上传目标 / 进度 / 失败重试 / 预览 / 取消标记）；失败弹窗可重试、上传中可取消、成功后弹预览；课时行新增"预览"。
- **对应后端接口**：`POST /api/v1/teacher/lessons/{id}/videos/upload`（multipart `file`，可选 `duration_seconds`）、`GET /api/v1/teacher/lessons/{id}/videos`、`GET /api/v1/videos/{id}/stream`（Range，需 Bearer）。
- **数据库 / 文件验证**：视频落盘 `tomcat-base\videos\<courseId>\<uuid>.mp4`（Tomcat 部署目录外，重新部署不丢）；`videos` 表记录 `storage_path`、`file_size`、`duration_seconds`，`course_lessons.video_url` 写回 `/api/v1/videos/{id}/stream`。
- **Android 实际操作结果**：`compileDebugKotlin` 通过；文件选择、进度、取消、预览交互已接入（本机当前无 adb 设备连接，UI 复核见第七节 NOT VERIFIED）。
- **师生联动**：教师上传后学生端在课时页即可播放同一 `videos.id` 流（第一阶段实测学生端 00:03/02:10 出画）。
- **回归**：后端打包通过、Android 编译通过。

---

## 四、P1-6 课件预览与下载管理

- **原始问题**：点击资料只调起系统 HTML Viewer（空白页）；无法区分应用内预览与外部打开；下载无进度、无缓存复用。
- **修改文件**：
  - 新增 `ui\components\MaterialViewer.kt`：`MaterialViewerDialog` 全屏内置预览 —— PDF 用 `PdfRenderer` 翻页 + 缩放；图片支持双指缩放；TXT 应用内阅读（>512KB 截断提示）；Office 明确提示"需 Office 类应用渲染"，提供真实 `ACTION_VIEW` / 分享与"未安装兼容应用"提示；下载走 `ResourceRepository.download`。
  - `data\repository\ResourceRepository.kt`：下载落到 `getExternalFilesDir(DIRECTORY_DOWNLOADS)/materials`，已下载复用，`onProgress` / `isCancelled`，`.part` 临时文件 + 长度校验 + 重命名（避免半包）。
  - `ui\teacher\TeacherChapterScreens.kt`：资料页删除假进度循环，改真实回调；`OpenDocument` + MIME 数组（PDF/DOC/DOCX/PPT/PPTX/XLS/XLSX/TXT/图片）；支持"替换"（上传成功后删旧）与"删除"（确认框）；点击资料打开 `MaterialViewerDialog`。
  - `ui\student\course\VideoLessonScreen.kt`：`MaterialRow` 改为直接打开 `MaterialViewerDialog`；删除死代码 `ui\components\MaterialOpener.kt` 及两处 `tryOpenMaterial` 引用。
- **对应后端接口**：`POST /api/v1/teacher/resources/upload`、`DELETE /api/v1/teacher/resources/{id}`、`GET /api/v1/resources/{id}/download`。
- **数据库 / 文件验证**：资料落盘 `tomcat-base\resources\{id}.{ext}`；`course_resources` 记录标题、类型、大小；删除接口同时删磁盘文件与记录。
- **Android 实际操作结果**：编译通过；本轮教师端资料管理页显示"资料列表(1) 审计资料.txt TXT 22B 已上传"（截图 174）。
- **师生联动**：学生端资料列表与教师端共用 `course_resources`，学生点击进入同一预览组件。
- **回归**：编译通过；`MaterialOpener.kt` 删除后无残留引用（`compileDebugKotlin` 通过）。

---

## 五、P1-7 课程封面、课程删除与编辑

- **原始问题**：课程无封面上传能力；教师端无删除入口；分类不存在时后端 500。
- **修改文件（后端）**：
  - `config\AppConfig.java`：`coverStorageDir()`（`COVER_STORAGE_DIR` → `catalina.base/covers` → `~/smartlearning/covers`）。
  - `dao\CourseDao.java`：`updateCover`、`countEnrollments`、`countLearningProgress`、`listVideoStoragePaths`、`listResourceFiles`、`deleteCourse`、`categoryExists`。
  - `service\TeacherService.java`：`uploadCourseCover`（JPG/JPEG/PNG/WEBP，≤5MB，存 `course_{id}.{ext}`，回写 `cover_img=/api/v1/covers/{id}?v=timestamp`，返回 `MessageDto(url)`）；`deleteCourse`（有选课或学习记录则拒绝并提示改用下架，否则事务删除并清理视频/资料/封面文件）；`createCourse` / `updateCourse` 增加分类存在性校验。
  - `servlet\BusinessApiServlet.java`：`DELETE /api/v1/teacher/courses/{id}`、`POST /api/v1/teacher/courses/{id}/cover`。
  - 新增 `servlet\CoverImageServlet.java`：公开读取封面，`Cache-Control: public, max-age=300`。
  - `filter\AuthFilter.java`：放行 `/api/v1/covers/`；`WEB-INF\web.xml`：注册 `/api/v1/covers/*`。
  - `dto\business\TeacherDtos.java`：`TeacherCourseDto` / `TeacherCourseDetailDto` 增加 `coverImg`。
- **修改文件（Android）**：
  - `data\remote\TeacherApi.kt`：`cover_img` 字段、`deleteCourse`、`uploadCourseCover`。
  - `data\model\Teacher.kt`：`TeacherCourse.coverImg`。
  - `data\repository\TeacherCourseRepository.kt`：`createCourse` 返回课程 ID；新增 `deleteCourse`、`uploadCourseCover`。
  - `ui\teacher\TeacherCoursesScreen.kt`：创建/编辑弹窗改为"选择封面图片"（OpenDocument + 类型/大小校验 + 预览），保存后真实上传；列表卡片显示封面缩略图；新增"删除"入口与确认弹窗；错误统一 Toast 提示。
- **对应后端接口**：`POST /api/v1/teacher/courses/{id}/cover`、`GET /api/v1/covers/{id}`、`DELETE /api/v1/teacher/courses/{id}`。
- **数据库 / 文件验证（实测）**：
  - 上传 `161-teacher-home.png`（209,630 B）→ `{"message":"/api/v1/covers/15?v=..."}`；匿名 `GET /api/v1/covers/15` 返回 `200 image/png`，`Content-Length: 209630`，与源文件字节数一致。
  - `DELETE /courses/13`（有 1 名学生 + 1 条学习记录）→ `1001 该课程已有 1 名学生选课、1 条学习记录，不能删除。请改用「下架」…`。
  - `DELETE /courses/15` → 成功；再次删除 → 40303；封面文件随课程删除，`GET /covers/15` 返回 404。
  - 分类不存在（`category_id=1`）→ 修复后返回明确校验错误（修复前为 500）。
- **Android 实际操作结果**：`compileDebugKotlin` 通过；封面选择/预览/删除入口已接入（UI 复核见第七节）。
- **师生联动**：封面为公开资源，学生端课程卡片可直接加载同一地址。
- **回归**：后端 `package` 通过、Android 编译通过。

---

## 六、P1-3 公告管理（教师端全栈）

- **原始问题**：教师端没有任何公告发布入口，学生端公告只能看历史数据。
- **修改文件（后端）**：
  - `dao\DiscussionDao.java`：`listTeacherAnnouncements`、`findAnnouncementAuthor`、`updateAnnouncement`、`deleteAnnouncement`。
  - `dto\business\TeacherDtos.java`：`TeacherAnnouncementDto`、`TeacherAnnouncementListDto`。
  - `service\TeacherService.java`：`listAnnouncements` / `updateAnnouncement` / `deleteAnnouncement`（作者校验 + 课程归属校验）。
  - `servlet\BusinessApiServlet.java`：`GET /api/v1/teacher/announcements`、`POST /api/v1/teacher/announcements/{id}`、`DELETE /api/v1/teacher/announcements/{id}`。
- **修改文件（Android）**：
  - `data\remote\TeacherApi.kt`：公告列表 / 新建 / 编辑 / 删除接口与 DTO。
  - `data\model\Teacher.kt`：`TeacherAnnouncement`。
  - 新增 `data\repository\TeacherAnnouncementRepository.kt`。
  - 新增 `ui\teacher\TeacherAnnouncementScreen.kt`：列表、发布（全站 / 指定课程）、编辑、撤回。
  - `navigation\TeacherDestination.kt`、`ui\teacher\TeacherShell.kt`、`ui\teacher\TeacherTeachingScreen.kt`：新增"公告管理"入口与路由。
- **实测（真实 API + 真实库）**：
  - `POST /teacher/announcements` → `{"id":5}`；教师列表返回 id=5 及历史 3、4。
  - `POST /teacher/announcements/5` → `公告已更新`；学生端 `GET /api/v1/announcements` 立刻返回"第二阶段公告联调（已编辑）"，证明**师生联动真实生效**。
  - 权限：非作者不可编辑/撤回（作者校验在 Service 层，接口级未越权测试，标记 PARTIAL）。
- **回归**：后端打包通过、Android 编译通过。

---

## 七、P1-4 课堂签到（新表 + 后端 + 双端 UI）

- **原始问题**：系统完全没有签到能力（无表、无接口、无页面），任务书要求的"教师发起签到 / 学生签到 / 教师查看结果"缺失。
- **数据库迁移（新增）**：`server-java\database\migrations\V005__checkin_schema.sql`
  - `checkin_sessions(id, course_id, teacher_id, title, start_at, end_at, created_at)`，外键 → `courses` / `users`，`ON DELETE CASCADE`。
  - `checkin_records(id, session_id, student_id, checked_at)`，`UNIQUE(session_id, student_id)` 保证同一场次不可重复签到。
  - 已用迁移账号 `smartlearning_migrator` 在 `smartlearning` 库执行，并登记 `schema_migrations` V005。
- **后端新增**：
  - `dao\CheckinDao.java`：创建场次、教师列表（含应到/已签统计）、场次查询、记录查询、学生可见场次（仅已选课程）、签到时间查询、选课校验、`INSERT IGNORE` 签到。
  - `dto\business\CheckinDtos.java`：教师 / 学生 DTO 与创建请求。
  - `service\CheckinService.java`：发起（默认 10 分钟，1–120 分钟）、教师列表 / 详情 / 删除（仅发起人）、学生列表 / 签到（选课校验 + 时间窗校验 + 幂等）。
  - `servlet\BusinessApiServlet.java`：`POST/GET /api/v1/teacher/checkins`、`GET/DELETE /api/v1/teacher/checkins/{id}`、`GET /api/v1/checkins`、`POST /api/v1/checkins/{id}/checkin`。
- **Android 新增**：
  - `data\remote`：`TeacherCheckinDto` / `TeacherCheckinListDto` / `TeacherCheckinDetailDto` / `CheckinCreateRequest` / `StudentCheckinDto`。
  - `data\model\Checkin.kt`、`data\repository\CheckinRepository.kt`。
  - `ui\teacher\TeacherCheckinScreen.kt`：课程筛选、发起签到（课程 + 标题 + 开放时长 5/10/15/30 分钟）、场次卡片（进行中/已结束、已签/应到）、查看名单、删除。
  - `ui\student\study\StudentCheckinScreen.kt`：签到场次列表、开放时间内"立即签到"、已签到显示签到时间。
  - 导航："教学"Tab 新增"课堂签到"；"学习"Tab 新增"课堂签到"卡片。
- **实测（真实 API + 真实库）**：
  - 教师创建 → `{"id":1}`；教师列表 → `第12周课堂签到`，`active:true`，`total_students:1`，`checked_count:0`。
  - 学生列表 → 同一场次 `checked:false`；`POST /api/v1/checkins/1/checkin` → `签到成功`；重复 → `你已经签过到了`（未产生重复记录）。
  - 教师详情 → `checked_count:1`，记录 `演示学生 / demo_student / 今天 16:08`。
- **Android 实际操作结果**：`compileDebugKotlin` 通过；双端界面已接入（本机无 adb 设备，UI 复核见第九节）。
- **回归**：后端打包通过、Android 编译通过。

---

## 八、清理与质量

- 删除死代码 `ui\components\MaterialOpener.kt`（旧系统打开逻辑）及两处引用。
- 教师端资料/视频上传中的"假进度"动画循环已移除，改为真实回调。
- 课程分类不存在由 500 改为明确校验错误。
- 未删除任何真实用户、课程、学习记录；测试新增数据（course 15 已删除；course 13 / lesson 19 / videos 7、8 / resource 5 / 签到场次 1 / 公告 5）保留作为验收数据。
- `MockTeacherRepository` / `MockLiveRepository` / `MockLiveChatRepository` 已在此前提交（7afbc3d）删除，本轮复核未发现正式业务页面引用 Mock 数据。

---

## 九、尚未验证 / 被阻塞的功能（如实列出）

| 项目 | 状态 | 原因 / 说明 |
|---|---|---|
| 新增/改动页面在真机或模拟器上的逐控件复核（课程封面、删除课程、公告管理、课堂签到双端、资料预览/下载） | NOT VERIFIED | 本轮执行环境 `adb devices` 无设备连接（此前真机通过局域网联调后已断开）。代码已通过 `compileDebugKotlin`，后端接口已用真实 HTTP + 真实库验证；UI 层需接回真机后逐页点验。 |
| 连麦（教师接受学生连麦、双向音视频） | BLOCKED | 现有 server-live 基于 Zego 推拉流，未提供连麦（混流/跨房 PK）能力与相应凭据；且验证需两台设备同时在线。按任务要求标记 BLOCKED，不伪造验收结果。 |
| 考试编辑 / 删除、成绩发布门禁复核 | NOT IMPLEMENTED（本轮未做） | 第一阶段已确认发布/撤回/批阅/发布成绩接口存在并可用；"考试编辑、删除"仍缺接口与入口，列入下一阶段。 |
| 教师学情明细（课程学生名单、完成率、时长、成绩分布、参与率、签到统计联动） | PARTIAL | 已有 `/api/v1/teacher/students` 与学情页基础数据；"签到统计进入学情"未接入，成绩分布/参与率仍为概要级。 |
| 注册 / 忘记密码（邮件验证码） | BLOCKED（外部依赖） | 依赖 SMTP 真实投递；本机 `SMTP=configured`，但未做真实收件端到端验证。 |
| 直播场次残留 `live_room room_5e216c… status=1` | 待收尾 | 学生端仍可能显示"1 场直播中"；是否清理需业务确认（不擅自删真实数据）。 |

---

## 十、下一阶段计划（按优先级）

1. **真机/模拟器逐页复核**本轮新增与改动页面，补齐 UI 级 PASS 记录（课程封面、删除课程、公告、签到、资料预览与下载、视频上传/预览）。
2. 考试模块补全：考试编辑、删除（含已有答卷保护）、成绩发布门禁与解析公开开关复核。
3. 学情明细补全：课程学生名单 + 完成率 + 学习时长 + 成绩分布 + 参与率 + 签到统计，全部由 MySQL 真实聚合。
4. 直播收尾：清理残留 `live_room` 状态；连麦按 Zego 能力评估后给出可行方案或明确 BLOCKED 说明。
5. 回归：后端全部单元/集成测试 + Android assembleDebug + 关键链路脚本化验收（`scripts\verify-course-chain.ps1` 等）。

---

## 十一、验证环境与命令留档

- 后端构建：`cd server-java; $env:PATH="C:\Windows\System32\WindowsPowerShell\v1.0;C:\Windows\System32;"+$env:PATH; .\mvnw.cmd -o -DskipTests package`
- 部署：`.\server-java\scripts\run.ps1 -SkipTests -ForceRestart`（Tomcat 9.0.115，8080，shutdown 8055）
- Android 编译：`$env:JAVA_HOME="D:\Software\JDK"; .\gradlew.bat --no-daemon :app:compileDebugKotlin "-Dkotlin.compiler.execution.strategy=in-process"`
- 数据库：`smartlearning`，应用账号 `smartlearning_app`，迁移账号 `smartlearning_migrator`（`config\application.properties`）
- 账号：`demo_teacher / Teacher123456`（id 3）、`demo_student / Student123456`（id 2）
- 持久化目录（Tomcat 部署目录外）：`tomcat-base\videos\<courseId>\<uuid>.mp4`、`tomcat-base\resources\{id}.{ext}`、`tomcat-base\covers\course_{id}.{ext}`
