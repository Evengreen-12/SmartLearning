package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.DiscussionDao;
import com.zhixing.smartlearning.dao.ExamDao;
import com.zhixing.smartlearning.dao.PortalDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.dto.business.ExamDtos;
import com.zhixing.smartlearning.dto.business.PortalDtos;
import com.zhixing.smartlearning.dto.business.TeacherDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.model.User;
import com.zhixing.smartlearning.util.TimeUtil;

import javax.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 教师端最小业务能力：课程/章节/课时/资料/题库/考试/批阅/公告/直播。
 * 所有写操作都校验教师是否为该课程负责人。
 */
public final class TeacherService {

    private TeacherService() {
    }

    public static long createCourse(User teacher, TeacherDtos.CreateCourseRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw ApiException.validation("课程标题不能为空");
        }
        if (request.summary() == null || request.summary().isBlank()) {
            throw ApiException.validation("课程简介不能为空");
        }
        return Tx.inTransaction(connection -> CourseDao.insertCourse(connection, teacher.id(),
                request.title().trim(), request.summary().trim(), request.coverUrl(),
                request.categoryId(), request.objectives(), request.targetAudience(),
                request.difficulty()));
    }

    public static CourseDtos.MessageDto publishCourse(long courseId, long teacherId) {
        return Tx.inTransaction(connection -> {
            CourseDao.publishCourse(connection, courseId, teacherId);
            return new CourseDtos.MessageDto("课程已发布");
        });
    }

    public static CourseDtos.MessageDto unpublishCourse(long courseId, long teacherId) {
        return Tx.inTransaction(connection -> {
            CourseDao.unpublishCourse(connection, courseId, teacherId);
            return new CourseDtos.MessageDto("课程已下架");
        });
    }

    public static List<TeacherDtos.TeacherCourseDto> listCourses(long teacherId) {
        return Tx.query(connection -> {
            List<TeacherDtos.TeacherCourseDto> result = new ArrayList<>();
            for (CourseDao.TeacherCourseRow row : CourseDao.listCoursesByTeacher(connection,
                    teacherId)) {
                CourseDao.CourseRow course = row.course();
                result.add(new TeacherDtos.TeacherCourseDto(
                        course.id(),
                        course.title(),
                        course.summary(),
                        course.categoryName() == null ? "" : course.categoryName(),
                        course.categoryId(),
                        course.difficulty() == null ? "" : course.difficulty(),
                        course.status(),
                        row.studentCount(),
                        TimeUtil.toDateText(course.updatedAt())));
            }
            return result;
        });
    }

    private static final Set<String> RESOURCE_FILE_TYPES =
            Set.of("PDF", "DOC", "DOCX", "PPT", "PPTX", "MP4", "ZIP", "TXT", "PNG", "JPG");

    /** 上传课程资料（真实文件落盘），返回资料 ID；file_url 记录为下载接口地址。 */
    public static long uploadResource(long teacherId, long courseId, Long lessonId,
                                      Part filePart, String title, Boolean required) {
        if (filePart == null || filePart.getSize() <= 0) {
            throw ApiException.validation("请选择要上传的资料文件");
        }
        AppConfig config = AppConfig.get();
        long maxBytes = config.resourceMaxSizeMb() * 1024L * 1024L;
        if (filePart.getSize() > maxBytes) {
            throw ApiException.validation("文件大小超出上限（" + config.resourceMaxSizeMb() + " MB）");
        }
        String originalName = resolveUploadName(filePart);
        String extension = extensionOf(originalName);
        if (!RESOURCE_FILE_TYPES.contains(extension)) {
            throw ApiException.validation("不支持的文件类型：" + (extension.isEmpty() ? "未知" : extension));
        }
        String displayTitle = title == null || title.isBlank() ? originalName : title.trim();
        boolean isRequired = Boolean.TRUE.equals(required);
        long resourceId = Tx.inTransaction(connection -> {
            CourseDao.requireCourseOwner(connection, courseId, teacherId);
            if (lessonId != null && !CourseDao.isLessonInCourse(connection, lessonId, courseId)) {
                throw ApiException.validation("课时不属于该课程");
            }
            return CourseDao.insertResource(connection, courseId, lessonId, displayTitle,
                    "pending", extension, filePart.getSize(), isRequired);
        });
        Path storageDir = config.resourceStorageDir();
        Path target = storageDir.resolve(resourceId + "." + extension.toLowerCase(Locale.ROOT));
        try {
            Files.createDirectories(storageDir);
            try (InputStream in = filePart.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            String downloadUrl = "/api/v1/resources/" + resourceId + "/download";
            Tx.inTransaction(connection -> {
                CourseDao.updateResourceFileUrl(connection, resourceId, downloadUrl);
                return null;
            });
            return resourceId;
        } catch (IOException e) {
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // 清理失败不覆盖原始错误
            }
            Tx.inTransaction(connection -> {
                connection.createStatement().executeUpdate(
                        "DELETE FROM course_resources WHERE id = " + resourceId);
                return null;
            });
            throw ApiException.internal();
        }
    }

    private static String resolveUploadName(Part filePart) {
        String name = filePart.getSubmittedFileName();
        if (name == null || name.isBlank()) {
            return "资料文件";
        }
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        name = slash >= 0 ? name.substring(slash + 1) : name;
        return name.trim().isEmpty() ? "资料文件" : name.trim();
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).trim().toUpperCase(Locale.ROOT);
    }

    public static CourseDtos.MessageDto updateCourse(long courseId, long teacherId,
                                                     TeacherDtos.UpdateCourseRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw ApiException.validation("课程标题不能为空");
        }
        if (request.summary() == null || request.summary().isBlank()) {
            throw ApiException.validation("课程简介不能为空");
        }
        return Tx.inTransaction(connection -> {
            CourseDao.updateCourse(connection, courseId, teacherId, request.title().trim(),
                    request.summary().trim(), request.categoryId(), request.difficulty());
            return new CourseDtos.MessageDto("课程已更新");
        });
    }

    public static TeacherDtos.TeacherCourseDetailDto getCourseDetail(long teacherId,
                                                                     long courseId) {
        return Tx.query(connection -> {
            CourseDao.requireCourseOwner(connection, courseId, teacherId);
            CourseDao.CourseRow course = CourseDao.findCourseAnyStatus(connection, courseId);
            if (course == null) {
                throw ApiException.notFound();
            }
            Map<Long, List<TeacherDtos.TeacherMaterialDto>> materialsByLesson = new LinkedHashMap<>();
            for (CourseDao.TeacherResourceRow resource : CourseDao.listTeacherResources(connection,
                    courseId)) {
                if (resource.lessonId() == null) {
                    continue;
                }
                materialsByLesson
                        .computeIfAbsent(resource.lessonId(), key -> new ArrayList<>())
                        .add(new TeacherDtos.TeacherMaterialDto(resource.id(), resource.title(),
                                resource.fileType(), resource.sizeBytes(), resource.fileUrl()));
            }
            Map<Long, List<TeacherDtos.TeacherLessonDto>> lessonsByChapter = new LinkedHashMap<>();
            for (CourseDao.TeacherLessonRow lesson : CourseDao.listTeacherLessons(connection,
                    courseId)) {
                lessonsByChapter
                        .computeIfAbsent(lesson.chapterId(), key -> new ArrayList<>())
                        .add(new TeacherDtos.TeacherLessonDto(lesson.id(), lesson.title(),
                                Math.round(lesson.durationSeconds() / 60f),
                                lesson.description() == null ? "" : lesson.description(),
                                materialsByLesson.getOrDefault(lesson.id(), List.of())));
            }
            List<TeacherDtos.TeacherChapterDto> chapters = new ArrayList<>();
            for (CourseDao.TeacherChapterRow chapter : CourseDao.listTeacherChapters(connection,
                    courseId)) {
                chapters.add(new TeacherDtos.TeacherChapterDto(chapter.id(), chapter.title(),
                        lessonsByChapter.getOrDefault(chapter.id(), List.of())));
            }
            return new TeacherDtos.TeacherCourseDetailDto(
                    course.id(),
                    course.title(),
                    course.summary(),
                    course.categoryName() == null ? "" : course.categoryName(),
                    course.categoryId(),
                    course.difficulty() == null ? "" : course.difficulty(),
                    course.status(),
                    CourseDao.countCourseEnrollments(connection, courseId),
                    TimeUtil.toDateText(course.updatedAt()),
                    chapters);
        });
    }

    public static CourseDtos.MessageDto updateChapter(long chapterId, long teacherId,
                                                      TeacherDtos.UpdateChapterRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw ApiException.validation("章节标题不能为空");
        }
        return Tx.inTransaction(connection -> {
            CourseDao.ChapterRow chapter = CourseDao.findChapter(connection, chapterId);
            if (chapter == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, chapter.courseId(), teacherId);
            CourseDao.updateChapterTitle(connection, chapterId, request.title().trim());
            return new CourseDtos.MessageDto("章节已更新");
        });
    }

    public static CourseDtos.MessageDto deleteChapter(long chapterId, long teacherId) {
        return Tx.inTransaction(connection -> {
            CourseDao.ChapterRow chapter = CourseDao.findChapter(connection, chapterId);
            if (chapter == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, chapter.courseId(), teacherId);
            CourseDao.deleteChapter(connection, chapterId);
            return new CourseDtos.MessageDto("章节已删除");
        });
    }

    public static CourseDtos.MessageDto moveChapter(long chapterId, long teacherId,
                                                    TeacherDtos.MoveRequest request) {
        String direction = request == null ? null : request.direction();
        return Tx.inTransaction(connection -> {
            CourseDao.ChapterRow chapter = CourseDao.findChapter(connection, chapterId);
            if (chapter == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, chapter.courseId(), teacherId);
            CourseDao.moveChapter(connection, chapter.courseId(), chapterId, direction);
            return new CourseDtos.MessageDto("章节已移动");
        });
    }

    public static CourseDtos.MessageDto updateLesson(long lessonId, long teacherId,
                                                     TeacherDtos.UpdateLessonRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw ApiException.validation("课时名称不能为空");
        }
        if (request.durationSeconds() != null && request.durationSeconds() < 0) {
            throw ApiException.validation("课时时长不合法");
        }
        return Tx.inTransaction(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            if (lesson == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, lesson.courseId(), teacherId);
            int duration = request.durationSeconds() == null ? lesson.durationSeconds()
                    : request.durationSeconds();
            String description = request.description() == null ? lesson.description()
                    : request.description();
            CourseDao.updateLesson(connection, lessonId, request.title().trim(), duration,
                    description);
            return new CourseDtos.MessageDto("课时已更新");
        });
    }

    public static CourseDtos.MessageDto deleteLesson(long lessonId, long teacherId) {
        return Tx.inTransaction(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            if (lesson == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, lesson.courseId(), teacherId);
            CourseDao.deleteLesson(connection, lessonId);
            return new CourseDtos.MessageDto("课时已删除");
        });
    }

    public static CourseDtos.MessageDto moveLesson(long lessonId, long teacherId,
                                                   TeacherDtos.MoveRequest request) {
        String direction = request == null ? null : request.direction();
        return Tx.inTransaction(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            if (lesson == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, lesson.courseId(), teacherId);
            CourseDao.moveLesson(connection, lesson.chapterId(), lessonId, direction);
            return new CourseDtos.MessageDto("课时已移动");
        });
    }

    public static long createChapter(long courseId, long teacherId,
                                     TeacherDtos.CreateChapterRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()) {
            throw ApiException.validation("章节标题不能为空");
        }
        int order = request.sortOrder() == null ? nextChapterOrder(courseId) : request.sortOrder();
        return Tx.inTransaction(connection -> CourseDao.insertChapter(connection, courseId,
                teacherId, request.title().trim(), order));
    }

    public static long createLesson(long teacherId, TeacherDtos.CreateLessonRequest request) {
        if (request == null || request.chapterId() == null || request.title() == null
                || request.title().isBlank()) {
            throw ApiException.validation("课时参数不完整");
        }
        return Tx.inTransaction(connection -> {
            long courseId = requireChapterCourse(connection, request.chapterId());
            CourseDao.requireCourseOwner(connection, courseId, teacherId);
            int order = request.sortOrder() == null ? nextLessonOrder(request.chapterId()) : request.sortOrder();
            return CourseDao.insertLesson(connection, request.chapterId(), request.title().trim(),
                    request.videoUrl(), request.durationSeconds() == null ? 0
                            : request.durationSeconds(),
                    request.description(), order);
        });
    }

    public static long createResource(long teacherId, TeacherDtos.CreateResourceRequest request) {
        if (request == null || request.courseId() == null || request.title() == null
                || request.fileUrl() == null) {
            throw ApiException.validation("资料参数不完整");
        }
        return Tx.inTransaction(connection -> {
            CourseDao.requireCourseOwner(connection, request.courseId(), teacherId);
            if (request.lessonId() != null && !CourseDao.isLessonInCourse(connection,
                    request.lessonId(), request.courseId())) {
                throw ApiException.validation("课时不属于该课程");
            }
            return CourseDao.insertResource(connection, request.courseId(), request.lessonId(),
                    request.title().trim(), request.fileUrl().trim(),
                    request.fileType() == null ? "pdf" : request.fileType(),
                    request.sizeBytes() == null ? 0 : request.sizeBytes(),
                    Boolean.TRUE.equals(request.required()));
        });
    }

    public static long createQuestion(User teacher, TeacherDtos.CreateQuestionRequest request) {
        if (request == null || request.courseId() == null || request.questionType() == null
                || request.stem() == null || request.stem().isBlank()) {
            throw ApiException.validation("题目参数不完整");
        }
        if (!List.of("single", "multiple", "judge", "blank", "short")
                .contains(request.questionType())) {
            throw ApiException.validation("题型不合法");
        }
        List<ExamDao.OptionRow> options = new ArrayList<>();
        if (request.options() != null) {
            for (TeacherDtos.QuestionOptionRequest option : request.options()) {
                if (option == null || option.key() == null || option.content() == null) {
                    continue;
                }
                options.add(new ExamDao.OptionRow(option.key().trim().toUpperCase(),
                        option.content().trim(), Boolean.TRUE.equals(option.correct())));
            }
        }
        if (List.of("single", "multiple", "judge").contains(request.questionType())
                && options.size() < 2) {
            throw ApiException.validation("选择题至少需要两个选项");
        }
        return Tx.inTransaction(connection -> ExamDao.insertQuestion(connection, request.courseId(),
                teacher.id(), request.questionType(), request.stem().trim(), request.analysis(),
                request.knowledgeTag(), request.score() == null ? 5 : request.score(), options));
    }

    public static long createExam(long teacherId, TeacherDtos.CreateExamRequest request) {
        if (request == null || request.courseId() == null || request.title() == null
                || request.title().isBlank()) {
            throw ApiException.validation("考试参数不完整");
        }
        String type = "practice".equalsIgnoreCase(request.examType()) ? "practice" : "formal";
        return Tx.inTransaction(connection -> {
            long examId = ExamDao.insertExam(connection, request.courseId(), teacherId,
                    request.title().trim(), request.description(), type,
                    request.durationMinutes() == null ? 30 : request.durationMinutes(),
                    request.totalScore() == null ? 100 : request.totalScore(),
                    request.passScore() == null ? 60 : request.passScore(),
                    request.maxAttempts() == null ? 1 : request.maxAttempts());
            if (request.questions() != null) {
                int index = 1;
                for (TeacherDtos.ExamQuestionRequest item : request.questions()) {
                    if (item == null || item.questionId() == null) {
                        continue;
                    }
                    int score = item.score() == null ? 5 : item.score();
                    int order = item.sortOrder() == null ? index : item.sortOrder();
                    ExamDao.addExamQuestion(connection, examId, item.questionId(), score, order);
                    index++;
                }
            }
            return examId;
        });
    }

    public static CourseDtos.MessageDto publishExam(long examId, long teacherId) {
        return Tx.inTransaction(connection -> {
            ExamDao.publishExam(connection, examId, teacherId);
            return new CourseDtos.MessageDto("考试已发布");
        });
    }

    public static ExamDtos.AttemptResultDto attemptForGrading(long attemptId, long teacherId) {
        return Tx.query(connection -> {
            ExamDao.AttemptRow attempt = ExamDao.findAttempt(connection, attemptId);
            if (attempt == null) {
                throw ApiException.attemptNotFound();
            }
            ExamDao.ExamRow exam = ExamDao.findExam(connection, attempt.examId());
            if (exam == null) {
                throw ApiException.examNotFound();
            }
            CourseDao.requireCourseOwner(connection, exam.courseId(), teacherId);
            Map<Long, ExamDao.AnswerRow> answers = new LinkedHashMap<>();
            for (ExamDao.AnswerRow row : ExamDao.loadAnswers(connection, attemptId)) {
                answers.put(row.questionId(), row);
            }
            List<ExamDtos.ResultQuestionDto> questions = new ArrayList<>();
            for (ExamDao.QuestionRow question : ExamDao.loadQuestions(connection, exam.id())) {
                ExamDao.AnswerRow row = answers.get(question.id());
                questions.add(new ExamDtos.ResultQuestionDto(question.id(), question.type(),
                        question.stem(), question.score(), row == null ? null : row.answerText(),
                        ExamDao.correctAnswerText(connection, question.id()), row == null ? null
                        : row.correct(), question.analysis(), row == null ? null : row.score(),
                        row != null && row.graded()));
            }
            // 监考风控记录：切后台 / 多窗口 / 分屏时间线，供教师批阅时参考
            List<ExamDtos.RiskEventDto> riskEvents = new ArrayList<>();
            for (ExamDao.RiskEventRow risk : ExamDao.loadRiskEvents(connection, attemptId)) {
                riskEvents.add(new ExamDtos.RiskEventDto(risk.eventType(),
                        risk.occurredAt() == null ? null : TimeUtil.toIso(risk.occurredAt()),
                        risk.detail()));
            }
            return new ExamDtos.AttemptResultDto(attemptId, exam.title(), exam.courseTitle(),
                    exam.totalScore(), exam.passScore(), attempt.totalScore(),
                    attempt.objectiveScore(), attempt.subjectiveScore(), attempt.graded(),
                    TimeUtil.toIso(attempt.submittedAt()), true, questions, riskEvents);
        });
    }

    public static CourseDtos.MessageDto gradeAttempt(long attemptId, long teacherId,
                                                     ExamDtos.GradeRequest request) {
        return Tx.inTransaction(connection -> {
            ExamDao.AttemptRow attempt = ExamDao.findAttempt(connection, attemptId);
            if (attempt == null) {
                throw ApiException.attemptNotFound();
            }
            ExamDao.ExamRow exam = ExamDao.findExam(connection, attempt.examId());
            if (exam == null) {
                throw ApiException.examNotFound();
            }
            CourseDao.requireCourseOwner(connection, exam.courseId(), teacherId);
            ExamService.gradeAttempt(connection, attemptId,
                    request == null ? List.of() : request.answers());
            if (request != null && Boolean.TRUE.equals(request.releaseResult())) {
                ExamDao.releaseResult(connection, exam.id(), teacherId);
            }
            return new CourseDtos.MessageDto("批阅已保存");
        });
    }

    public static CourseDtos.MessageDto releaseResult(long examId, long teacherId) {
        return Tx.inTransaction(connection -> {
            ExamDao.releaseResult(connection, examId, teacherId);
            return new CourseDtos.MessageDto("成绩已发布");
        });
    }

    public static long createAnnouncement(User teacher,
                                          TeacherDtos.CreateAnnouncementRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()
                || request.content() == null || request.content().isBlank()) {
            throw ApiException.validation("公告标题与内容不能为空");
        }
        return Tx.inTransaction(connection -> {
            if (request.courseId() != null) {
                CourseDao.requireCourseOwner(connection, request.courseId(), teacher.id());
            }
            return DiscussionDao.createAnnouncement(connection, request.courseId(), teacher.id(),
                    request.title().trim(), request.content().trim());
        });
    }

    public static long createLive(User teacher, TeacherDtos.CreateLiveRequest request) {
        if (request == null || request.courseId() == null || request.title() == null
                || request.title().isBlank() || request.scheduledStart() == null) {
            throw ApiException.validation("直播参数不完整");
        }
        LocalDateTime start;
        try {
            start = OffsetDateTime.parse(request.scheduledStart()).toLocalDateTime();
        } catch (RuntimeException e) {
            throw ApiException.validation("直播开始时间格式不正确，应为 ISO-8601");
        }
        return Tx.inTransaction(connection -> PortalDao.createLiveSession(connection,
                request.courseId(), teacher.id(), request.title().trim(), request.description(),
                request.streamUrl(), start));
    }

    public static CourseDtos.MessageDto startLive(long liveId, long teacherId) {
        return Tx.inTransaction(connection -> {
            PortalDao.changeLiveStatus(connection, liveId, teacherId, "live");
            return new CourseDtos.MessageDto("直播已开始");
        });
    }

    public static CourseDtos.MessageDto endLive(long liveId, long teacherId) {
        return Tx.inTransaction(connection -> {
            PortalDao.changeLiveStatus(connection, liveId, teacherId, "ended");
            return new CourseDtos.MessageDto("直播已结束");
        });
    }

    @SuppressWarnings("unused")
    public static List<PortalDtos.LiveSessionDto> lives(long teacherId) {
        return Tx.query(connection -> {
            String sql = "SELECT ls.id, ls.course_id, c.title AS course_title, ls.teacher_id, "
                    + "u.display_name AS teacher_name, ls.title, ls.description, ls.stream_url, "
                    + "ls.status, ls.scheduled_start FROM live_sessions ls "
                    + "JOIN courses c ON c.id = ls.course_id JOIN users u ON u.id = ls.teacher_id "
                    + "WHERE ls.teacher_id = ? ORDER BY ls.scheduled_start DESC";
            List<PortalDtos.LiveSessionDto> result = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, teacherId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new PortalDtos.LiveSessionDto(rs.getLong("id"),
                                rs.getLong("course_id"), rs.getString("title"),
                                rs.getString("course_title"), rs.getString("teacher_name"),
                                TimeUtil.toScheduleText((LocalDateTime) rs.getObject(
                                        "scheduled_start", LocalDateTime.class)),
                                rs.getString("status"), rs.getString("stream_url"),
                                TimeUtil.toIso(rs.getObject("scheduled_start",
                                        LocalDateTime.class))));
                    }
                }
            }
            return result;
        });
    }

    private static long requireChapterCourse(java.sql.Connection connection, long chapterId)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT course_id FROM course_chapters WHERE id = ?")) {
            ps.setLong(1, chapterId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw ApiException.notFound();
                }
                return rs.getLong(1);
            }
        }
    }

    private static int nextChapterOrder(long courseId) {
        return Tx.query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COALESCE(MAX(sort_order), 0) + 1 FROM course_chapters WHERE course_id = ?")) {
                ps.setLong(1, courseId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }

    private static int nextLessonOrder(long chapterId) {
        return Tx.query(connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT COALESCE(MAX(sort_order), 0) + 1 FROM course_lessons WHERE chapter_id = ?")) {
                ps.setLong(1, chapterId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }
}
