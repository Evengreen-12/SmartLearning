package com.zhixing.smartlearning;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.support.ApiTestBase;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 认证接口契约集成测试：真实 HTTP → Servlet → Service → JDBC(H2)。
 */
public class ApiIntegrationTest extends ApiTestBase {

    // ================= 健康检查与基础响应 =================

    @Test
    void healthReturnsOriginalContract() throws Exception {
        Response response = get("/api/v1/health");
        assertEquals(200, response.status());
        assertEquals(0, response.json().get("code").asInt());
        assertEquals("服务运行正常", response.text("message"));
        assertEquals("ok", response.json().get("data").get("status").asText());
        assertEquals("SmartLearning API", response.json().get("data").get("service").asText());
    }

    @Test
    void rootReturnsWelcomeMessage() throws Exception {
        Response response = get("/");
        assertEquals(200, response.status());
        assertEquals("欢迎使用知行课堂 SmartLearning API", response.text("message"));
        assertEquals("1.0.0", response.text("version"));
    }

    @Test
    void databaseHealthReturnsOk() throws Exception {
        Response response = get("/api/v1/health/db");
        assertEquals(200, response.status());
        assertEquals(0, response.json().get("code").asInt());
    }

    @Test
    void unknownPathReturnsJson404() throws Exception {
        // 业务接口统一受 JWT 保护：未登录访问未知路径返回 401，登录后返回统一 JSON 404
        Response anonymous = get("/api/v1/not-exists");
        assertEquals(401, anonymous.status());
        assertEquals(40102, anonymous.code());

        insertUser("unknown_path_student", "unknown.path@example.com", "ExamplePassword123",
                true, true, "student");
        Response login = loginPassword("unknown_path_student", "ExamplePassword123");
        String token = login.text("access_token");
        Response response = get("/api/v1/not-exists", token);
        assertEquals(404, response.status());
        assertEquals(40401, response.code());
        assertNotNull(response.text("message"));
    }

    @Test
    void wrongMethodReturnsJson405() throws Exception {
        Response response = get("/api/v1/auth/register");
        assertEquals(405, response.status());
        assertEquals(405, response.code());
    }

    // ================= 邮箱验证码 =================

    @Test
    void sendEmailCodeReturnsContract() throws Exception {
        Response response = postJson("/api/v1/auth/email-codes",
                "{\"email\":\"code1@example.com\",\"purpose\":\"register\"}");
        assertEquals(200, response.status());
        assertEquals("如果该邮箱符合发送条件，验证码将发送至邮箱", response.text("message"));
        assertEquals(300, response.json().get("expires_in").asInt());
        assertEquals(60, response.json().get("resend_after").asInt());
        assertNotNull(mailCode("code1@example.com", "register"));
    }

    @Test
    void invalidEmailReturns422() throws Exception {
        Response response = postJson("/api/v1/auth/email-codes",
                "{\"email\":\"not-an-email\",\"purpose\":\"register\"}");
        assertEquals(422, response.status());
        assertEquals(1001, response.code());
    }

    @Test
    void registerCodeSkippedForExistingEmail() throws Exception {
        insertUser("existing1", "existing1@example.com", "ExamplePassword123", true, true, "student");

        Response response = postJson("/api/v1/auth/email-codes",
                "{\"email\":\"existing1@example.com\",\"purpose\":\"register\"}");
        assertEquals(200, response.status());
        assertNull(mail.codeFor("existing1@example.com", "register"));
    }

    @Test
    void loginCodeSkippedForUnknownEmail() throws Exception {
        Response response = postJson("/api/v1/auth/email-codes",
                "{\"email\":\"nobody@example.com\",\"purpose\":\"login\"}");
        assertEquals(200, response.status());
        assertNull(mail.codeFor("nobody@example.com", "login"));
    }

    @Test
    void resendTooSoonReturns42901() throws Exception {
        sendCode("resend@example.com", "register");
        Response response = postJson("/api/v1/auth/email-codes",
                "{\"email\":\"resend@example.com\",\"purpose\":\"register\"}");
        assertEquals(429, response.status());
        assertEquals(42901, response.code());
    }

    @Test
    void smtpFailureReturns50201() throws Exception {
        mail.setShouldFail(true);
        Response response = postJson("/api/v1/auth/email-codes",
                "{\"email\":\"smtpfail@example.com\",\"purpose\":\"register\"}");
        mail.setShouldFail(false);
        assertEquals(502, response.status());
        assertEquals(50201, response.code());
    }

    // ================= 注册 =================

    @Test
    void registerStudentAndTeacher() throws Exception {
        Response student = registerFull("student001", "student001@example.com", "测试学生", "student");
        assertEquals(201, student.status());
        assertEquals("student001", student.text("username"));
        assertEquals("student", student.text("role"));
        assertNull(student.text("avatar_url"));
        assertTrue(student.json().get("password_hash") == null);

        Response teacher = registerFull("teacher001", "teacher001@example.com", "测试教师", "teacher");
        assertEquals(201, teacher.status());
        assertEquals("teacher", teacher.text("role"));
    }

    @Test
    void registerNormalizesUsernameAndEmail() throws Exception {
        Response response = registerFull("Student002", "Student002@Example.com", "学生二", "student");
        assertEquals(201, response.status());
        assertEquals("student002", response.text("username"));
        assertEquals("student002@example.com", response.text("email"));
    }

    @Test
    void registerInvalidRoleReturns422() throws Exception {
        String code = sendCode("badrole@example.com", "register");
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"badrole\",\"display_name\":\"badrole\","
                        + "\"email\":\"badrole@example.com\",\"code\":\"" + code
                        + "\",\"password\":\"ExamplePassword123\",\"role\":\"admin\"}");
        assertEquals(422, response.status());
        assertEquals(1001, response.code());
    }

    @Test
    void registerWeakPasswordReturns422() throws Exception {
        String code = sendCode("weakpw@example.com", "register");
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"weakpw\",\"display_name\":\"weakpw\","
                        + "\"email\":\"weakpw@example.com\",\"code\":\"" + code
                        + "\",\"password\":\"short\",\"role\":\"student\"}");
        assertEquals(422, response.status());
    }

    @Test
    void registerUsernameWithAtReturns422() throws Exception {
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"bad@name\",\"display_name\":\"bad\","
                        + "\"email\":\"at@example.com\",\"code\":\"123456\","
                        + "\"password\":\"ExamplePassword123\",\"role\":\"student\"}");
        assertEquals(422, response.status());
    }

    @Test
    void registerDuplicateUsernameReturns40901() throws Exception {
        register("dupuser", "dupuser1@example.com", "student");
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"dupuser\",\"display_name\":\"dupuser\","
                        + "\"email\":\"dupuser2@example.com\",\"code\":\"123456\","
                        + "\"password\":\"ExamplePassword123\",\"role\":\"student\"}");
        assertEquals(409, response.status());
        assertEquals(40901, response.code());
    }

    @Test
    void registerDuplicateEmailReturns40902() throws Exception {
        register("dupemail1", "dupemail@example.com", "student");
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"dupemail2\",\"display_name\":\"dupemail2\","
                        + "\"email\":\"dupemail@example.com\",\"code\":\"123456\","
                        + "\"password\":\"ExamplePassword123\",\"role\":\"student\"}");
        assertEquals(409, response.status());
        assertEquals(40902, response.code());
    }

    @Test
    void registerWrongCodeReturns40001() throws Exception {
        String code = sendCode("wrongcode@example.com", "register");
        String wrong = "123456".equals(code) ? "654321" : "123456";
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"wrongcode\",\"display_name\":\"wrongcode\","
                        + "\"email\":\"wrongcode@example.com\",\"code\":\"" + wrong
                        + "\",\"password\":\"ExamplePassword123\",\"role\":\"student\"}");
        assertEquals(400, response.status());
        assertEquals(40001, response.code());
    }

    @Test
    void registerCodePurposeMismatchReturns40003() throws Exception {
        String code = sendCode("mismatch@example.com", "register");
        Response response = postJson("/api/v1/auth/login/email-code",
                "{\"email\":\"mismatch@example.com\",\"code\":\"" + code + "\"}");
        assertEquals(400, response.status());
        assertEquals(40003, response.code());
    }

    @Test
    void registerExpiredCodeReturns40002() throws Exception {
        insertCode("expired@example.com", "register", "111111", "sent",
                com.zhixing.smartlearning.util.TimeUtil.utcNow().minusMinutes(10), null, 0);
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"expired\",\"display_name\":\"expired\","
                        + "\"email\":\"expired@example.com\",\"code\":\"111111\","
                        + "\"password\":\"ExamplePassword123\",\"role\":\"student\"}");
        assertEquals(400, response.status());
        assertEquals(40002, response.code());
    }

    @Test
    void codeAttemptsExceededReturns42903() throws Exception {
        insertCode("attempts@example.com", "reset_password", "222222", "sent",
                com.zhixing.smartlearning.util.TimeUtil.utcNow().plusMinutes(5), null, 0);
        for (int i = 0; i < 5; i++) {
            Response wrong = postJson("/api/v1/auth/password/reset",
                    "{\"email\":\"attempts@example.com\",\"code\":\"333333\","
                            + "\"new_password\":\"NewPassword123\"}");
            assertEquals(400, wrong.status());
            assertEquals(40001, wrong.code());
        }
        Response exceeded = postJson("/api/v1/auth/password/reset",
                "{\"email\":\"attempts@example.com\",\"code\":\"333333\","
                        + "\"new_password\":\"NewPassword123\"}");
        assertEquals(429, exceeded.status());
        assertEquals(42903, exceeded.code());
    }

    @Test
    void malformedJsonReturns422() throws Exception {
        Response response = postJson("/api/v1/auth/register", "{bad json");
        assertEquals(422, response.status());
        assertEquals(1001, response.code());
    }

    // ================= 登录 =================

    @Test
    void loginPasswordByUsernameAndEmail() throws Exception {
        register("loginuser", "loginuser@example.com", "student");

        Response byUsername = loginPassword("loginuser", "ExamplePassword123");
        assertEquals(200, byUsername.status());
        assertEquals("bearer", byUsername.text("token_type"));
        assertEquals(1800, byUsername.json().get("expires_in").asInt());
        assertEquals("loginuser", byUsername.json().get("user").get("username").asText());
        assertNotNull(byUsername.text("access_token"));
        assertNotNull(byUsername.text("refresh_token"));

        Response byEmail = loginPassword("loginuser@example.com", "ExamplePassword123");
        assertEquals(200, byEmail.status());
    }

    @Test
    void loginWrongPasswordReturns40101() throws Exception {
        register("wrongpw", "wrongpw@example.com", "student");
        Response response = loginPassword("wrongpw", "WrongPassword123");
        assertEquals(401, response.status());
        assertEquals(40101, response.code());
    }

    @Test
    void loginEmailCodeReturnsTokens() throws Exception {
        register("mailuser", "mailuser@example.com", "teacher");
        String code = sendCode("mailuser@example.com", "login");

        Response response = postJson("/api/v1/auth/login/email-code",
                "{\"email\":\"mailuser@example.com\",\"code\":\"" + code + "\"}");
        assertEquals(200, response.status());
        assertEquals("teacher", response.json().get("user").get("role").asText());
        assertNotNull(response.text("refresh_token"));
    }

    @Test
    void loginEmailCodeUnverifiedReturns40105() throws Exception {
        insertUser("unverified", "unverified@example.com", "ExamplePassword123",
                false, true, "student");
        insertCode("unverified@example.com", "login", "444444", "sent",
                com.zhixing.smartlearning.util.TimeUtil.utcNow().plusMinutes(5), null, 0);

        Response response = postJson("/api/v1/auth/login/email-code",
                "{\"email\":\"unverified@example.com\",\"code\":\"444444\"}");
        assertEquals(401, response.status());
        assertEquals(40105, response.code());
    }

    @Test
    void loginDisabledAccountReturns40101() throws Exception {
        insertUser("disabled1", "disabled1@example.com", "ExamplePassword123",
                true, false, "student");
        Response response = loginPassword("disabled1", "ExamplePassword123");
        assertEquals(401, response.status());
        assertEquals(40101, response.code());
    }

    @Test
    void loginEmailCodeDisabledAccountReturns40106() throws Exception {
        insertUser("disabled2", "disabled2@example.com", "ExamplePassword123",
                true, false, "student");
        insertCode("disabled2@example.com", "login", "555555", "sent",
                com.zhixing.smartlearning.util.TimeUtil.utcNow().plusMinutes(5), null, 0);

        Response response = postJson("/api/v1/auth/login/email-code",
                "{\"email\":\"disabled2@example.com\",\"code\":\"555555\"}");
        assertEquals(401, response.status());
        assertEquals(40106, response.code());
    }

    // ================= 当前用户 / 令牌 =================

    @Test
    void meReturnsCurrentUser() throws Exception {
        register("meuser", "meuser@example.com", "student");
        String access = loginPassword("meuser", "ExamplePassword123").text("access_token");

        Response response = get("/api/v1/auth/me", access);
        assertEquals(200, response.status());
        assertEquals("meuser", response.text("username"));
        assertEquals("meuser@example.com", response.text("email"));
        assertEquals("student", response.text("role"));
    }

    @Test
    void meWithoutTokenReturns40102() throws Exception {
        Response response = get("/api/v1/auth/me");
        assertEquals(401, response.status());
        assertEquals(40102, response.code());
    }

    @Test
    void invalidTokenReturns40102() throws Exception {
        Response response = get("/api/v1/auth/me", "not-a-jwt");
        assertEquals(401, response.status());
        assertEquals(40102, response.code());
    }

    @Test
    void expiredTokenReturns40103() throws Exception {
        String secret = AppConfig.get().jwtSecret();
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        String expired = Jwts.builder()
                .subject("1")
                .claim("sid", "1")
                .claim("type", "access")
                .issuer("smartlearning")
                .issuedAt(Date.from(Instant.now().minus(2, ChronoUnit.HOURS)))
                .expiration(Date.from(Instant.now().minus(1, ChronoUnit.HOURS)))
                .id("test-jti")
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        Response response = get("/api/v1/auth/me", expired);
        assertEquals(401, response.status());
        assertEquals(40103, response.code());
    }

    @Test
    void refreshRotatesAndDetectsReuse() throws Exception {
        register("refreshuser", "refreshuser@example.com", "student");
        Response login = loginPassword("refreshuser", "ExamplePassword123");
        String refreshToken = login.text("refresh_token");

        Response rotated = postJson("/api/v1/auth/refresh",
                "{\"refresh_token\":\"" + refreshToken + "\"}");
        assertEquals(200, rotated.status());
        String newRefresh = rotated.text("refresh_token");
        assertNotNull(newRefresh);
        assertTrue(!newRefresh.equals(refreshToken));

        Response reuse = postJson("/api/v1/auth/refresh",
                "{\"refresh_token\":\"" + refreshToken + "\"}");
        assertEquals(401, reuse.status());
        assertEquals(40107, reuse.code());

        // 重用被检测后，整个令牌族被撤销，新令牌同样失效
        Response afterReuse = postJson("/api/v1/auth/refresh",
                "{\"refresh_token\":\"" + newRefresh + "\"}");
        assertEquals(401, afterReuse.status());
        assertEquals(40107, afterReuse.code());
    }

    @Test
    void logoutRevokesSession() throws Exception {
        register("logoutuser", "logoutuser@example.com", "student");
        Response login = loginPassword("logoutuser", "ExamplePassword123");
        String access = login.text("access_token");

        Response logout = postJson("/api/v1/auth/logout", "{}", access);
        assertEquals(200, logout.status());
        assertEquals("退出登录成功", logout.text("message"));

        Response me = get("/api/v1/auth/me", access);
        assertEquals(401, me.status());
        assertEquals(40104, me.code());
    }

    // ================= 重置密码 =================

    @Test
    void resetPasswordRevokesOldSessions() throws Exception {
        insertUser("resetuser", "resetuser@example.com", "ExamplePassword123",
                true, true, "student");
        String access = loginPassword("resetuser", "ExamplePassword123").text("access_token");
        String code = sendCode("resetuser@example.com", "reset_password");

        Response reset = postJson("/api/v1/auth/password/reset",
                "{\"email\":\"resetuser@example.com\",\"code\":\"" + code
                        + "\",\"new_password\":\"NewPassword123\"}");
        assertEquals(200, reset.status());
        assertEquals("密码重置成功", reset.text("message"));

        Response me = get("/api/v1/auth/me", access);
        assertEquals(401, me.status());
        assertEquals(40104, me.code());

        assertEquals(401, loginPassword("resetuser", "ExamplePassword123").status());
        assertEquals(200, loginPassword("resetuser", "NewPassword123").status());
    }

    @Test
    void resetCodeCannotBeUsedTwice() throws Exception {
        insertUser("onceuser", "onceuser@example.com", "ExamplePassword123",
                true, true, "student");
        String code = sendCode("onceuser@example.com", "reset_password");

        Response first = postJson("/api/v1/auth/password/reset",
                "{\"email\":\"onceuser@example.com\",\"code\":\"" + code
                        + "\",\"new_password\":\"NewPassword123\"}");
        assertEquals(200, first.status());

        Response second = postJson("/api/v1/auth/password/reset",
                "{\"email\":\"onceuser@example.com\",\"code\":\"" + code
                        + "\",\"new_password\":\"AnotherPassword123\"}");
        assertEquals(409, second.status());
        assertEquals(40903, second.code());
    }

    // ================= 中文编码 =================

    @Test
    void chineseFieldsAreEncodedCorrectly() throws Exception {
        String code = sendCode("chinese@example.com", "register");
        Response response = postJson("/api/v1/auth/register",
                "{\"username\":\"chinese\",\"display_name\":\"测试学生\","
                        + "\"email\":\"chinese@example.com\",\"code\":\"" + code
                        + "\",\"password\":\"ExamplePassword123\",\"role\":\"student\"}");
        assertEquals(201, response.status());
        assertEquals("测试学生", response.text("display_name"));
    }

    // ------------------------------------------------------------------
    private static Response registerFull(String username, String email,
                                         String displayName, String role) throws Exception {
        String code = sendCode(email, "register");
        return postJson("/api/v1/auth/register",
                "{\"username\":\"" + username + "\",\"display_name\":\"" + displayName
                        + "\",\"email\":\"" + email + "\",\"code\":\"" + code
                        + "\",\"password\":\"ExamplePassword123\",\"role\":\"" + role + "\"}");
    }

    private static String mailCode(String email, String purpose) {
        return mail.codeFor(email, purpose);
    }
}
