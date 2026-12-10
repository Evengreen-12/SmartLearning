# 测试说明

## 1. 运行方式

```powershell
cd server-java
.\mvnw.cmd clean package
```

测试报告：`target/surefire-reports/`。

## 2. 测试分层与覆盖

| 测试类 | 数量 | 说明 |
| --- | --- | --- |
| `ApiIntegrationTest` | 38 | 启动真实嵌入式 Tomcat + H2（MySQL 兼容模式），通过真实 HTTP 验证 Servlet / Filter / Service / DAO 全链路 |
| `PasswordHasherCompatibilityTest` | 4 | Java Argon2id 校验 Python `argon2-cffi` 生成的历史哈希；格式与错误密码；非法哈希 |
| `OtpServiceTest` | 3 | 6 位验证码（含前导 0）、HMAC 确定性与校验、不同验证码哈希不同 |
| `AppConfigTest` | 3 | 缺少/过短 JWT 密钥必须启动失败；JDBC URL 与默认 TTL 正确 |
| `VerificationConcurrencyTest` | 1 | 8 线程并发消费同一验证码，只允许 1 个成功 |

总计 **49** 个测试，最近一次执行全部通过。

### 接口覆盖清单

| 场景 | 断言 |
| --- | --- |
| 健康检查 | 状态码、code、message、data 结构与原契约一致 |
| 根路径 | 欢迎信息 |
| 未知路径 / 错误方法 | 404 / 405 且为统一 JSON |
| 发送验证码 | 成功结构（message / expires_in / resend_after）、捕获到 6 位码 |
| 验证码限流 | 60 秒重发 → 42901；SMTP 失败 → 50201 |
| 验证码防枚举 | 已注册邮箱 / 不存在账号发送成功但不发信 |
| 注册 | 学生/教师、用户名与邮箱规范化、头像为 null、不返回 password_hash |
| 注册校验 | 非法角色 / 弱密码 / 用户名含 @ / 非法 JSON 均 422 + 1001 |
| 注册冲突 | 用户名重复 40901、邮箱重复 40902 |
| 验证码错误分支 | 错误码 40001、用途不匹配 40003、过期 40002、重复使用 40903、错误 5 次后 42903 |
| 密码登录 | 用户名 / 邮箱两种方式、token_type、expires_in=1800、错误密码 40101、禁用账号 40101 |
| 验证码登录 | 成功签发令牌、邮箱未验证 40105、禁用账号 40106 |
| 当前用户 | 正常返回、无令牌 40102、非法令牌 40102、过期令牌 40103 |
| 刷新令牌 | 轮换成功、旧令牌重用 40107、重用后整个令牌族失效 |
| 登出 | 会话撤销后再次访问 40104 |
| 重置密码 | 成功、撤销全部旧会话、旧密码失效、新密码可登录、同一验证码二次使用 40903 |
| 中文 | 中文 `display_name` 原样返回 |

## 3. 测试隔离

- 每个测试类使用独立的内存 H2 数据库（`MODE=MySQL`），`@BeforeEach` 清理三张业务表；
- 邮件服务替换为 `FakeEmailService`，**不会向真实邮箱发送任何邮件**；
- 测试不连接、不清空、不修改真实 `smartlearning` 数据库。

## 4. 真实 MySQL 专项测试（需要人工补充权限）

当前应用账号只有 `smartlearning` 库的读写权限，迁移账号也没有其他库的 `CREATE` 权限，
因此**没有**在自动化测试中创建 MySQL 测试库，避免污染现有数据库。

需要管理员（root）执行一次：

```powershell
mysql -h 127.0.0.1 -P 3306 -u root -p < database/create_test_database.sql
```

然后可使用独立测试库手工执行以下验证：

1. 行锁与并发刷新：同一 Refresh Token 并发请求，只允许一个 200，其余 40107；
2. 并发消费验证码：只允许一个成功；
3. 唯一索引并发注册：两个请求同时注册同一用户名/邮箱，返回 40901/40902；
4. `utf8mb4_0900_ai_ci` 下中文排序与大小写唯一性；
5. `DATETIME` 秒级精度下的验证码过期边界。

这 5 项在 H2 上已覆盖逻辑正确性（其中并发消费与刷新已在自动化测试中验证），
但**不能替代** MySQL 存储引擎级别的验证；在获得测试库权限前，不应将 MySQL 并发测试标记为通过。

## 5. 手工接口验证

服务启动后：

```powershell
# 健康检查
curl.exe http://127.0.0.1:8080/api/v1/health
curl.exe http://127.0.0.1:8080/api/v1/health/db

# 发送注册验证码（需要 SMTP 可用）
curl.exe -X POST http://127.0.0.1:8080/api/v1/auth/email-codes ^
  -H "Content-Type: application/json" ^
  -d "{\"email\":\"demo.student@example.com\",\"purpose\":\"login\"}"
```

验证码必须通过真实邮箱获取；应用日志与接口响应中都不会出现验证码。

## 6. 前端联调验收（不修改 Android 代码）

前端同学仅修改 Base URL 为 `http://10.0.2.2:8080/`，逐项验证：

1. 注册学生 / 教师账号；
2. 用户名 + 密码登录；
3. 邮箱验证码登录；
4. 冷启动后使用 Refresh Token 自动续期；
5. 退出登录后旧令牌不可用；
6. 忘记密码 → 邮箱验证码 → 重置 → 旧会话失效；
7. 中文昵称显示正常；
8. 所有失败提示可读（验证码错误、过期、频繁、令牌过期等不会显示 500 或 HTML）。
