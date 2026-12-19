package com.zhixing.smartlearning;

import com.fasterxml.jackson.databind.JsonNode;
import com.zhixing.smartlearning.db.Database;
import com.zhixing.smartlearning.support.ApiTestBase;
import com.zhixing.smartlearning.util.TimeUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 学生端业务 API 集成测试：通过真实 HTTP + H2 验证课程订阅、学习进度覆盖率、
 * 考试判分 / 越权、讨论权限、推荐与学情聚合等后端规则。
 */
class StudentBusinessApiTest extends ApiTestBase {

    private static final String PASSWORD = "ExamplePassword123";

    private long courseId;
    private long lessonId;
    private long examId;
    private long singleQuestionId;
    private long multipleQuestionId;
    private String token;
    private String otherToken;

    @BeforeEach
    void setUpBusinessData() throws Exception {
        long teacherId = insertUser("teacher1", "teacher1@example.com", PASSWORD, true, true, "teacher");
        insertUser("student1", "student1@example.com", PASSWORD, true, true, "student");
        insertUser("student2", "student2@example.com", PASSWORD, true, true, "student");
        long categoryId = insertCategory("编程开发");
        courseId = insertCourse(categoryId, teacherId, "Java 全栈实战");
        long chapterId = insertChapter(courseId, "第一章 导学");
        lessonId = insertLesson(courseId, chapterId, "1.1 课程介绍", 100);

        singleQuestionId = insertQuestion(courseId, teacherId, "single",
                "Java 的入口方法是？", "A", 10);
        insertOption(singleQuestionId, "A", "main", true, 0);
        insertOption(singleQuestionId, "B", "start", false, 1);

        multipleQuestionId = insertQuestion(courseId, teacherId, "multiple",
                "下列哪些运行在 JVM 上？", "A,B", 10);
        insertOption(multipleQuestionId, "A", "Java", true, 0);
        insertOption(multipleQuestionId, "B", "Kotlin", true, 1);
        insertOption(multipleQuestionId, "C", "C++", false, 2);

        examId = insertExam(courseId, teacherId, "practice", "Java 练习卷", false, 3);
        insertExamQuestion(examId, singleQuestionId, 0, 10);
        insertExamQuestion(examId, multipleQuestionId, 1, 10);

        token = loginToken("student1");
        otherToken = loginToken("student2");
    }

    // ------------------------------------------------------------------
    // 课程与订阅
    // ------------------------------------------------------------------

    @Test
    @DisplayName("未登录访问业务接口返回 401")
    void businessApiRequiresLogin() throws Exception {
        assertEquals(401, get("/api/v1/courses").status());
    }

    @Test
    @DisplayName("课程列表 / 详情 / 章节返回真实数据")
    void courseListDetailAndChapters() throws Exception {
        Response list = get("/api/v1/courses?page=1&page_size=10", token);
        assertEquals(200, list.status());
        JsonNode items = list.json().get("items");
        assertEquals(1, items.size());
        assertEquals("Java 全栈实战", items.get(0).get("title").asText());
        assertEquals("unsubscribed", items.get(0).get("status").asText());

        Response detail = get("/api/v1/courses/" + courseId, token);
        assertEquals(200, detail.status());
        assertEquals("Java 全栈实战", detail.json().get("title").asText());
        assertFalse(detail.json().get("subscribed").asBoolean());

        Response chapters = get("/api/v1/courses/" + courseId + "/chapters", token);
        assertEquals(200, chapters.status());
        assertEquals(1, chapters.json().get("items").size());
        assertEquals(1, chapters.json().get("items").get(0).get("lessons").size());
    }

    @Test
    @DisplayName("未订阅无法访问课时，订阅后可以访问且重复订阅保持幂等")
    void enrollGatesLessonAccess() throws Exception {
        assertEquals(40302, get("/api/v1/lessons/" + lessonId, token).code());

        Response enroll = postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);
        assertEquals(200, enroll.status());
        assertEquals("subscribed", enroll.json().get("status").asText());

        Response again = postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);
        assertEquals(200, again.status());
        assertEquals("subscribed", again.json().get("status").asText());

        Response lesson = get("/api/v1/lessons/" + lessonId, token);
        assertEquals(200, lesson.status());
        assertEquals("1.1 课程介绍", lesson.json().get("title").asText());
    }

    @Test
    @DisplayName("推荐课程排除已订阅课程")
    void recommendationsExcludeEnrolledCourse() throws Exception {
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);

        Response recommend = get("/api/v1/courses/recommendations?limit=4", token);
        assertEquals(200, recommend.status());
        for (JsonNode item : recommend.json().get("items")) {
            assertTrue(item.get("id").asLong() != courseId, "推荐不应包含已订阅课程");
        }
    }

    // ------------------------------------------------------------------
    // 学习进度：区间覆盖率
    // ------------------------------------------------------------------

    @Test
    @DisplayName("进度按观看区间并集判定完成，拖动跳变不计入覆盖")
    void progressRequiresRealCoverage() throws Exception {
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);

        Response partial = reportProgress("[{\"start_second\":0,\"end_second\":30}]", 30);
        assertEquals(200, partial.status());
        assertFalse(partial.json().get("completed").asBoolean());

        // 模拟拖动到末尾：只上报终点，不产生新的有效区间
        Response dragged = reportProgress("[]", 100);
        assertEquals(200, dragged.status());
        assertFalse(dragged.json().get("completed").asBoolean());
        assertEquals(30, dragged.json().get("watched_seconds").asInt());

        Response finished = reportProgress("[{\"start_second\":30,\"end_second\":95}]", 95);
        assertEquals(200, finished.status());
        assertTrue(finished.json().get("completed").asBoolean());
        assertEquals(95, finished.json().get("watched_seconds").asInt());
    }

    @Test
    @DisplayName("未订阅学生上报学习进度被拒绝")
    void progressRequiresEnrollment() throws Exception {
        Response response = reportProgress("[{\"start_second\":0,\"end_second\":10}]", 10);
        assertEquals(40302, response.code());
    }

    // ------------------------------------------------------------------
    // 考试
    // ------------------------------------------------------------------

    @Test
    @DisplayName("选题接口不返回正确答案与解析")
    void startedAttemptHidesAnswers() throws Exception {
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);
        Response start = postJson("/api/v1/exams/" + examId + "/start", "{}", token);
        assertEquals(200, start.status());
        JsonNode questions = start.json().get("questions");
        assertEquals(2, questions.size());
        assertEquals("single", questions.get(0).get("question_type").asText());
        for (JsonNode question : questions) {
            assertFalse(question.has("analysis"), "试题不得返回解析");
            assertFalse(question.has("correct_answer"), "试题不得返回正确答案");
            for (JsonNode option : question.get("options")) {
                assertFalse(option.has("correct"), "选项不得返回是否正确");
            }
        }
    }

    @Test
    @DisplayName("交卷后客观题即时判分，成绩与错题正确落库")
    void submitObjectiveExam() throws Exception {
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);
        long attemptId = startAttempt(token);

        Response saved = putJson("/api/v1/exam-attempts/" + attemptId + "/answers",
                answersPayload(), token);
        assertEquals(200, saved.status());
        assertEquals(2, saved.json().get("saved").asInt());

        Response submit = postJson("/api/v1/exam-attempts/" + attemptId + "/submit", "{}", token);
        assertEquals(200, submit.status());
        assertEquals(20, submit.json().get("objective_score").asInt());
        assertEquals(20, submit.json().get("total_score").asInt());
        assertTrue(submit.json().get("graded").asBoolean());

        Response result = get("/api/v1/exam-attempts/" + attemptId + "/result", token);
        assertEquals(200, result.status());
        assertEquals(20, result.json().get("score").asInt());
        assertTrue(result.json().get("result_released").asBoolean());

        Response scores = get("/api/v1/scores", token);
        assertEquals(1, scores.json().get("items").size());

        Response wrong = get("/api/v1/wrong-questions", token);
        assertEquals(0, wrong.json().get("items").size(), "全对不应产生错题");

        // 重复交卷被拒绝
        assertEquals(40905, postJson("/api/v1/exam-attempts/" + attemptId + "/submit",
                "{}", token).code());
    }

    @Test
    @DisplayName("学生不能读取他人的答卷")
    void attemptIsOwnedByStudent() throws Exception {
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);
        long attemptId = startAttempt(token);

        Response forbidden = get("/api/v1/exam-attempts/" + attemptId, otherToken);
        assertEquals(40301, forbidden.code());
    }

    @Test
    @DisplayName("正式卷未发布成绩时结果接口返回 40014")
    void formalExamResultHiddenUntilReleased() throws Exception {
        long formalExamId = insertExam(courseId, teacherOfCourse(), "formal",
                "Java 正式考试", false, 3);
        insertExamQuestion(formalExamId, singleQuestionId, 0, 10);
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);

        Response start = postJson("/api/v1/exams/" + formalExamId + "/start", "{}", token);
        long attemptId = start.json().get("attempt_id").asLong();
        putJson("/api/v1/exam-attempts/" + attemptId + "/answers",
                "{\"answers\":[{\"question_id\":" + singleQuestionId + ",\"answer\":\"A\"}]}",
                token);
        assertEquals(200, postJson("/api/v1/exam-attempts/" + attemptId + "/submit",
                "{}", token).status());

        assertEquals(40014, get("/api/v1/exam-attempts/" + attemptId + "/result", token).code());
    }

    @Test
    @DisplayName("非法选项答案被服务端拒绝")
    void invalidAnswerRejected() throws Exception {
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);
        long attemptId = startAttempt(token);

        Response invalid = putJson("/api/v1/exam-attempts/" + attemptId + "/answers",
                "{\"answers\":[{\"question_id\":" + singleQuestionId + ",\"answer\":\"Z\"}]}",
                token);
        assertEquals(40013, invalid.code());
    }

    // ------------------------------------------------------------------
    // 讨论
    // ------------------------------------------------------------------

    @Test
    @DisplayName("发帖、回复正常，他人不能删除我的帖子")
    void discussionPermissions() throws Exception {
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);

        Response created = postJson("/api/v1/discussions",
                "{\"course_id\":" + courseId
                        + ",\"content\":\"第一章怎么预习？\",\"category\":\"提问\"}", token);
        assertEquals(200, created.status());
        long discussionId = created.json().get("id").asLong();
        assertTrue(created.json().get("mine").asBoolean());

        Response reply = postJson("/api/v1/discussions/" + discussionId
                        + "/replies?course_id=" + courseId,
                "{\"content\":\"先看导学视频\"}", token);
        assertEquals(200, reply.status());

        // 另一位已订阅学生也不能删除他人的帖子
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", otherToken);
        Response othersDelete = delete("/api/v1/discussions/" + discussionId
                + "?course_id=" + courseId, otherToken);
        assertEquals(40301, othersDelete.code());

        Response ownerDelete = delete("/api/v1/discussions/" + discussionId
                + "?course_id=" + courseId, token);
        assertEquals(200, ownerDelete.status());
    }

    // ------------------------------------------------------------------
    // 学情
    // ------------------------------------------------------------------

    @Test
    @DisplayName("学情总览与学习足迹返回真实聚合数据")
    void analyticsOverviewAndFootprint() throws Exception {
        postJson("/api/v1/courses/" + courseId + "/enroll", "{}", token);
        reportProgress("[{\"start_second\":0,\"end_second\":95}]", 95);

        Response overview = get("/api/v1/analytics/overview?period=WEEK", token);
        assertEquals(200, overview.status());
        assertEquals("WEEK", overview.json().get("period").asText());
        assertTrue(overview.json().get("study_minutes").asInt() > 0);
        assertEquals(1, overview.json().get("course_progress").size());

        Response footprint = get("/api/v1/analytics/footprint", token);
        assertEquals(200, footprint.status());
        assertFalse(footprint.json().get("course_options").isEmpty());
        assertEquals("Java 全栈实战",
                footprint.json().get("course_options").get(0).get("title").asText());

        Response courseAnalytics = get("/api/v1/analytics/courses/" + courseId
                + "?period=WEEK", token);
        assertEquals(200, courseAnalytics.status());
        assertEquals("Java 全栈实战", courseAnalytics.json().get("course_title").asText());
    }

    @Test
    @DisplayName("首页聚合返回待办与推荐")
    void homeAggregatesTodosAndRecommendations() throws Exception {
        Response home = get("/api/v1/home", token);
        assertEquals(200, home.status());
        assertNotNull(home.json().get("stats"));
        assertDoesNotThrow(() -> home.json().get("todos").size());
    }

    // ------------------------------------------------------------------
    // 工具方法
    // ------------------------------------------------------------------

    private Response reportProgress(String segmentsJson, int position) throws Exception {
        String body = "{\"position_seconds\":" + position
                + ",\"watched_seconds\":0,\"duration_seconds\":100,\"segments\":"
                + segmentsJson + "}";
        return postJson("/api/v1/lessons/" + lessonId + "/progress", body, token);
    }

    private long startAttempt(String accessToken) throws Exception {
        Response start = postJson("/api/v1/exams/" + examId + "/start", "{}", accessToken);
        assertEquals(200, start.status());
        return start.json().get("attempt_id").asLong();
    }

    private String answersPayload() {
        return "{\"answers\":[{\"question_id\":" + singleQuestionId
                + ",\"answer\":\"A\"},{\"question_id\":" + multipleQuestionId
                + ",\"answer\":\"A,B\"}]}";
    }

    private long teacherOfCourse() throws Exception {
        try (Connection connection = Database.getConnection();
             PreparedStatement ps = connection.prepareStatement(
                     "SELECT teacher_id FROM courses WHERE id = ?")) {
            ps.setLong(1, courseId);
            try (var rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private long insertCategory(String name) throws Exception {
        return insertReturningId(
                "INSERT INTO course_categories (name, sort_order, created_at, updated_at) "
                        + "VALUES (?, 0, ?, ?)",
                name, TimeUtil.utcNow(), TimeUtil.utcNow());
    }

    private long insertCourse(long categoryId, long teacherId, String title) throws Exception {
        LocalDateTime now = TimeUtil.utcNow();
        return insertReturningId(
                "INSERT INTO courses (category_id, teacher_id, title, summary, cover_url, "
                        + "objectives, target_audience, difficulty, status, popularity, "
                        + "published_at, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, NULL, ?, ?, ?, 'published', 0, ?, ?, ?)",
                categoryId, teacherId, title, "课程简介", "理解核心知识", "零基础学生",
                "入门到进阶", now, now, now);
    }

    private long insertChapter(long courseIdValue, String title) throws Exception {
        return insertReturningId(
                "INSERT INTO course_chapters (course_id, title, sort_order, created_at, updated_at) "
                        + "VALUES (?, ?, 0, ?, ?)",
                courseIdValue, title, TimeUtil.utcNow(), TimeUtil.utcNow());
    }

    private long insertLesson(long courseIdValue, long chapterIdValue, String title,
                              int durationSeconds) throws Exception {
        return insertReturningId(
                "INSERT INTO course_lessons (chapter_id, course_id, title, video_url, "
                        + "duration_seconds, description, sort_order, is_preview, "
                        + "created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, 0, FALSE, ?, ?)",
                chapterIdValue, courseIdValue, title,
                "https://example.com/demo.mp4", durationSeconds, "课时简介",
                TimeUtil.utcNow(), TimeUtil.utcNow());
    }

    private long insertQuestion(long courseIdValue, long teacherIdValue, String type,
                                String stem, String knowledgeTag, int score) throws Exception {
        return insertReturningId(
                "INSERT INTO questions (course_id, teacher_id, question_type, stem, analysis, "
                        + "knowledge_tag, score, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                courseIdValue, teacherIdValue, type, stem, "解析内容", knowledgeTag, score,
                TimeUtil.utcNow(), TimeUtil.utcNow());
    }

    private void insertOption(long questionIdValue, String key, String content,
                              boolean correct, int sortOrder) throws Exception {
        try (Connection connection = Database.getConnection();
             PreparedStatement ps = connection.prepareStatement(
                     "INSERT INTO question_options (question_id, option_key, content, "
                             + "is_correct, sort_order) VALUES (?, ?, ?, ?, ?)")) {
            ps.setLong(1, questionIdValue);
            ps.setString(2, key);
            ps.setString(3, content);
            ps.setBoolean(4, correct);
            ps.setInt(5, sortOrder);
            ps.executeUpdate();
        }
    }

    private long insertExam(long courseIdValue, long teacherIdValue, String type, String title,
                            boolean resultReleased, int maxAttempts) throws Exception {
        LocalDateTime now = TimeUtil.utcNow();
        return insertReturningId(
                "INSERT INTO exams (course_id, teacher_id, title, description, exam_type, "
                        + "duration_minutes, total_score, pass_score, max_attempts, status, "
                        + "result_released, start_at, end_at, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, 30, 20, 12, ?, 'published', ?, NULL, NULL, ?, ?)",
                courseIdValue, teacherIdValue, title, "考试说明", type, maxAttempts,
                resultReleased, now, now);
    }

    private void insertExamQuestion(long examIdValue, long questionIdValue,
                                    int sortOrder, int score) throws Exception {
        try (Connection connection = Database.getConnection();
             PreparedStatement ps = connection.prepareStatement(
                     "INSERT INTO exam_questions (exam_id, question_id, sort_order, score) "
                             + "VALUES (?, ?, ?, ?)")) {
            ps.setLong(1, examIdValue);
            ps.setLong(2, questionIdValue);
            ps.setInt(3, sortOrder);
            ps.setInt(4, score);
            ps.executeUpdate();
        }
    }

    private long insertReturningId(String sql, Object... params) throws Exception {
        try (Connection connection = Database.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql,
                     Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
            try (var keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }
}
