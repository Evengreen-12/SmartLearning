package com.zhixing.smartlearning.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * 应用配置。
 *
 * <p>配置来源优先级：</p>
 * <ol>
 *   <li>JVM 参数 {@code -Dsmartlearning.config=<绝对路径>}</li>
 *   <li>环境变量 {@code SMARTLEARNING_CONFIG}</li>
 *   <li>{@code ${catalina.base}/conf/smartlearning.properties}</li>
 *   <li>当前工作目录下的 {@code config/application.properties}</li>
 * </ol>
 * <p>文件中每一项都可以被同名环境变量覆盖。缺少必填项时应用启动失败，
 * 不会使用不安全的默认密码或签名密钥。</p>
 */
public final class AppConfig {

    private static final String[] REQUIRED_KEYS = {
            "DB_HOST", "DB_PORT", "DB_NAME", "DB_USER",
            "JWT_SECRET_KEY", "OTP_SECRET_KEY"
    };

    private static volatile AppConfig instance;

    private final Properties properties;

    public static AppConfig get() {
        AppConfig local = instance;
        if (local == null) {
            synchronized (AppConfig.class) {
                local = instance;
                if (local == null) {
                    local = new AppConfig(loadFromFile(), true);
                    instance = local;
                }
            }
        }
        return local;
    }

    /** 仅用于自动化测试：注入测试配置，不再读取文件与环境变量。 */
    public static synchronized void resetForTests(Properties testProperties) {
        instance = new AppConfig(testProperties, false);
    }

    public static synchronized void reset() {
        instance = null;
    }

    private AppConfig(Properties source, boolean applyEnvOverrides) {
        this.properties = new Properties();
        this.properties.putAll(source);
        if (applyEnvOverrides) {
            applyEnvironmentOverrides();
        }
        validate();
    }

    // ------------------------------------------------------------------
    // 加载
    // ------------------------------------------------------------------
    private static Properties loadFromFile() {
        Path path = resolveConfigPath();
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path);
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException e) {
            throw new IllegalStateException("读取配置文件失败：" + path, e);
        }
        return props;
    }

    private static Path resolveConfigPath() {
        String explicit = System.getProperty("smartlearning.config");
        if (explicit == null || explicit.isBlank()) {
            explicit = System.getenv("SMARTLEARNING_CONFIG");
        }
        if (explicit != null && !explicit.isBlank()) {
            Path path = Paths.get(explicit);
            if (!Files.isRegularFile(path)) {
                throw new IllegalStateException("指定的配置文件不存在：" + path);
            }
            return path;
        }

        String catalinaBase = System.getProperty("catalina.base");
        if (catalinaBase != null && !catalinaBase.isBlank()) {
            Path conf = Paths.get(catalinaBase, "conf", "smartlearning.properties");
            if (Files.isRegularFile(conf)) {
                return conf;
            }
        }

        Path local = Paths.get("config", "application.properties").toAbsolutePath();
        if (Files.isRegularFile(local)) {
            return local;
        }

        throw new IllegalStateException(
                "未找到配置文件。请复制 config/application.example.properties 为 "
                        + "config/application.properties 并填写真实配置，"
                        + "或通过 -Dsmartlearning.config=<绝对路径> 指定配置文件。");
    }

    private void applyEnvironmentOverrides() {
        for (String key : properties.stringPropertyNames()) {
            String env = System.getenv(key);
            if (env != null && !env.isBlank()) {
                properties.setProperty(key, env);
            }
        }
    }

    private void validate() {
        for (String key : REQUIRED_KEYS) {
            if (get(key, "").isBlank()) {
                throw new IllegalStateException("缺少必填配置项：" + key
                        + "（请在 config/application.properties 或环境变量中设置）");
            }
        }
        if (get("JWT_SECRET_KEY", "").length() < 32) {
            throw new IllegalStateException("JWT_SECRET_KEY 长度不足 32 字符，无法安全使用 HS256");
        }
        if (get("OTP_SECRET_KEY", "").length() < 16) {
            throw new IllegalStateException("OTP_SECRET_KEY 长度不足 16 字符，验证码摘要不安全");
        }
    }

    // ------------------------------------------------------------------
    // 读取
    // ------------------------------------------------------------------
    public String get(String key, String defaultValue) {
        String value = properties.getProperty(key);
        return value == null ? defaultValue : value;
    }

    public String getRequired(String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("缺少必填配置项：" + key);
        }
        return value;
    }

    public int getInt(String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Integer.parseInt(value.trim());
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(value.trim());
    }

    // ------------------------------------------------------------------
    // 常用配置
    // ------------------------------------------------------------------
    public String dbUrl() {
        String explicit = get("DB_URL", "").trim();
        if (!explicit.isEmpty()) {
            return explicit;
        }
        return "jdbc:mysql://" + get("DB_HOST", "127.0.0.1") + ":" + getInt("DB_PORT", 3306)
                + "/" + get("DB_NAME", "smartlearning")
                + "?useUnicode=true&characterEncoding=UTF-8&sslMode=DISABLED"
                // 数据库里的 DATETIME 统一按 UTC 存储（UTC_TIMESTAMP()），driver 按 UTC 解释，展示时再换算东八区，
                // 否则读出来会再叠加一次时区偏移，界面上的“更新于/今天”会整体偏 8 小时。
                + "&allowPublicKeyRetrieval=true&connectionTimeZone=UTC";
    }

    public String dbUser() {
        return get("DB_USER", "");
    }

    public String dbPassword() {
        return get("DB_PASSWORD", "");
    }

    public String jwtSecret() {
        return getRequired("JWT_SECRET_KEY");
    }

    public String jwtAlgorithm() {
        return get("JWT_ALGORITHM", "HS256");
    }

    public String jwtIssuer() {
        return get("JWT_ISSUER", "smartlearning");
    }

    public int accessTokenExpireMinutes() {
        return getInt("JWT_ACCESS_TOKEN_EXPIRE_MINUTES", 30);
    }

    public int refreshTokenExpireDays() {
        return getInt("JWT_REFRESH_TOKEN_EXPIRE_DAYS", 7);
    }

    public String otpSecret() {
        return getRequired("OTP_SECRET_KEY");
    }

    public int otpExpireSeconds() {
        return getInt("OTP_EXPIRE_SECONDS", 300);
    }

    public int otpResendIntervalSeconds() {
        return getInt("OTP_RESEND_INTERVAL_SECONDS", 60);
    }

    public int otpMaxAttempts() {
        return getInt("OTP_MAX_ATTEMPTS", 5);
    }

    public int emailDailyLimit() {
        return getInt("EMAIL_DAILY_LIMIT", 20);
    }

    public int ipDailyLimit() {
        return getInt("IP_DAILY_LIMIT", 100);
    }

    public boolean trustProxy() {
        return getBoolean("TRUST_PROXY", false);
    }

    public String smtpHost() {
        return get("SMTP_HOST", "");
    }

    public int smtpPort() {
        return getInt("SMTP_PORT", 465);
    }

    public String smtpUsername() {
        return get("SMTP_USERNAME", "");
    }

    public String smtpPassword() {
        return get("SMTP_PASSWORD", "");
    }

    public String smtpFromEmail() {
        return get("SMTP_FROM_EMAIL", "");
    }

    public String smtpFromName() {
        return get("SMTP_FROM_NAME", "知行课堂");
    }

    public boolean smtpUseSsl() {
        return getBoolean("SMTP_USE_SSL", true);
    }

    public boolean smtpUseStarttls() {
        return getBoolean("SMTP_USE_STARTTLS", false);
    }

    public int smtpTimeoutSeconds() {
        return getInt("SMTP_TIMEOUT_SECONDS", 15);
    }

    public boolean smtpConfigured() {
        return !smtpHost().isBlank() && !smtpFromEmail().isBlank();
    }

    public String appEnv() {
        return get("APP_ENV", "development");
    }

    // ------------------------------------------------------------------
    // 学生端业务
    // ------------------------------------------------------------------
    /** 视频有效观看覆盖率阈值（默认 0.9，即覆盖 90% 时长判定完成）。 */
    public double learningCompletionRatio() {
        String value = get("LEARNING_COMPLETION_RATIO", "0.9").trim();
        try {
            double ratio = Double.parseDouble(value);
            if (ratio <= 0 || ratio > 1) {
                return 0.9;
            }
            return ratio;
        } catch (NumberFormatException e) {
            return 0.9;
        }
    }

    /** 单次进度上报计入学习时长的上限（秒），防止伪造超长学习时长。 */
    public int learningMaxReportSeconds() {
        return getInt("LEARNING_MAX_REPORT_SECONDS", 600);
    }

    // ------------------------------------------------------------------
    // 视频资源托管
    // ------------------------------------------------------------------

    /** 视频文件存储根目录；未配置时优先使用 {catalina.base}/videos，再回退用户目录。 */
    public java.nio.file.Path videoStorageDir() {
        String configured = get("VIDEO_STORAGE_DIR", "").trim();
        if (!configured.isEmpty()) {
            return java.nio.file.Path.of(configured);
        }
        String catalinaBase = System.getProperty("catalina.base");
        if (catalinaBase != null && !catalinaBase.isBlank()) {
            return java.nio.file.Path.of(catalinaBase, "videos");
        }
        return java.nio.file.Path.of(System.getProperty("user.home"),
                "smartlearning", "videos");
    }

    /** 单个视频文件大小上限（MB），默认 200。 */
    public int videoMaxSizeMb() {
        return getInt("VIDEO_MAX_SIZE_MB", 200);
    }

    /** 课程资料（课件 PDF / DOC 等）存储根目录；未配置时使用 {catalina.base}/resources。 */
    public java.nio.file.Path resourceStorageDir() {
        String configured = get("RESOURCE_STORAGE_DIR", "").trim();
        if (!configured.isEmpty()) {
            return java.nio.file.Path.of(configured);
        }
        String catalinaBase = System.getProperty("catalina.base");
        if (catalinaBase != null && !catalinaBase.isBlank()) {
            return java.nio.file.Path.of(catalinaBase, "resources");
        }
        return java.nio.file.Path.of(System.getProperty("user.home"),
                "smartlearning", "resources");
    }

    /** 单个课程资料大小上限（MB），默认 100。 */
    public int resourceMaxSizeMb() {
        return getInt("RESOURCE_MAX_SIZE_MB", 100);
    }

    /** 课程封面存储目录（持久化，位于 Tomcat 部署目录之外，重新部署不会覆盖）。 */
    public java.nio.file.Path coverStorageDir() {
        String configured = get("COVER_STORAGE_DIR", "").trim();
        if (!configured.isEmpty()) {
            return java.nio.file.Path.of(configured);
        }
        String catalinaBase = System.getProperty("catalina.base");
        if (catalinaBase != null && !catalinaBase.isBlank()) {
            return java.nio.file.Path.of(catalinaBase, "covers");
        }
        return java.nio.file.Path.of(System.getProperty("user.home"),
                "smartlearning", "covers");
    }

    /**
     * 授权视频导入源主机白名单（逗号分隔）。
     * 为空时链接导入功能整体禁用——这是防滥用边界：只允许从授权资源站导入，绝非通用爬虫。
     */
    public java.util.List<String> videoImportAllowedHosts() {
        String raw = get("IMPORT_ALLOWED_HOSTS", "").trim();
        java.util.List<String> hosts = new java.util.ArrayList<>();
        if (!raw.isEmpty()) {
            for (String host : raw.split(",")) {
                String trimmed = host.trim().toLowerCase();
                if (!trimmed.isEmpty()) {
                    hosts.add(trimmed);
                }
            }
        }
        return hosts;
    }

    public String aiBaseUrl() {
        return get("AI_BASE_URL", "");
    }

    public String aiApiKey() {
        return get("AI_API_KEY", "");
    }

    public String aiModel() {
        return get("AI_MODEL", "");
    }

    public int aiTimeoutSeconds() {
        return getInt("AI_TIMEOUT_SECONDS", 60);
    }

    public boolean aiConfigured() {
        return !aiBaseUrl().isBlank() && !aiApiKey().isBlank() && !aiModel().isBlank();
    }

    /** 启动日志摘要：只包含非敏感信息。 */
    public String startupSummary() {
        return "APP_ENV=" + appEnv()
                + ", DB=" + get("DB_HOST", "") + ":" + getInt("DB_PORT", 3306) + "/" + get("DB_NAME", "")
                + ", DB_USER=" + get("DB_USER", "")
                + ", SMTP=" + (smtpConfigured() ? "configured" : "not-configured")
                + ", ACCESS_TTL_MIN=" + accessTokenExpireMinutes()
                + ", REFRESH_TTL_DAYS=" + refreshTokenExpireDays();
    }
}





