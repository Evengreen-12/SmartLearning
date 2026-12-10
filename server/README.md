# 知行课堂 SmartLearning — 认证后端（FastAPI）

前后端分离架构中的后端服务，负责账号体系：邮箱验证码、注册、登录、密码找回与 JWT 身份认证。

技术栈：Python 3.12 / FastAPI / SQLAlchemy 2 / Alembic / MySQL 8 / PyJWT / Argon2id / SMTP。

## 1. 目录结构

```text
server/
├── app/
│   ├── main.py                 # 应用入口、异常处理
│   ├── api/
│   │   ├── dependencies.py     # 依赖注入（DB、邮件、当前用户）
│   │   └── v1/
│   │       ├── auth.py         # 认证接口
│   │       └── health.py       # 健康检查
│   ├── core/
│   │   ├── config.py           # 配置（pydantic-settings）
│   │   ├── security.py         # 密码哈希、JWT、验证码、令牌原语
│   │   └── exceptions.py       # 业务异常与错误码
│   ├── database/
│   │   ├── base.py             # ORM 基类
│   │   └── session.py          # 引擎与会话
│   ├── models/                 # 数据模型
│   ├── schemas/                # Pydantic 请求/响应模型
│   ├── repositories/           # 数据访问层
│   └── services/               # 业务服务层
├── alembic/                    # 数据库迁移
├── docs/API.md                 # 前后端接口契约
├── tests/                      # 自动化测试
├── alembic.ini
├── requirements.txt
└── .env.example
```

分层职责：API 层（路由）→ 服务层（业务）→ 数据访问层（Repository）→ 模型层（ORM）。

## 2. 环境准备

```powershell
# 激活 conda 环境
conda activate smartlearning-backend

# 安装依赖
python -m pip install -r requirements.txt
```

MySQL 已运行，两个账号职责分离：

- `smartlearning_app`：应用运行账号（仅数据读写权限）。
- `smartlearning_migrator`：迁移账号（表结构变更权限）。

## 3. 环境变量配置

复制 `.env.example` 为 `.env` 并填写真实值：

```powershell
Copy-Item .env.example .env
```

必填项：

| 变量 | 说明 |
|------|------|
| `DB_PASSWORD` | 应用账号 `smartlearning_app` 密码 |
| `DB_MIGRATION_PASSWORD` | 迁移账号 `smartlearning_migrator` 密码 |
| `JWT_SECRET_KEY` | JWT 签名密钥（建议 32 字节以上随机串） |
| `OTP_SECRET_KEY` | 验证码 HMAC 密钥（建议 32 字节以上随机串） |
| `SMTP_HOST` / `SMTP_PORT` / `SMTP_USERNAME` / `SMTP_PASSWORD` / `SMTP_FROM_EMAIL` | SMTP 邮件配置（QQ/163 等） |

> 生成随机密钥示例：`python -c "import secrets; print(secrets.token_urlsafe(48))"`

`.env` 已被 `.gitignore` 忽略，请勿提交真实密钥。

## 4. 数据库迁移

```powershell
# 应用迁移（使用 smartlearning_migrator 账号）
python -m alembic upgrade head

# 如需新建迁移脚本
python -m alembic revision --autogenerate -m "描述"
```

## 5. 本地启动

```powershell
python -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

- Swagger 文档：`http://127.0.0.1:8000/docs`
- 健康检查：`GET /api/v1/health`

## 6. 运行测试

```powershell
python -m pip check
python -m pytest -v
```

默认测试使用 SQLite 内存库，不污染业务数据库，不向真实邮箱发送邮件（使用假邮件发送器）。

需要验证并发与迁移时，设置独立 MySQL 测试库后运行：

```powershell
$env:TEST_DATABASE_URL = "mysql+pymysql://<user>:<password>@127.0.0.1:3306/<test_db>?charset=utf8mb4"
python -m pytest -v
```

## 7. Android 联调

1. 启动后端（见第 5 节）。
2. Android 官方模拟器通过 `http://10.0.2.2:8000` 访问宿主机；真机使用宿主机局域网 IP。
3. 接口契约见 [docs/API.md](docs/API.md)。
4. 认证流程：发送验证码 → 注册 → 登录 → 携带 `Authorization: Bearer <access_token>` 访问 `/api/v1/auth/me`。

## 8. 安全说明

- 密码使用 Argon2id 哈希；验证码仅存 HMAC-SHA256 摘要；Refresh Token 仅存 SHA-256 摘要。
- Access Token 有效期 30 分钟，Refresh Token 有效期 7 天，支持轮换与重用检测。
- JWT 明确限制签名算法（HS256），校验签发者、用途与必要声明。
- 密码登录失败统一返回「用户名或密码错误」，不泄露账号是否存在。
- 验证码发送按邮箱与 IP 双维度限流，防暴力爆破与邮件轰炸。
- 所有时间统一 UTC；正式部署应使用 HTTPS。
