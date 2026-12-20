# 知行课堂直播后端（server-live）

Spring Boot 3.3 + MyBatis-Plus + MySQL + ZEGO Express Token04。

- 独立于认证后端（`server-java`，端口 8080），默认端口 **8081**；
- 复用 `smartlearning` 数据库中的 `users` / `auth_sessions` 表与认证后端签发的 JWT（HS256），无需二次登录；
- ZEGO 推拉流使用 **官方 Token04 算法** 生成 Token（AES/CBC/PKCS5Padding + Base64）。

## 1. 数据库初始化

```powershell
cd server-live
mysql -h 127.0.0.1 -P 3306 -u smartlearning_migrator -p smartlearning < database/live_schema.sql
```

脚本包含：

- `live_room`：直播间表（id、room_id、course_id、teacher_id、title、status、create_time、start_time、end_time）；
- `course` / `course_enrollment`：直播课程权限校验依赖的最小课程/订阅表（如已有课程表，调整 `CourseEntity` / `CourseEnrollmentEntity` 的 `@TableName` 与字段即可）；
- 本地演示课程与 `demo_teacher` / `demo_student` 的订阅数据。

## 2. 配置

复制配置模板并填写：

```powershell
copy config\application.properties.example config\application.properties
```

`server-live/config/application.properties`（已被 `.gitignore` 忽略，禁止提交）至少需要：

```properties
DB_PASSWORD=你的数据库密码
JWT_SECRET_KEY=与 server-java/config/application.properties 保持一致
JWT_ISSUER=smartlearning
ZEGO_APP_ID=你的ZEGO AppID
ZEGO_SERVER_SECRET=你的ZEGO ServerSecret（32位）
```

也可以使用环境变量：`DB_PASSWORD`、`JWT_SECRET_KEY`、`ZEGO_APP_ID`、`ZEGO_SERVER_SECRET`、`ZEGO_TOKEN_EFFECTIVE_SECONDS`、`SERVER_PORT`。

## 3. 启动

Windows 可直接双击 `server-live\run-live.bat`（自动查找 JDK 17+，缺 jar 时自动打包，已在运行则直接提示）。

```powershell
cd server-live
.\mvnw.cmd spring-boot:run
# 或打包后运行：
.\mvnw.cmd clean package
java -jar target\smartlearning-live-server-1.0.0.jar
```

健康检查：`GET http://127.0.0.1:8081/api/v1/live/health`

## 4. 接口

除健康检查外，所有请求都需要：

```text
Authorization: Bearer <认证后端登录返回的 access_token>
```

### 4.1 直播间列表

`GET /api/v1/live/rooms?courseId=可选`

教师返回自己创建的直播间，学生返回已订阅课程的直播间。

### 4.2 创建直播间（教师）

`POST /api/v1/live/rooms`

```json
{ "courseId": "course-1001", "title": "Kotlin 直播答疑" }
```

权限校验：当前用户必须是教师，且该课程 `course.teacher_id` 必须是当前教师。
返回直播间信息（`roomId` 即 ZEGO 房间号）。

### 4.3 获取直播间信息

`GET /api/v1/live/rooms/{roomId}`

权限校验：授课教师本人，或已订阅该课程的学生。
返回：`id / roomId / courseId / courseTitle / teacherId / title / status / statusText / streamId / createTime / startTime / endTime`。
`statusText`：`0 未开播`、`1 直播中`、`2 已结束`；`streamId` 推导规则为 `stream_ + roomId`。

### 4.4 教师开播 / 结束直播

- `POST /api/v1/live/rooms/{roomId}/start`：仅授课教师本人，`status 0 -> 1`，写入 `start_time`；
- `POST /api/v1/live/rooms/{roomId}/end`：仅授课教师本人，`status 1 -> 2`，写入 `end_time`。

### 4.5 生成 ZEGO Token

`POST /api/v1/live/rooms/{roomId}/token?streamId=xxx`（`streamId` 可选，仅教师推流时生效）

权限校验同上：

- 授课教师：`canPublish = true`，payload 中 `privilege: {"1":1,"2":1}`；
- 已订阅学生：`canPublish = false`，payload 中 `privilege: {"1":1,"2":0}`。

返回：

```json
{
  "appId": 123456789,
  "roomId": "room_xxx",
  "userId": "user_2",
  "token": "04...",
  "effectiveSeconds": 3600,
  "expireAtEpochSeconds": 1797417941,
  "canPublish": true
}
```

客户端使用返回的 `appId / roomId / userId / token` 调用 ZEGO Express SDK：
教师 `startPublishingStream`，学生 `startPlayingStream`。

### 4.6 直播弹幕（REST + WebSocket 实时推送）

- `GET /api/v1/live/rooms/{roomId}/messages?afterId=&limit=100`：查询历史弹幕（按 id 升序）；
- `POST /api/v1/live/rooms/{roomId}/messages`：发送弹幕，body `{"content":"..."}`；落库后通过 WebSocket 广播给同房间所有在线连接；
- WebSocket：`ws://<host>:<port>/ws/live/{roomId}`，握手时携带 `Authorization: Bearer <access_token>` 或 `?token=<access_token>`；
  握手阶段校验 JWT + 会话有效性 + 直播间课程权限（教师本人或已订阅学生）。
  新弹幕 JSON 结构与 `LiveMessageResponse` 一致：`id / roomId / userId / author / role / content / createTime`。

## 5. 错误码

| HTTP | code | 说明 |
| --- | --- | --- |
| 400 | 40001 | 参数校验失败 |
| 401 | 40101 | 未登录 / 缺少 Token |
| 401 | 40102 | 无效的登录凭证 |
| 401 | 40103 | 登录已过期 |
| 403 | 40301 | 无权限（非教师创建、非课程归属教师、未订阅课程等） |
| 404 | 40401 | 直播间或课程不存在 |
| 500 | 50001 | 服务端配置错误（如未配置 ZEGO_APP_ID / ZEGO_SERVER_SECRET） |
