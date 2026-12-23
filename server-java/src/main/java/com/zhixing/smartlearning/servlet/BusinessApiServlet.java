package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dto.business.CheckinDtos;
import com.zhixing.smartlearning.dto.business.CommerceDtos;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.dto.business.ExamDtos;
import com.zhixing.smartlearning.dto.business.PortalDtos;
import com.zhixing.smartlearning.dto.business.SocialDtos;
import com.zhixing.smartlearning.dto.business.TeacherDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.model.CurrentAuth;
import com.zhixing.smartlearning.service.AiService;
import com.zhixing.smartlearning.service.CheckinService;
import com.zhixing.smartlearning.service.CommerceService;
import com.zhixing.smartlearning.service.CourseService;
import com.zhixing.smartlearning.service.ExamService;
import com.zhixing.smartlearning.service.LearnerService;
import com.zhixing.smartlearning.service.SocialService;
import com.zhixing.smartlearning.service.TeacherService;
import com.zhixing.smartlearning.service.VideoService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学生端 / 教师端业务 API 统一入口：Servlet → Service → DAO → JDBC。
 *
 * <p>路由按「方法 + 路径模式」匹配，路径参数使用 {name}；身份一律来自 AuthFilter 校验后的
 * CurrentAuth，绝不依据客户端提交的 user_id / role 判断权限。</p>
 */
public class BusinessApiServlet extends BaseJsonServlet {

    @FunctionalInterface
    private interface Handler {
        Object handle(Ctx ctx) throws Exception;
    }

    private record Route(String method, String[] pattern, Handler handler) {
    }

    private static final class Ctx {
        private final HttpServletRequest request;
        private final Map<String, String> pathVars;
        private final CurrentAuth auth;

        private Ctx(HttpServletRequest request, Map<String, String> pathVars, CurrentAuth auth) {
            this.request = request;
            this.pathVars = pathVars;
            this.auth = auth;
        }

        private long userId() {
            return auth.user().id();
        }

        private String role() {
            return auth.user().role();
        }

        private long pathLong(String name) {
            String value = pathVars.get(name);
            try {
                return Long.parseLong(value);
            } catch (RuntimeException e) {
                throw ApiException.notFound();
            }
        }

        private String path(String name) {
            return pathVars.get(name);
        }

        private String param(String name) {
            return request.getParameter(name);
        }

        /** 读取查询参数或 multipart 表单字段的长整型值，缺失或非法返回 null。 */
        private Long optionalLongParameter(String name) {
            String value = request.getParameter(name);
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                return Long.parseLong(value.trim());
            } catch (RuntimeException e) {
                return null;
            }
        }

        /** 读取 multipart 上传的文件部分（BusinessApiServlet 已在 web.xml 配置 multipart）。 */
        private javax.servlet.http.Part part(String name) {
            try {
                return request.getPart(name);
            } catch (IllegalStateException sizeExceeded) {
                throw ApiException.validation("上传内容超出大小限制");
            } catch (Exception e) {
                return null;
            }
        }

        private Long optionalLongParam(String name) {
            String value = request.getParameter(name);
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                return Long.parseLong(value.trim());
            } catch (NumberFormatException e) {
                throw ApiException.validation("参数 " + name + " 必须为数字");
            }
        }

        private long longParam(String name, long defaultValue) {
            String value = request.getParameter(name);
            if (value == null || value.isBlank()) {
                return defaultValue;
            }
            try {
                return Long.parseLong(value.trim());
            } catch (NumberFormatException e) {
                throw ApiException.validation("参数 " + name + " 必须为数字");
            }
        }

        private <T> T body(Class<T> type) {
            return parseBody(request, type);
        }

        private void requireTeacher() {
            if (!"teacher".equals(role())) {
                throw ApiException.forbidden();
            }
        }
    }

    private static final List<Route> ROUTES = new ArrayList<>();

    static {
        // ---------------- 课程广场 ----------------
        get("/api/v1/course-categories", ctx ->
                new CourseDtos.CategoryListDto(CourseService.listCategories()));
        get("/api/v1/courses", ctx -> {
            String keyword = ctx.param("keyword");
            Long categoryId = ctx.optionalLongParam("category_id");
            String sort = ctx.param("sort");
            int page = (int) ctx.longParam("page", 1);
            int pageSize = (int) ctx.longParam("page_size", 6);
            return CourseService.listCourses(keyword, categoryId, sort, page, pageSize,
                    ctx.userId());
        });
        get("/api/v1/courses/recommendations", ctx ->
                new CourseDtos.RecommendationListDto(
                        com.zhixing.smartlearning.service.RecommendationService
                                .listRecommendationDtos(ctx.userId())));
        get("/api/v1/courses/{id}", ctx ->
                CourseService.getDetail(ctx.pathLong("id"), ctx.userId()));
        get("/api/v1/courses/{id}/chapters", ctx ->
                new CourseDtos.ChapterListDto(
                        CourseService.listChapters(ctx.pathLong("id"), ctx.userId())));
        get("/api/v1/courses/{id}/enrollment", ctx ->
                CourseService.getEnrollment(ctx.pathLong("id"), ctx.userId()));
        post("/api/v1/courses/{id}/enroll", ctx ->
                CourseService.enroll(ctx.pathLong("id"), ctx.userId()));
        // ---- 电商化：订阅 / 下单 / 评价 ----
        post("/api/v1/courses/{id}/subscribe", ctx ->
                CommerceService.subscribe(ctx.userId(), ctx.pathLong("id")));
        delete("/api/v1/courses/{id}/subscribe", ctx ->
                CommerceService.unsubscribe(ctx.userId(), ctx.pathLong("id")));
        post("/api/v1/courses/{id}/order", ctx ->
                CommerceService.createOrder(ctx.userId(), ctx.pathLong("id")));
        get("/api/v1/courses/{id}/reviews", ctx ->
                CommerceService.listReviews(ctx.pathLong("id")));
        post("/api/v1/courses/{id}/reviews", ctx ->
                CommerceService.submitReview(ctx.userId(),
                        ctx.body(CommerceDtos.ReviewRequest.class)));
        get("/api/v1/courses/{id}/resources", ctx ->
                new CourseDtos.ResourceListDto(
                        CourseService.listResources(ctx.pathLong("id"), ctx.userId())));
        post("/api/v1/courses/{courseId}/resources/{resourceId}/complete", ctx ->
                CourseService.completeResource(ctx.pathLong("resourceId"), ctx.pathLong("courseId"),
                        ctx.userId()));

        // ---------------- 我的课程 / 视频 ----------------
        get("/api/v1/my/courses", ctx ->
                new CourseDtos.MyCourseListDto(CourseService.listMyCourses(ctx.userId())));
        get("/api/v1/lessons/{id}", ctx ->
                CourseService.getLesson(ctx.pathLong("id"), ctx.userId()));
        get("/api/v1/lessons/{id}/progress", ctx ->
                CourseService.getProgress(ctx.pathLong("id"), ctx.userId()));
        post("/api/v1/lessons/{id}/progress", ctx ->
                CourseService.reportProgress(ctx.pathLong("id"), ctx.userId(),
                        ctx.body(CourseDtos.ProgressReportRequest.class)));

        // ---------------- 首页 / 公告 ----------------
        get("/api/v1/home", ctx -> LearnerService.home(ctx.userId()));
        get("/api/v1/todos/{todoId}", ctx ->
                LearnerService.findTodo(ctx.userId(), ctx.path("todoId")));
        get("/api/v1/announcements", ctx ->
                new SocialDtos.AnnouncementListDto(SocialService.listAnnouncements(ctx.userId())));
        get("/api/v1/announcements/{id}", ctx ->
                SocialService.getAnnouncement(ctx.pathLong("id"), ctx.userId()));

        // ---------------- 考试 ----------------
        get("/api/v1/exams", ctx ->
                new ExamDtos.ExamListDto(
                        ExamService.listExams(ctx.userId(), ctx.optionalLongParam("course_id"))));
        get("/api/v1/exams/{id}", ctx ->
                ExamService.getExamDetail(ctx.pathLong("id"), ctx.userId()));
        post("/api/v1/exams/{id}/start", ctx ->
                ExamService.startAttempt(ctx.pathLong("id"), ctx.userId()));
        get("/api/v1/exam-attempts/{id}", ctx ->
                ExamService.resumeAttempt(ctx.pathLong("id"), ctx.userId()));
        put("/api/v1/exam-attempts/{id}/answers", ctx ->
                ExamService.saveAnswers(ctx.pathLong("id"), ctx.userId(),
                        ctx.body(ExamDtos.SaveAnswersRequest.class)));
        post("/api/v1/exam-attempts/{id}/submit", ctx ->
                ExamService.submitAttempt(ctx.pathLong("id"), ctx.userId()));
        post("/api/v1/exam-attempts/{id}/risk-events", ctx ->
                ExamService.recordRiskEvents(ctx.pathLong("id"), ctx.userId(),
                        ctx.body(ExamDtos.RiskEventsRequest.class)));
        get("/api/v1/exam-attempts/{id}/result", ctx ->
                ExamService.getResult(ctx.pathLong("id"), ctx.userId()));
        get("/api/v1/scores", ctx ->
                new ExamDtos.ScoreListDto(ExamService.listScores(ctx.userId())));
        get("/api/v1/wrong-questions", ctx ->
                new ExamDtos.WrongQuestionListDto(ExamService.listWrongQuestions(ctx.userId())));

        // ---------------- 讨论 ----------------
        get("/api/v1/discussions", ctx -> {
            Long courseId = ctx.optionalLongParam("course_id");
            if (courseId == null) {
                throw ApiException.validation("缺少 course_id 参数");
            }
            return new SocialDtos.DiscussionListDto(SocialService.listDiscussions(courseId,
                    ctx.userId(), ctx.role(), ctx.param("category"), ctx.param("keyword"),
                    ctx.param("sort")));
        });
        post("/api/v1/discussions", ctx -> SocialService.createDiscussion(ctx.userId(), ctx.role(),
                ctx.body(SocialDtos.CreateDiscussionRequest.class)));
        get("/api/v1/discussions/{id}", ctx ->
                SocialService.getDiscussion(requiredCourseId(ctx), ctx.pathLong("id"),
                        ctx.userId(), ctx.role()));
        delete("/api/v1/discussions/{id}", ctx ->
                SocialService.deleteDiscussion(ctx.pathLong("id"),
                        requiredCourseId(ctx), ctx.userId(), ctx.role()));
        get("/api/v1/discussions/{id}/replies", ctx ->
                new SocialDtos.ReplyListDto(SocialService.listReplies(requiredCourseId(ctx),
                        ctx.pathLong("id"), ctx.userId(), ctx.role())));
        post("/api/v1/discussions/{id}/replies", ctx ->
                SocialService.createReply(requiredCourseId(ctx), ctx.pathLong("id"),
                        ctx.userId(), ctx.role(), ctx.body(SocialDtos.CreateReplyRequest.class)));
        post("/api/v1/discussions/{id}/like", ctx ->
                SocialService.likeDiscussion(requiredCourseId(ctx), ctx.pathLong("id"),
                        ctx.userId(), ctx.role()));
        delete("/api/v1/discussion-replies/{id}", ctx ->
                SocialService.deleteReply(ctx.pathLong("id"), requiredCourseId(ctx),
                        ctx.userId(), ctx.role()));

        // ---------------- 直播 ----------------
        get("/api/v1/live-sessions", ctx ->
                new PortalDtos.LiveSessionListDto(
                        LearnerService.liveSessions(ctx.userId(),
                                ctx.optionalLongParam("course_id"))));
        get("/api/v1/live-sessions/{id}", ctx ->
                LearnerService.liveSession(ctx.userId(), ctx.pathLong("id")));

        // ---------------- AI ----------------

        //服务器收到这个 POST 请求，交给 AiService.chat() 处理。
        //把请求体 JSON 解析成 Java 对象
        post("/api/v1/ai/chat", ctx -> AiService.chat(ctx.userId(), ctx.role(),
                ctx.body(PortalDtos.AiChatRequest.class)));


        get("/api/v1/ai/conversations/{id}", ctx ->
                AiService.conversation(ctx.userId(), ctx.pathLong("id")));
        // 章节整体 AI 总结（缓存优先）
        get("/api/v1/ai/chapters/{id}/summary", ctx ->
                AiService.chapterSummary(ctx.userId(), ctx.pathLong("id")));
        // 视频时间段 AI 知识点（按播放位置匹配字幕分片，缓存优先）
        get("/api/v1/ai/videos/{id}/knowledge", ctx ->
                AiService.videoKnowledge(ctx.userId(), ctx.pathLong("id"),
                        (int) ctx.longParam("position", 0)));
        // 错题 AI 错因分析（缓存优先）
        get("/api/v1/ai/wrong-questions/{id}/analysis", ctx ->
                AiService.wrongQuestionAnalysis(ctx.userId(), ctx.pathLong("id")));

        // ---------------- 个人中心 ----------------
        get("/api/v1/profile", ctx -> LearnerService.profile(ctx.auth.user()));
        put("/api/v1/profile", ctx -> LearnerService.updateProfile(ctx.auth.user(),
                ctx.body(PortalDtos.UpdateProfileRequest.class)));
        get("/api/v1/profile/interests", ctx ->
                new CourseDtos.CategoryListDto(LearnerService.interests(ctx.userId())));
        put("/api/v1/profile/interests", ctx -> {
            PortalDtos.UpdateInterestsRequest body = ctx.body(
                    PortalDtos.UpdateInterestsRequest.class);
            return new CourseDtos.CategoryListDto(
                    LearnerService.updateInterests(ctx.userId(), body.categoryIds()));
        });
        get("/api/v1/assets/favorites", ctx ->
                new PortalDtos.FavoriteListDto(LearnerService.favorites(ctx.userId())));
        post("/api/v1/assets/favorites", ctx -> LearnerService.addFavorite(ctx.userId(),
                ctx.body(PortalDtos.AddFavoriteRequest.class)));
        delete("/api/v1/assets/favorites/{id}", ctx ->
                LearnerService.deleteFavorite(ctx.userId(), ctx.pathLong("id")));
        get("/api/v1/assets/notes", ctx ->
                new PortalDtos.NoteListDto(LearnerService.notes(ctx.userId())));
        post("/api/v1/assets/notes", ctx -> LearnerService.saveNote(ctx.userId(), null,
                ctx.body(PortalDtos.SaveNoteRequest.class)));
        put("/api/v1/assets/notes/{id}", ctx -> LearnerService.saveNote(ctx.userId(),
                ctx.pathLong("id"), ctx.body(PortalDtos.SaveNoteRequest.class)));
        delete("/api/v1/assets/notes/{id}", ctx ->
                LearnerService.deleteNote(ctx.userId(), ctx.pathLong("id")));
        get("/api/v1/assets/posts", ctx ->
                new PortalDtos.PostListDto(LearnerService.posts(ctx.userId())));
        get("/api/v1/assets/posts/{id}", ctx ->
                LearnerService.findPost(ctx.userId(), ctx.pathLong("id")));
        get("/api/v1/assets/learning-records", ctx ->
                new PortalDtos.LearningRecordListDto(
                        LearnerService.learningRecords(ctx.userId())));

        // ---------------- 学情 ----------------
        get("/api/v1/analytics/overview", ctx ->
                LearnerService.overview(ctx.userId(), ctx.param("period")));
        get("/api/v1/analytics/footprint", ctx ->
                LearnerService.footprint(ctx.userId(), ctx.optionalLongParam("course_id")));
        get("/api/v1/analytics/courses/{id}", ctx ->
                LearnerService.courseAnalytics(ctx.userId(), ctx.pathLong("id"),
                        ctx.param("period")));

        // ---------------- 订单 / 种草笔记 / 推荐流 ----------------
        post("/api/v1/orders/pay", ctx ->
                CommerceService.payOrder(ctx.userId(),
                        ctx.body(CommerceDtos.PayOrderRequest.class).orderNo()));
        get("/api/v1/orders", ctx ->
                CommerceService.listOrders(ctx.userId()));
        post("/api/v1/notes", ctx ->
                CommerceService.publishNote(ctx.userId(),
                        ctx.body(CommerceDtos.NotePublishRequest.class)));
        get("/api/v1/notes", ctx ->
                CommerceService.listNotes(ctx.userId(), (int) ctx.longParam("limit", 20)));
        get("/api/v1/notes/{id}", ctx ->
                CommerceService.noteDetail(ctx.userId(), ctx.pathLong("id")));
        post("/api/v1/notes/{id}/like", ctx ->
                CommerceService.likeNote(ctx.userId(), ctx.pathLong("id"), true));
        delete("/api/v1/notes/{id}/like", ctx ->
                CommerceService.likeNote(ctx.userId(), ctx.pathLong("id"), false));
        post("/api/v1/notes/{id}/comments", ctx ->
                CommerceService.commentNote(ctx.userId(), ctx.pathLong("id"),
                        ctx.body(CommerceDtos.NoteCommentRequest.class)));
        get("/api/v1/feed/recommend", ctx ->
                CommerceService.recommendFeed(ctx.userId()));

        // ---------------- 教师端最小能力 ----------------
        get("/api/v1/teacher/courses", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.TeacherCourseListDto(TeacherService.listCourses(ctx.userId()));
        });
        get("/api/v1/teacher/courses/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.getCourseDetail(ctx.userId(), ctx.pathLong("id"));
        });
        post("/api/v1/teacher/courses", ctx -> {
            ctx.requireTeacher();
            long id = TeacherService.createCourse(ctx.auth.user(),
                    ctx.body(TeacherDtos.CreateCourseRequest.class));
            return new TeacherDtos.IdDto(id);
        });
        put("/api/v1/teacher/courses/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.updateCourse(ctx.pathLong("id"), ctx.userId(),
                    ctx.body(TeacherDtos.UpdateCourseRequest.class));
        });
        post("/api/v1/teacher/courses/{id}/publish", ctx -> {
            ctx.requireTeacher();
            return TeacherService.publishCourse(ctx.pathLong("id"), ctx.userId());
        });
        post("/api/v1/teacher/courses/{id}/unpublish", ctx -> {
            ctx.requireTeacher();
            return TeacherService.unpublishCourse(ctx.pathLong("id"), ctx.userId());
        });
        delete("/api/v1/teacher/courses/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.deleteCourse(ctx.userId(), ctx.pathLong("id"));
        });
        post("/api/v1/teacher/courses/{id}/cover", ctx -> {
            ctx.requireTeacher();
            return TeacherService.uploadCourseCover(ctx.userId(), ctx.pathLong("id"),
                    ctx.part("file"));
        });
        post("/api/v1/teacher/courses/{id}/chapters", ctx -> {
            ctx.requireTeacher();
            long id = TeacherService.createChapter(ctx.pathLong("id"), ctx.userId(),
                    ctx.body(TeacherDtos.CreateChapterRequest.class));
            return new TeacherDtos.IdDto(id);
        });
        put("/api/v1/teacher/chapters/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.updateChapter(ctx.pathLong("id"), ctx.userId(),
                    ctx.body(TeacherDtos.UpdateChapterRequest.class));
        });
        delete("/api/v1/teacher/chapters/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.deleteChapter(ctx.pathLong("id"), ctx.userId());
        });
        post("/api/v1/teacher/chapters/{id}/move", ctx -> {
            ctx.requireTeacher();
            return TeacherService.moveChapter(ctx.pathLong("id"), ctx.userId(),
                    ctx.body(TeacherDtos.MoveRequest.class));
        });
        post("/api/v1/teacher/chapters/{id}/lessons", ctx -> {
            ctx.requireTeacher();
            TeacherDtos.CreateLessonRequest body = ctx.body(
                    TeacherDtos.CreateLessonRequest.class);
            TeacherDtos.CreateLessonRequest withChapter = new TeacherDtos.CreateLessonRequest(
                    ctx.pathLong("id"), body.title(), body.videoUrl(), body.durationSeconds(),
                    body.description(), body.sortOrder());
            return new TeacherDtos.IdDto(TeacherService.createLesson(ctx.userId(), withChapter));
        });
        put("/api/v1/teacher/lessons/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.updateLesson(ctx.pathLong("id"), ctx.userId(),
                    ctx.body(TeacherDtos.UpdateLessonRequest.class));
        });
        delete("/api/v1/teacher/lessons/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.deleteLesson(ctx.pathLong("id"), ctx.userId());
        });
        post("/api/v1/teacher/lessons/{id}/move", ctx -> {
            ctx.requireTeacher();
            return TeacherService.moveLesson(ctx.pathLong("id"), ctx.userId(),
                    ctx.body(TeacherDtos.MoveRequest.class));
        });
        post("/api/v1/teacher/resources", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.IdDto(TeacherService.createResource(ctx.userId(),
                    ctx.body(TeacherDtos.CreateResourceRequest.class)));
        });
        post("/api/v1/teacher/resources/upload", ctx -> {
            ctx.requireTeacher();
            Long courseId = ctx.optionalLongParameter("course_id");
            if (courseId == null) {
                throw ApiException.validation("缺少 course_id");
            }
            Long lessonId = ctx.optionalLongParameter("lesson_id");
            String title = ctx.param("title");
            String required = ctx.param("required");
            boolean isRequired = "true".equalsIgnoreCase(required) || "1".equals(required);
            return new TeacherDtos.IdDto(TeacherService.uploadResource(ctx.userId(), courseId,
                    lessonId, ctx.part("file"), title, isRequired));
        });
        post("/api/v1/teacher/questions", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.IdDto(TeacherService.createQuestion(ctx.auth.user(),
                    ctx.body(TeacherDtos.CreateQuestionRequest.class)));
        });
        // ---- 视频资源：上传 / 授权链接导入 / 删除 / 查询 ----
        post("/api/v1/teacher/lessons/{id}/videos/upload", ctx -> {
            ctx.requireTeacher();
            Integer duration = ctx.optionalLongParameter("duration_seconds") == null ? null
                    : ctx.optionalLongParameter("duration_seconds").intValue();
            return VideoService.upload(ctx.userId(), ctx.pathLong("id"),
                    ctx.part("file"), duration);
        });
        post("/api/v1/teacher/lessons/{id}/videos/import", ctx -> {
            ctx.requireTeacher();
            return VideoService.importFromUrl(ctx.userId(), ctx.pathLong("id"),
                    ctx.body(CourseDtos.VideoImportRequest.class));
        });
        delete("/api/v1/teacher/videos/{id}", ctx -> {
            ctx.requireTeacher();
            return VideoService.deleteVideo(ctx.userId(), ctx.pathLong("id"));
        });
        get("/api/v1/teacher/videos/{id}", ctx -> {
            ctx.requireTeacher();
            return VideoService.videoInfo(ctx.userId(), ctx.pathLong("id"));
        });
        get("/api/v1/teacher/lessons/{id}/videos", ctx -> {
            ctx.requireTeacher();
            return new CourseDtos.VideoListDto(VideoService.listByLesson(ctx.userId(),
                    ctx.pathLong("id")));
        });
        post("/api/v1/teacher/exams", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.IdDto(TeacherService.createExam(ctx.userId(),
                    ctx.body(TeacherDtos.CreateExamRequest.class)));
        });
        post("/api/v1/teacher/exams/{id}/publish", ctx -> {
            ctx.requireTeacher();
            return TeacherService.publishExam(ctx.pathLong("id"), ctx.userId());
        });
        post("/api/v1/teacher/exams/{id}/release", ctx -> {
            ctx.requireTeacher();
            return TeacherService.releaseResult(ctx.pathLong("id"), ctx.userId());
        });
        get("/api/v1/teacher/attempts/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.attemptForGrading(ctx.pathLong("id"), ctx.userId());
        });
        post("/api/v1/teacher/attempts/{id}/grade", ctx -> {
            ctx.requireTeacher();
            return TeacherService.gradeAttempt(ctx.pathLong("id"), ctx.userId(),
                    ctx.body(ExamDtos.GradeRequest.class));
        });
        post("/api/v1/teacher/announcements", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.IdDto(TeacherService.createAnnouncement(ctx.auth.user(),
                    ctx.body(TeacherDtos.CreateAnnouncementRequest.class)));
        });
        get("/api/v1/teacher/announcements", ctx -> {
            ctx.requireTeacher();
            return TeacherService.listAnnouncements(ctx.userId());
        });
        post("/api/v1/teacher/announcements/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.updateAnnouncement(ctx.userId(), ctx.pathLong("id"),
                    ctx.body(TeacherDtos.CreateAnnouncementRequest.class));
        });
        delete("/api/v1/teacher/announcements/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.deleteAnnouncement(ctx.userId(), ctx.pathLong("id"));
        });
        // ---------------- 课堂签到 ----------------
        post("/api/v1/teacher/checkins", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.IdDto(CheckinService.create(ctx.userId(),
                    ctx.body(CheckinDtos.CreateCheckinRequest.class)));
        });
        get("/api/v1/teacher/checkins", ctx -> {
            ctx.requireTeacher();
            return CheckinService.listForTeacher(ctx.userId(),
                    ctx.optionalLongParam("course_id"));
        });
        get("/api/v1/teacher/checkins/{id}", ctx -> {
            ctx.requireTeacher();
            return CheckinService.detail(ctx.userId(), ctx.pathLong("id"));
        });
        delete("/api/v1/teacher/checkins/{id}", ctx -> {
            ctx.requireTeacher();
            return CheckinService.delete(ctx.userId(), ctx.pathLong("id"));
        });
        get("/api/v1/checkins", ctx -> CheckinService.listForStudent(ctx.userId()));
        post("/api/v1/checkins/{id}/checkin", ctx ->
                CheckinService.checkin(ctx.userId(), ctx.pathLong("id")));
        post("/api/v1/teacher/live-sessions", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.IdDto(TeacherService.createLive(ctx.auth.user(),
                    ctx.body(TeacherDtos.CreateLiveRequest.class)));
        });
        post("/api/v1/teacher/live-sessions/{id}/start", ctx -> {
            ctx.requireTeacher();
            return TeacherService.startLive(ctx.pathLong("id"), ctx.userId());
        });
        post("/api/v1/teacher/live-sessions/{id}/end", ctx -> {
            ctx.requireTeacher();
            return TeacherService.endLive(ctx.pathLong("id"), ctx.userId());
        });

        // ---------------- 教师端查询管理（工作台 / 题库 / 考试 / 学情 / 讨论 / 直播列表） ----------------
        get("/api/v1/teacher/dashboard", ctx -> {
            ctx.requireTeacher();
            return TeacherService.dashboard(ctx.auth.user());
        });
        get("/api/v1/teacher/questions", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.TeacherQuestionListDto(
                    TeacherService.listQuestions(ctx.userId(), ctx.optionalLongParam("course_id")));
        });
        put("/api/v1/teacher/questions/{id}", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.IdDto(TeacherService.saveQuestion(ctx.auth.user(),
                    ctx.pathLong("id"), ctx.body(TeacherDtos.CreateQuestionRequest.class)));
        });
        delete("/api/v1/teacher/questions/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.deleteQuestion(ctx.pathLong("id"), ctx.userId());
        });
        post("/api/v1/teacher/questions/{id}/enabled", ctx -> {
            ctx.requireTeacher();
            boolean enabled = !"false".equalsIgnoreCase(ctx.param("enabled"));
            return TeacherService.setQuestionEnabled(ctx.pathLong("id"), ctx.userId(), enabled);
        });
        get("/api/v1/teacher/exams", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.TeacherExamListDto(TeacherService.listExams(ctx.userId()));
        });
        get("/api/v1/teacher/exams/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.getExam(ctx.userId(), ctx.pathLong("id"));
        });
        post("/api/v1/teacher/exams/{id}/unpublish", ctx -> {
            ctx.requireTeacher();
            return TeacherService.unpublishExam(ctx.pathLong("id"), ctx.userId());
        });
        get("/api/v1/teacher/students", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.TeacherStudentListDto(TeacherService.listStudents(ctx.userId(),
                    ctx.optionalLongParam("course_id")));
        });
        get("/api/v1/teacher/discussions", ctx -> {
            ctx.requireTeacher();
            return new TeacherDtos.TeacherDiscussionListDto(TeacherService.listDiscussions(
                    ctx.userId(), ctx.optionalLongParam("course_id")));
        });
        get("/api/v1/teacher/live-sessions", ctx -> {
            ctx.requireTeacher();
            return new PortalDtos.LiveSessionListDto(TeacherService.lives(ctx.userId()));
        });
        delete("/api/v1/teacher/resources/{id}", ctx -> {
            ctx.requireTeacher();
            return TeacherService.deleteResource(ctx.pathLong("id"), ctx.userId());
        });
    }

    private static long requiredCourseId(Ctx ctx) {
        Long courseId = ctx.optionalLongParam("course_id");
        if (courseId == null) {
            throw ApiException.validation("缺少 course_id 参数");
        }
        return courseId;
    }

    private static void get(String pattern, Handler handler) {
        add("GET", pattern, handler);
    }

    private static void post(String pattern, Handler handler) {
        add("POST", pattern, handler);
    }

    private static void put(String pattern, Handler handler) {
        add("PUT", pattern, handler);
    }

    private static void delete(String pattern, Handler handler) {
        add("DELETE", pattern, handler);
    }

    private static void add(String method, String pattern, Handler handler) {
        ROUTES.add(new Route(method, pattern.split("/"), handler));
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        CurrentAuth auth = (CurrentAuth) request.getAttribute(CurrentAuth.ATTRIBUTE);
        if (auth == null) {
            throw ApiException.invalidToken();
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        String[] segments = path.split("/");
        String method = request.getMethod();

        for (Route route : ROUTES) {
            if (!route.method.equalsIgnoreCase(method)) {
                continue;
            }
            Map<String, String> vars = match(route.pattern, segments);
            if (vars == null) {
                continue;
            }
            Object result;
            try {
                result = route.handler.handle(new Ctx(request, vars, auth));
            } catch (ApiException e) {
                throw e;
            } catch (Exception e) {
                throw ApiException.internal();
            }
            if (result != null) {
                writeJson(response, 200, result);
            } else {
                response.setStatus(200);
            }
            return;
        }
        throw ApiException.notFound();
    }

    private static Map<String, String> match(String[] pattern, String[] segments) {
        if (pattern.length != segments.length) {
            return null;
        }
        Map<String, String> vars = new LinkedHashMap<>();
        for (int i = 0; i < pattern.length; i++) {
            String expected = pattern[i];
            String actual = segments[i];
            if (expected.startsWith("{") && expected.endsWith("}")) {
                if (actual == null || actual.isBlank()) {
                    return null;
                }
                vars.put(expected.substring(1, expected.length() - 1), actual);
            } else if (!expected.equals(actual)) {
                return null;
            }
        }
        return vars;
    }
}
