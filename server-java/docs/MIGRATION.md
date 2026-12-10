# 从 FastAPI 迁移到 Java Servlet

## 1. 迁移目标

在**不修改 Android 客户端**的前提下，用 Java Servlet 替换原 FastAPI 认证后端：

- 接口路径、请求字段、响应字段、HTTP 状态码、业务错误码保持一致；
- 数据库表结构与原 Alembic 迁移一致，不重建表、不清空数据；
- 密码哈希、JWT、验证码、Refresh Token 四类凭据保持兼容；
- 迁移期间可随时回退到 FastAPI。

## 2. 兼容性对照

| 项目 | 原 FastAPI | Java 版 | 是否兼容 |
| --- | --- | --- | --- |
| 密码哈希 | `argon2-cffi`：Argon2id m=65536,t=3,p=4,v=19 | BouncyCastle Argon2id，同参数同 PHC 格式 | ✅ 可直接校验历史哈希 |
| Access Token | PyJWT HS256，claims: sub/sid/type/iss/iat/exp/jti | jjwt HS256，同 claims，显式限定 HS256 | ✅ 同密钥下互相可用 |
| Refresh Token | 48 字节 URL 安全随机串，库中存 SHA-256 | 相同（`secrets.token_urlsafe(48)` 等价） | ✅ 历史 Refresh Token 可用 |
| 验证码 | 6 位随机数，库中存 HMAC-SHA256（OTP_SECRET_KEY） | 相同 | ✅ 未过期验证码可用 |
| 表结构 | `users` / `email_verification_codes` / `auth_sessions` | 完全一致（另加 `schema_migrations`） | ✅ |
| 错误结构 | `{code, message, detail}` | 相同 | ✅ |
| 业务错误码 | 1000~50201 | 一一对应 | ✅ |

## 3. 行为差异（有意改进）

| 场景 | 原实现 | Java 版 | 说明 |
| --- | --- | --- | --- |
| 验证码消费 | 先查后改，并发下理论上可能双成功 | `UPDATE ... WHERE consumed_at IS NULL` + rowcount | 更强的并发安全 |
| Refresh 轮换 | 先查后改 | `SELECT ... FOR UPDATE` + 条件撤销 | 并发刷新只成功一次 |
| 并发注册同名 | 依赖唯一约束 | 唯一约束 + 冲突后复查 | 稳定返回 40901/40902 |
| 404 / 405 / 容器 500 | FastAPI 默认 JSON | 统一 JSON，`code` 为 404 / 405 / 1000 | 结构统一，Android 无需处理 HTML |
| 422 detail | Pydantic 完整错误列表 | `loc/msg/type` 近似等价 | Android 只展示 message，不受影响 |
| 启动配置缺失 | Pydantic Settings 默认值 | **直接启动失败并给出明确原因** | 满足密钥安全要求 |

未实现的**非认证功能**：原后端只有认证模块，无其他业务接口，无遗漏。

## 4. 数据迁移步骤

1. **备份数据库**（必须）：

   ```powershell
   mysqldump -h 127.0.0.1 -u root -p --single-transaction smartlearning > smartlearning_backup.sql
   ```

2. 可选：如需要演示账号或 `schema_migrations` 版本记录，执行幂等脚本
   （不会改动已有表与数据；已有生产数据时也可跳过）：

   ```powershell
   cd server-java
   .\scripts\init-db.ps1
   ```

3. 核对数据量：

   ```sql
   SELECT COUNT(*) FROM users;
   SELECT COUNT(*) FROM email_verification_codes;
   SELECT COUNT(*) FROM auth_sessions;
   SELECT * FROM schema_migrations;
   ```

4. 停止 FastAPI（释放 8080 端口），启动 Java 版（一键检查、构建、部署、启动）：

   ```powershell
   cd server-java
   .\scripts\run.ps1
   ```

5. 使用历史账号验证：

   - 原账号 + 原密码可以登录（Argon2id 兼容）；
   - Android 冷启动携带的历史 Access Token 仍然有效（同 JWT 密钥、会话未过期）；
   - 历史 Refresh Token 可以正常轮换。

## 5. 旧凭据处理策略

| 凭据 | 建议 |
| --- | --- |
| 历史 Access Token | 同密钥时自然过期（30 分钟）；如需强制全部下线，重启前更换 `JWT_SECRET_KEY` |
| 历史 Refresh Token | 与 Access Token 同源，如更换密钥则删除 `auth_sessions` 全部记录（可选） |
| 未过期验证码 | 可继续使用；如担心泄露，等待 5 分钟自然过期 |
| 历史密码哈希 | 保留；Java 可直接校验，无需重置密码 |

## 6. 回退方案

> 原 FastAPI 源码已从正式交付工程移除（安全备份在开发者本机仓库外，不含 `.env`），
> 因此下面的回退步骤仅适用于仍保留该备份的场景；队友拿到的工程只包含 Java 后端。

1. 停止 Java 版：`.\scripts\stop.ps1`；
2. 启动原 FastAPI（8000 端口或反向代理切回）；
3. 数据库无需回滚：Java 版只新增 `schema_migrations` 表，业务表结构与数据未变；
4. Android Base URL 切回原地址即可。

## 7. 前端需要配合的唯一改动

把 Retrofit Base URL 从 `http://10.0.2.2:8000/` 改为 `http://10.0.2.2:8080/`（真机用局域网 IP）。
接口路径与字段均未变化，无需改代码；如 App 使用 `BASE_URL` 的 Gradle 配置，只改一项即可。
