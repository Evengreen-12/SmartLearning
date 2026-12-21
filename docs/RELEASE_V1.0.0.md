# 知行课堂 v1.0.0 正式 APK 打包与验收记录

- 日期：2026-12-21
- 分支：`integration/full-system-local`
- 起点提交：`7afbc3d`（Mock 清理与全量回归）
- 产物：`release/SmartLearning_V1.0.apk`（约 88.45 MB）
- APK SHA-256：`530B74F8B5D9357A1941C197DF61D8D84DF90D93036449E4FCFD0E43F67B5A08`

## 1. 运行时服务器配置

| 能力 | 实现 |
|---|---|
| 地址来源 | 默认取 `BuildConfig.API_BASE_URL` / `LIVE_API_BASE_URL`（10.0.2.2），运行期可改 |
| 持久化 | `ServerConfig` + SharedPreferences（`smartlearning_server_config`） |
| 入口 | 登录页「服务器设置」 |
| 测试连接 | `ServerProbe` 调 `GET {api}/api/v1/health`、`GET {live}/api/v1/live/health`，失败给出可操作原因 |
| 切换生效 | 清会话 → 清 Coil/HTTP 缓存 → 重建认证/业务/直播网络层 → 提示重新登录 |
| 请求目标 | `DynamicBaseUrlInterceptor` 按当前地址重写 scheme/host/port，旧客户端也不会打旧服务器 |
| 会话一致性 | `SessionManager` 全局单实例，`updateServerOrigin()` 只更新归属地址 |

## 2. 应用信息

- 应用名「知行课堂」，`versionName=1.0.0`，`versionCode=2`，保留 `minSdk/targetSdk=30`
- 新增自适应图标 `mipmap-anydpi-v26/ic_launcher(.round).xml` + `drawable/ic_launcher_foreground.xml`
- `network_security_config.xml`：仅信任系统证书，强制 HTTPS 校验不变；局域网明文 HTTP 仅用于课程演示
- Manifest 增加 `android:icon` / `roundIcon` / `networkSecurityConfig`

## 3. Release 签名与 R8

- `app/release-keystore.jks`（RSA 2048，有效期 30 年，别名 `smartlearning`）
- 密码存于根目录 `keystore.properties`，Gradle 读取；两者均被 `.gitignore` 忽略，未输出到日志
- `isMinifyEnabled=true`、`isShrinkResources=true`，`proguard-rules.pro` 保留 Gson 模型、Retrofit 接口、
  Room 实体、Media3 与 Zego JNI 符号

## 4. 构建与检查结果

| 检查 | 结果 |
|---|---|
| `assembleRelease` | 成功（本机内存紧张，已把 Gradle 堆调至 3g 并关闭并行） |
| `testDebugUnitTest` | 全部通过 |
| `lintRelease` | 0 error |
| `apksigner verify` | 通过，v3 签名，证书 SHA-256 `b8065427…62ccb4` |
| `aapt2 dump badging` | 包名/版本/ABI 正确，ABI 含 arm64-v8a、armeabi-v7a、x86、x86_64 |
| 敏感串扫描 | 未发现数据库口令、SMTP 授权码、JWT 密钥、DeepSeek Key、Zego 服务端密钥 |

## 5. Release APK 实测（新建纯净 AVD `SL_Release_API30`，未动原调试设备）

1. 安装成功，图标与名称正确
2. 服务器设置 → 测试连接：业务 200、直播 200
3. 学生登录 → 首页/课程/学习/考试/直播聊天均加载真实数据
4. 教师登录 → 工作台统计、课程管理、教学管理正常
5. 杀进程重启 → 登录态恢复；退出登录正常
6. 服务器地址改为 `http://192.168.1.200:8080/` 保存后登录成功，验证真机换局域网链路
7. logcat `FATAL EXCEPTION` 计数为 0

### 本轮修复的缺陷

切换服务器后重新登录报「无效或过期的令牌」：原因是 `SessionManager` 被重建，登录写入旧实例。
改为单实例 + 动态 Base URL 重写后复测通过。

## 6. 局域网共享

- 服务器 IP：`192.168.1.200`；8080 / 8081 监听全部网卡（`::`），本机以 LAN IP 访问返回 200
- MySQL 3306 亦监听全部网卡且存在放行规则；当前会话非管理员，未能添加阻断规则
- 需管理员执行（写入 `安装与使用说明.txt`）：
  - 放行 TCP 8080/8081（Private）
  - 阻断 TCP 3306（Any）
- 跨网段/公网不可用，需公网部署 + HTTPS

## 7. 数据

未执行任何业务数据删除；课程、考试 13–17、attempt 12–15、学习记录、讨论、直播房间等验收数据全部保留。

## 8. 未完成/未验证

- 未连接真实 Android 手机，真机安装与运行待人工验收
- 防火墙规则需管理员权限，未实际添加
- 未 push GitHub，未合并 main/dev
