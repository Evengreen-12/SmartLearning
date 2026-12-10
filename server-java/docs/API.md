# API 契约（Java 版）

- 基础地址：`http://<host>:8080/`（项目专用 Tomcat 以 ROOT 上下文部署）
- 所有接口前缀：`/api/v1`
- 请求 / 响应编码：`application/json; charset=UTF-8`
- 时间：数据库统一 UTC，验证码有效期、令牌有效期均以秒/分钟配置
- 本契约与原 FastAPI 后端**完全兼容**：路径、字段名、HTTP 状态码、业务码、错误结构一致

---

## 1. 统一响应结构

### 成功

业务数据直接作为响应体，例如用户对象、令牌对象；健康检查使用 `{code, message, data}` 结构。

### 失败

```json
{
  "code": 40001,
  "message": "验证码错误",
  "detail": null
}
```

参数校验失败（HTTP 422）时 `detail` 为数组，结构与 FastAPI 对齐：

```json
{
  "code": 1001,
  "message": "请求参数校验失败",
  "detail": [
    { "loc": ["body", "email"], "msg": "value is not a valid email address", "type": "value_error" }
  ]
}
```

不会返回 Java 异常堆栈、SQL 语句、连接串、密钥或验证码明文。

---

## 2. 业务错误码

| HTTP | code | message | 触发场景 |
| --- | --- | --- | --- |
| 500 | 1000 | 服务器内部错误 | 未预期异常 / 数据库错误 |
| 422 | 1001 | 请求参数校验失败 | 字段缺失、格式错误、角色非法、密码过短、JSON 非法 |
| 400 | 40001 | 验证码错误 | 验证码不存在或不是最新可用验证码 |
| 400 | 40002 | 验证码已过期 | 超过有效期 |
| 400 | 40003 | 验证码用途不匹配 | 注册验证码用于登录 / 重置密码 |
| 400 | 40005 | 密码不符合规则 | 保留码（当前由 422 校验覆盖） |
| 400 | 40006 | 角色不合法 | 保留码（当前由 422 校验覆盖） |
| 401 | 40101 | 用户名或密码错误 | 账号不存在 / 密码错误 / 账号被禁用（密码登录统一返回） |
| 401 | 40102 | 无效或过期的令牌 | 缺失、格式错误、签名错误、claims 缺失 |
| 401 | 40103 | 令牌已过期 | JWT exp 已过 |
| 401 | 40104 | 令牌已被撤销 | 会话已撤销 / 已登出 |
| 401 | 40105 | 邮箱尚未验证 | 验证码登录但邮箱未验证 |
| 401 | 40106 | 账号已被禁用 | 验证码登录 / 携带令牌访问时账号被禁用 |
| 401 | 40107 | 刷新令牌已被使用，会话已失效 | Refresh Token 重用或并发刷新 |
| 403 | 40301 | 权限不足 | 预留 |
| 409 | 40901 | 用户名已存在 | 注册 |
| 409 | 40902 | 邮箱已被注册 | 注册 |
| 409 | 40903 | 验证码已使用 | 重复消费 |
| 429 | 42901 | 验证码发送过于频繁，请稍后再试 | 60 秒内重复发送 |
| 429 | 42902 | 发送频率超限，请稍后再试 | 邮箱或 IP 24 小时限额 |
| 429 | 42903 | 验证码尝试次数过多，请重新获取 | 同一验证码错误 5 次 |
| 502 | 50201 | 邮件发送失败，请稍后再试 | SMTP 异常（真实发送失败） |

---

## 3. 鉴权

需要登录的接口使用：

```http
Authorization: Bearer <access_token>
```

Access Token 为 HS256 JWT，claims 与原后端一致：

| claim | 说明 |
| --- | --- |
| `sub` | 用户 ID |
| `sid` | 会话 ID（`auth_sessions.id`） |
| `type` | 固定 `access` |
| `iss` | `JWT_ISSUER`，默认 `smartlearning` |
| `iat` / `exp` | 签发时间 / 过期时间 |
| `jti` | 随机唯一 ID |

服务端每次请求都会校验签名算法（仅 HS256）、签发者、用途、有效期、用户状态以及会话是否被撤销。

---

## 4. 接口清单

### 4.1 `POST /api/v1/auth/email-codes` — 发送邮箱验证码

请求：

```json
{ "email": "student@example.com", "purpose": "register" }
```

`purpose`：`register` | `login` | `reset_password`

响应 `200`：

```json
{ "message": "如果该邮箱符合发送条件，验证码将发送至邮箱", "expires_in": 300, "resend_after": 60 }
```

规则（与原后端一致）：

- 注册用途：邮箱已存在时不发送，但仍返回 200（防账号枚举）；
- 登录用途：账号不存在、邮箱未验证或账号被禁用时不发送，仍返回 200；
- 重置密码用途：账号不存在时不发送，仍返回 200；
- 60 秒内重复发送返回 42901；邮箱或 IP 超过 24 小时限额返回 42902；
- 验证码 6 位数字，保留前导 0；数据库只保存 HMAC-SHA256 摘要；
- 新验证码发送成功后，旧的未消费验证码立即失效；
- SMTP 真实发送失败返回 50201（不会伪造发送成功）。

### 4.2 `POST /api/v1/auth/register` — 注册

```json
{
  "username": "student001",
  "display_name": "张三",
  "email": "student001@example.com",
  "code": "123456",
  "password": "ExamplePassword123",
  "role": "student"
}
```

- `username`：仅小写字母、数字、下划线，3~32 位，不能含 `@`，服务端统一转小写；
- `display_name`：1~64 字符（去除首尾空白后）；
- `email`：合法邮箱，服务端统一小写；
- `password`：8~128 字符，Argon2id 存储；
- `role`：`student` | `teacher`（以请求为准，不做角色叠加）。

响应 `201`：

```json
{ "id": 1, "username": "student001", "display_name": "张三", "email": "student001@example.com", "role": "student", "avatar_url": null }
```

不会返回 `password_hash`。

### 4.3 `POST /api/v1/auth/login/password` — 账号密码登录

```json
{ "identifier": "student001", "password": "ExamplePassword123" }
```

- `identifier` 含 `@` 按邮箱查询，否则按用户名查询，均转小写；
- 用户不存在、密码错误、账号禁用统一返回 40101，不泄露账号是否存在。

### 4.4 `POST /api/v1/auth/login/email-code` — 邮箱验证码登录

```json
{ "email": "student001@example.com", "code": "123456" }
```

顺序：消费验证码 → 查询用户（不存在 40101）→ 邮箱未验证 40105 → 账号禁用 40106。

### 4.5 登录成功响应（4.3 / 4.4 共用）

```json
{
  "access_token": "<jwt>",
  "refresh_token": "<opaque-random>",
  "token_type": "bearer",
  "expires_in": 1800,
  "user": { "id": 1, "username": "student001", "display_name": "张三", "email": "student001@example.com", "role": "student", "avatar_url": null }
}
```

### 4.6 `POST /api/v1/auth/refresh` — 刷新令牌

```json
{ "refresh_token": "<opaque-random>" }
```

- Refresh Token 为 48 字节随机串，数据库仅保存 SHA-256 摘要；
- 每次刷新都会轮换：旧令牌立即撤销，签发同族新令牌；
- 旧令牌被再次使用（重放/并发）时，撤销**整个令牌族**并返回 40107；
- 令牌不存在 40102、已过期 40103、账号禁用 40106。

响应结构同登录成功响应。

### 4.7 `GET /api/v1/auth/me` — 当前用户

请求头：`Authorization: Bearer <access_token>`

响应 `200`：用户对象（同注册响应）。

### 4.8 `POST /api/v1/auth/logout` — 退出登录

请求头：`Authorization: Bearer <access_token>`

响应 `200`：`{ "message": "退出登录成功" }`。仅撤销当前会话。

### 4.9 `POST /api/v1/auth/password/reset` — 重置密码

```json
{ "email": "student001@example.com", "code": "123456", "new_password": "NewPassword123" }
```

- 消费 `reset_password` 用途验证码；
- 更新 Argon2id 密码哈希；
- 撤销该用户**全部**会话（其他设备需重新登录）；
- 响应 `200`：`{ "message": "密码重置成功" }`。

### 4.10 `GET /api/v1/health` — 服务健康检查

```json
{ "code": 0, "message": "服务运行正常", "data": { "status": "ok", "service": "SmartLearning API" } }
```

### 4.11 `GET /api/v1/health/db` — 数据库健康检查

成功：`{ "code": 0, "message": "数据库连接正常", "data": { "database": "ok" } }`
失败：HTTP 503，`{ "code": 1000, "message": "数据库连接异常", "detail": null }`

### 4.12 `GET /` — 欢迎信息

```json
{ "message": "欢迎使用知行课堂 SmartLearning API", "version": "1.0.0" }
```

未知路径、错误方法、容器级 500 也会返回统一 JSON（`code` 分别为 404 / 405 / 1000）。

---

## 5. 数据库表

| 表 | 说明 |
| --- | --- |
| `users` | 学生与教师共用；`role` 区分；`password_hash` 为 Argon2id PHC 字符串 |
| `email_verification_codes` | 验证码哈希、用途、状态（pending/sent/skipped/failed）、失败次数、IP、过期/消费时间 |
| `auth_sessions` | Refresh Token 摘要、令牌族 `family_id`、过期与撤销时间 |
| `schema_migrations` | 数据库版本记录（Java 版新增，不影响原 Alembic 记录） |

索引：`users.username` / `users.email` 唯一索引；验证码 `(email, purpose)`、`ip_address`；
会话 `refresh_token_hash` 唯一索引、`user_id`、`family_id`。

---

## 6. 关键安全设计

1. 密码使用 Argon2id（m=65536, t=3, p=4, v=19），与原 Python `argon2-cffi` 参数一致；
2. 验证码只存 HMAC-SHA256 摘要，响应中永不返回验证码；
3. 验证码消费使用 `UPDATE ... WHERE consumed_at IS NULL` 原子操作，并发下只成功一次；
4. 验证码错误次数通过独立事务提交，业务回滚不会清零；
5. 刷新令牌轮换 + 令牌族重用检测，`SELECT ... FOR UPDATE` 防止并发重复刷新；
6. JWT 显式限制 HS256，校验 issuer / type / sid / sub / jti；
7. 所有 SQL 使用 PreparedStatement，禁止拼接用户输入；
8. 登录失败不区分账号不存在与密码错误；
9. 邮件发送失败不伪造成功，返回 50201；
10. 配置文件与真实密钥不进入 Git，不打包进 WAR。
