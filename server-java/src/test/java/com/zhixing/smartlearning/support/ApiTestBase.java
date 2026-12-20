package com.zhixing.smartlearning.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.db.Database;
import com.zhixing.smartlearning.security.OtpService;
import com.zhixing.smartlearning.security.PasswordHasher;
import com.zhixing.smartlearning.service.ServiceFactory;
import com.zhixing.smartlearning.util.Json;
import com.zhixing.smartlearning.util.TimeUtil;
import org.apache.catalina.Context;
import org.apache.catalina.loader.WebappLoader;
import org.apache.catalina.startup.Tomcat;
import org.apache.catalina.webresources.DirResourceSet;
import org.apache.catalina.webresources.StandardRoot;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Properties;
import java.util.UUID;

/**
 * 集成测试基类：启动真实嵌入式 Tomcat + H2（MySQL 兼容模式），
 * 通过真实 HTTP 请求验证 Servlet / Filter / Service / DAO 全链路。
 */
public abstract class ApiTestBase {

    protected static Tomcat tomcat;
    protected static String baseUrl;
    protected static HttpClient http;
    protected static FakeEmailService mail;

    @BeforeAll
    static void startServer() throws Exception {
        Properties properties = new Properties();
        properties.setProperty("APP_ENV", "test");
        properties.setProperty("DB_URL", "jdbc:h2:mem:sl_" + UUID.randomUUID()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        properties.setProperty("DB_USER", "sa");
        properties.setProperty("DB_PASSWORD", "");
        properties.setProperty("DB_HOST", "127.0.0.1");
        properties.setProperty("DB_PORT", "3306");
        properties.setProperty("DB_NAME", "smartlearning");
        properties.setProperty("JWT_SECRET_KEY", "test-jwt-secret-key-0123456789abcdef0123456789");
        properties.setProperty("JWT_ALGORITHM", "HS256");
        properties.setProperty("JWT_ISSUER", "smartlearning");
        properties.setProperty("JWT_ACCESS_TOKEN_EXPIRE_MINUTES", "30");
        properties.setProperty("JWT_REFRESH_TOKEN_EXPIRE_DAYS", "7");
        properties.setProperty("OTP_SECRET_KEY", "test-otp-secret-key-0123456789abcdef0123456789");
        properties.setProperty("OTP_EXPIRE_SECONDS", "300");
        properties.setProperty("OTP_RESEND_INTERVAL_SECONDS", "60");
        properties.setProperty("OTP_MAX_ATTEMPTS", "5");
        properties.setProperty("EMAIL_DAILY_LIMIT", "20");
        properties.setProperty("IP_DAILY_LIMIT", "100");
        AppConfig.resetForTests(properties);

        createSchema();

        http = HttpClient.newHttpClient();
        mail = new FakeEmailService();

        Path baseDir = Files.createTempDirectory("sl-tomcat-");
        tomcat = new Tomcat();
        tomcat.setBaseDir(baseDir.toAbsolutePath().toString());
        tomcat.setPort(0);
        Context context = tomcat.addWebapp("",
                new File("src/main/webapp").getAbsolutePath());

        StandardRoot resources = new StandardRoot(context);
        resources.addPreResources(new DirResourceSet(resources, "/WEB-INF/classes",
                new File("target/classes").getAbsolutePath(), "/"));
        context.setResources(resources);

        // 测试中让 Web 应用与测试代码共享同一套类与静态状态，便于注入假邮件服务
        WebappLoader loader = new WebappLoader(ApiTestBase.class.getClassLoader());
        loader.setDelegate(true);
        context.setLoader(loader);

        tomcat.start();
        baseUrl = "http://127.0.0.1:" + tomcat.getConnector().getLocalPort();

        // 覆盖真实 SMTP，避免发送测试邮件
        ServiceFactory.useEmailServiceForTests(mail);
    }

    @AfterAll
    static void stopServer() throws Exception {
        if (tomcat != null) {
            tomcat.stop();
            tomcat.destroy();
        }
    }

    @BeforeEach
    void resetDatabase() throws Exception {
        mail.clear();
        try (Connection connection = Database.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("DELETE FROM ai_messages");
            statement.execute("DELETE FROM ai_conversations");
            statement.execute("DELETE FROM notes");
            statement.execute("DELETE FROM favorites");
            statement.execute("DELETE FROM student_profiles");
            statement.execute("DELETE FROM live_sessions");
            statement.execute("DELETE FROM user_interests");
            statement.execute("DELETE FROM announcements");
            statement.execute("DELETE FROM discussion_likes");
            statement.execute("DELETE FROM discussion_replies");
            statement.execute("DELETE FROM discussions");
            statement.execute("DELETE FROM exam_answers");
            statement.execute("DELETE FROM exam_attempts");
            statement.execute("DELETE FROM exam_questions");
            statement.execute("DELETE FROM exams");
            statement.execute("DELETE FROM question_options");
            statement.execute("DELETE FROM questions");
            statement.execute("DELETE FROM resource_completion");
            statement.execute("DELETE FROM learning_watch_segments");
            statement.execute("DELETE FROM learning_sessions");
            statement.execute("DELETE FROM learning_progress");
            statement.execute("DELETE FROM course_enrollments");
            statement.execute("DELETE FROM course_resources");
            statement.execute("DELETE FROM course_lessons");
            statement.execute("DELETE FROM course_chapters");
            statement.execute("DELETE FROM courses");
            statement.execute("DELETE FROM course_categories");
            statement.execute("DELETE FROM auth_sessions");
            statement.execute("DELETE FROM email_verification_codes");
            statement.execute("DELETE FROM users");
        }
    }

    private static void createSchema() throws Exception {
        String sql = Files.readString(Path.of("src/test/resources/schema-h2.sql"));
        try (Connection connection = Database.getConnection();
             Statement statement = connection.createStatement()) {
            for (String single : sql.split(";")) {
                if (!single.isBlank()) {
                    statement.execute(single);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // HTTP 帮助方法
    // ------------------------------------------------------------------
    public record Response(int status, String body) {
        public JsonNode json() {
            try {
                return Json.MAPPER.readTree(body);
            } catch (Exception e) {
                throw new IllegalStateException("响应不是合法 JSON: " + body, e);
            }
        }

        public int code() {
            JsonNode node = json();
            return node.has("code") ? node.get("code").asInt() : -1;
        }

        public String text(String field) {
            JsonNode node = json().get(field);
            return node == null || node.isNull() ? null : node.asText();
        }
    }

    protected static Response postJson(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json;charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = http.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Response(response.statusCode(), response.body());
    }

    protected static Response postJson(String path, String body, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json;charset=UTF-8")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = http.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Response(response.statusCode(), response.body());
    }

    protected static Response get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build();
        HttpResponse<String> response = http.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Response(response.statusCode(), response.body());
    }

    protected static Response get(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> response = http.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Response(response.statusCode(), response.body());
    }

    protected static Response putJson(String path, String body, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json;charset=UTF-8")
                .header("Authorization", "Bearer " + token)
                .PUT(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = http.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Response(response.statusCode(), response.body());
    }

    protected static Response delete(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + token)
                .DELETE()
                .build();
        HttpResponse<String> response = http.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Response(response.statusCode(), response.body());
    }

    /** 使用固定测试密码登录并返回 Access Token。 */
    protected static String loginToken(String username) throws Exception {
        String token = loginPassword(username, "ExamplePassword123").text("access_token");
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("登录失败，未取得 access_token: " + username);
        }
        return token;
    }

    // ------------------------------------------------------------------
    // 业务帮助方法
    // ------------------------------------------------------------------
    protected static String sendCode(String email, String purpose) throws Exception {
        Response response = postJson("/api/v1/auth/email-codes",
                "{\"email\":\"" + email + "\",\"purpose\":\"" + purpose + "\"}");
        if (response.status() != 200) {
            throw new IllegalStateException("发送验证码失败: " + response.body());
        }
        String code = mail.codeFor(email, purpose);
        if (code == null) {
            // 服务端会将邮箱规范化为小写后再发送
            code = mail.codeFor(email.strip().toLowerCase(), purpose);
        }
        if (code == null) {
            throw new IllegalStateException("未捕获到验证码，邮箱=" + email);
        }
        return code;
    }

    protected static String register(String username, String email, String role) throws Exception {
        String code = sendCode(email, "register");
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"" + username + "\",\"display_name\":\"" + username
                        + "\",\"email\":\"" + email + "\",\"code\":\"" + code
                        + "\",\"password\":\"ExamplePassword123\",\"role\":\"" + role + "\"}");
        if (response.status() != 201) {
            throw new IllegalStateException("注册失败: " + response.body());
        }
        return response.text("username");
    }

    protected static Response loginPassword(String identifier, String password) throws Exception {
        return postJson("/api/v1/auth/login/password",
                "{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}");
    }

    protected static long insertUser(String username, String email, String password,
                                     boolean verified, boolean active, String role)
            throws Exception {
        String sql = "INSERT INTO users (username, display_name, email, password_hash, role, "
                + "email_verified_at, avatar_url, is_active, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, NULL, ?, ?, ?)";
        LocalDateTime now = TimeUtil.utcNow();
        try (Connection connection = Database.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, username);
            ps.setString(3, email);
            ps.setString(4, PasswordHasher.hash(password));
            ps.setString(5, role);
            ps.setObject(6, verified ? now : null);
            ps.setBoolean(7, active);
            ps.setObject(8, now);
            ps.setObject(9, now);
            ps.executeUpdate();
            try (var keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    protected static void insertCode(String email, String purpose, String rawCode, String status,
                                     LocalDateTime expiresAt, LocalDateTime consumedAt,
                                     int failedAttempts) throws Exception {
        String sql = "INSERT INTO email_verification_codes (email, code_hash, purpose, status, "
                + "expires_at, consumed_at, failed_attempts, ip_address, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, '127.0.0.1', ?)";
        try (Connection connection = Database.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, OtpService.hashCode(rawCode));
            ps.setString(3, purpose);
            ps.setString(4, status);
            ps.setObject(5, expiresAt);
            ps.setObject(6, consumedAt);
            ps.setInt(7, failedAttempts);
            ps.setObject(8, TimeUtil.utcNow());
            ps.executeUpdate();
        }
    }
}
