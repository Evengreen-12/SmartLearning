package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.DiscussionDao;
import com.zhixing.smartlearning.dao.ExamDao;
import com.zhixing.smartlearning.dao.PortalDao;
import com.zhixing.smartlearning.dao.TeacherInsightDao;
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
        if (request.categoryId() != null) {
            Tx.inTransaction(connection -> {
                if (!CourseDao.categoryExists(connection, request.categoryId())) {
                    throw ApiException.validation("课程分类不存在，请重新选择分类");
                }
                return null;
            });
        }
        return Tx.inTransaction(connection -> {
            if (CourseDao.titleTakenByTeacher(connection, teacher.id(), request.title().trim(), null)) {
                throw ApiException.validation("你已经创建过同名课程「" + request.title().trim()
                        + "」，请换一个标题");
            }
            return CourseDao.insertCourse(connection, teacher.id(),
                    request.title().trim(), request.summary().trim(), request.coverUrl(),
                    request.categoryId(), request.objectives(), request.targetAudience(),
                    request.difficulty());
        });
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

    /** 课程封面：仅支持图片，落盘到持久化封面目录，并把访问地址写回 courses.cover_img。 */
    public static CourseDtos.MessageDto uploadCourseCover(long teacherId, long courseId, Part part) {
        if (part == null || part.getSize() <= 0) {
            throw ApiException.validation("请选择封面图片");
        }
        long maxBytes = 5L * 1024 * 1024;
        if (part.getSize() > maxBytes) {
            throw ApiException.validation("封面图片不能超过 5 MB");
        }
        String originalName = resolveUploadName(part);
        String extension = extensionOf(originalName);
        if (!Set.of("JPG", "JPEG", "PNG", "WEBP").contains(extension)) {
            throw ApiException.validation("封面仅支持 JPG / PNG / WEBP 图片");
        }
        Tx.inTransaction(connection -> {
            CourseDao.requireCourseOwner(connection, courseId, teacherId);
            return null;
        });
        Path dir = AppConfig.get().coverStorageDir();
        Path target = dir.resolve("course_" + courseId + "." + extension.toLowerCase(Locale.ROOT));
        try {
            Files.createDirectories(dir);
            try (InputStream in = part.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw ApiException.internal();
        }
        // 版本参数用于绕过客户端图片缓存，课程详情/广场会重新拉取
        String url = "/api/v1/covers/" + courseId + "?v=" + System.currentTimeMillis();
        Tx.inTransaction(connection -> {
            CourseDao.updateCover(connection, courseId, teacherId, url);
            return null;
        });
        return new CourseDtos.MessageDto(url);
    }

    /**
     * 删除课程。
     *
     * <p>数据保护策略：课程一旦有学生选课或学习记录，拒绝物理删除（提示改用「下架」），
     * 避免外键级联把真实学习数据一并清掉；无任何学生数据时才删除课程及其磁盘文件。</p>
     */
    public static CourseDtos.MessageDto deleteCourse(long teacherId, long courseId) {
        List<String> videoPaths = new ArrayList<>();
        List<String[]> resourceFiles = new ArrayList<>();
        Tx.inTransaction(connection -> {
            CourseDao.requireCourseOwner(connection, courseId, teacherId);
            int enrollments = CourseDao.countEnrollments(connection, courseId);
            int progress = CourseDao.countLearningProgress(connection, courseId);
            if (enrollments > 0 || progress > 0) {
                throw ApiException.validation(
                        "该课程已有 " + enrollments + " 名学生选课、" + progress
                                + " 条学习记录，不能删除。请改用「下架」，以保留学生历史学习数据。");
            }
            videoPaths.addAll(CourseDao.listVideoStoragePaths(connection, courseId));
            resourceFiles.addAll(CourseDao.listResourceFiles(connection, courseId));
            if (!CourseDao.deleteCourse(connection, courseId, teacherId)) {
                throw ApiException.notCourseOwner();
            }
            return null;
        });
        // 数据库事务提交后再清理磁盘文件，避免"删了文件但事务回滚"
        for (String path : videoPaths) {
            try {
                Files.deleteIfExists(Path.of(path));
            } catch (IOException | RuntimeException ignored) {
                // 文件残留不影响业务正确性，交由后续清理
            }
        }
        Path resourceDir = AppConfig.get().resourceStorageDir();
        for (String[] file : resourceFiles) {
            String ext = file[1] == null ? "" : file[1].toLowerCase(Locale.ROOT);
            if (ext.isEmpty()) {
                continue;
            }
            try {
                Files.deleteIfExists(resourceDir.resolve(file[0] + "." + ext));
            } catch (IOException | RuntimeException ignored) {
                // 同上
            }
        }
        try {
            Path coverDir = AppConfig.get().coverStorageDir();
            for (String ext : List.of("jpg", "jpeg", "png", "webp")) {
                Files.deleteIfExists(coverDir.resolve("course_" + courseId + "." + ext));
            }
        } catch (IOException | RuntimeException ignored) {
            // 同上
        }
        return new CourseDtos.MessageDto("课程已删除");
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
                        TimeUtil.toDateText(course.updatedAt()),
                        course.coverImg()));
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
        if (request.categoryId() != null) {
            Tx.inTransaction(connection -> {
                if (!CourseDao.categoryExists(connection, request.categoryId())) {
                    throw ApiException.validation("课程分类不存在，请重新选择分类");
                }
                return null;
            });
        }
        return Tx.inTransaction(connection -> {
            if (CourseDao.titleTakenByTeacher(connection, teacherId, request.title().trim(), courseId)) {
                throw ApiException.validation("你已有同名课程「" + request.title().trim()
                        + "」，请换一个标题");
            }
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
                                lesson.videoUrl(),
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
                    course.coverImg(),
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
        if (!QUESTION_TYPES.contains(request.questionType())) {
            throw ApiException.validation("题型不合法");
        }
        List<TeacherInsightDao.OptionRow> rows = toOptionRows(request);
        List<ExamDao.OptionRow> options = new ArrayList<>();
        for (TeacherInsightDao.OptionRow row : rows) {
            options.add(new ExamDao.OptionRow(row.key(), row.content(), row.correct()));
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
        if (request.questions() != null) {
            java.util.Set<Long> seen = new java.util.HashSet<>();
            for (TeacherDtos.ExamQuestionRequest item : request.questions()) {
                if (item != null && item.questionId() != null && !seen.add(item.questionId())) {
                    throw ApiException.validation("同一道题目不能重复加入考试");
                }
            }
        }
        LocalDateTime startAt = parseUtc(request.startAt());
        LocalDateTime endAt = parseUtc(request.endAt());
        return Tx.inTransaction(connection -> {
            long examId = ExamDao.insertExam(connection, request.courseId(), teacherId,
                    request.title().trim(), request.description(), type,
                    request.durationMinutes() == null ? 30 : request.durationMinutes(),
                    request.totalScore() == null ? 100 : request.totalScore(),
                    request.passScore() == null ? 60 : request.passScore(),
                    request.maxAttempts() == null ? 1 : request.maxAttempts());
            if (startAt != null || endAt != null) {
                TeacherInsightDao.updateExamSchedule(connection, examId, startAt, endAt);
            }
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
            List<ExamDtos.GradeItemRequest> resolved = new ArrayList<>();
            if (request != null && request.answers() != null) {
                for (ExamDtos.GradeItemRequest item : request.answers()) {
                    if (item == null || item.score() == null) {
                        continue;
                    }
                    Long answerId = item.answerId();
                    if (answerId == null && item.questionId() != null) {
                        answerId = findAnswerId(connection, attemptId, item.questionId());
                    }
                    if (answerId != null) {
                        resolved.add(new ExamDtos.GradeItemRequest(answerId, item.questionId(),
                                item.score()));
                    }
                }
            }
            ExamService.gradeAttempt(connection, attemptId, resolved);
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

    /** 教师端公告列表：只返回本人发布的公告，含所属课程名称。 */
    public static TeacherDtos.TeacherAnnouncementListDto listAnnouncements(long teacherId) {
        return Tx.inTransaction(connection -> {
            List<TeacherDtos.TeacherAnnouncementDto> items = new ArrayList<>();
            for (DiscussionDao.AnnouncementRow row
                    : DiscussionDao.listTeacherAnnouncements(connection, teacherId)) {
                items.add(new TeacherDtos.TeacherAnnouncementDto(row.id(), row.courseId(),
                        row.courseTitle(), row.title(), row.content(),
                        TimeUtil.toDateText(row.publishedAt())));
            }
            return new TeacherDtos.TeacherAnnouncementListDto(items);
        });
    }

    /** 编辑公告：仅作者本人，课程归属需仍是本人课程。 */
    public static CourseDtos.MessageDto updateAnnouncement(long teacherId, long announcementId,
                                                           TeacherDtos.CreateAnnouncementRequest request) {
        if (request == null || request.title() == null || request.title().isBlank()
                || request.content() == null || request.content().isBlank()) {
            throw ApiException.validation("公告标题与内容不能为空");
        }
        return Tx.inTransaction(connection -> {
            Long author = DiscussionDao.findAnnouncementAuthor(connection, announcementId);
            if (author == null) {
                throw ApiException.notFound();
            }
            if (author != teacherId) {
                throw ApiException.forbidden("只能编辑自己发布的公告");
            }
            if (request.courseId() != null) {
                CourseDao.requireCourseOwner(connection, request.courseId(), teacherId);
            }
            DiscussionDao.updateAnnouncement(connection, announcementId, request.courseId(),
                    request.title().trim(), request.content().trim());
            return new CourseDtos.MessageDto("公告已更新");
        });
    }

    /** 撤回（删除）公告：仅作者本人。 */
    public static CourseDtos.MessageDto deleteAnnouncement(long teacherId, long announcementId) {
        return Tx.inTransaction(connection -> {
            Long author = DiscussionDao.findAnnouncementAuthor(connection, announcementId);
            if (author == null) {
                throw ApiException.notFound();
            }
            if (author != teacherId) {
                throw ApiException.forbidden("只能撤回自己发布的公告");
            }
            DiscussionDao.deleteAnnouncement(connection, announcementId);
            return new CourseDtos.MessageDto("公告已撤回");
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

    // ================= 教师端查询接口（工作台 / 题库 / 考试 / 学情 / 讨论） =================

    public static TeacherDtos.DashboardDto dashboard(User teacher) {
        long teacherId = teacher.id();
        return Tx.query(connection -> {
            TeacherInsightDao.DashboardCounts counts =
                    TeacherInsightDao.dashboardCounts(connection, teacherId);
            List<TeacherDtos.TeacherCourseDto> recent = new ArrayList<>();
            for (CourseDao.TeacherCourseRow row : CourseDao.listCoursesByTeacher(connection,
                    teacherId)) {
                if (recent.size() >= 3) {
                    break;
                }
                CourseDao.CourseRow course = row.course();
                recent.add(new TeacherDtos.TeacherCourseDto(course.id(), course.title(),
                        course.summary(), course.categoryName() == null ? "" : course.categoryName(),
                        course.categoryId(), course.difficulty() == null ? "" : course.difficulty(),
                        course.status(), row.studentCount(),
                        TimeUtil.toDateText(course.updatedAt()), course.coverImg()));
            }
            List<TeacherDtos.TeacherDiscussionDto> pending = new ArrayList<>();
            for (TeacherInsightDao.DiscussionRow row : TeacherInsightDao.listDiscussions(connection,
                    teacherId, null)) {
                if (pending.size() >= 5) {
                    break;
                }
                TeacherDtos.TeacherDiscussionDto dto = toDiscussionDto(connection, row);
                if ("PENDING".equals(dto.status())) {
                    pending.add(dto);
                }
            }
            List<TeacherDtos.DashboardScheduleDto> schedules = new ArrayList<>();
            for (TeacherInsightDao.DashboardSchedule row
                    : TeacherInsightDao.dashboardSchedules(connection, teacherId)) {
                schedules.add(new TeacherDtos.DashboardScheduleDto(row.kind(), row.id(),
                        row.title(), row.courseTitle(), formatScheduleTime(row.time()),
                        row.status()));
            }
            return new TeacherDtos.DashboardDto(
                    teacher.displayName() == null || teacher.displayName().isBlank()
                            ? teacher.username() : teacher.displayName(),
                    counts.courseCount(), counts.publishedCount(), counts.studentCount(),
                    counts.examCount(), counts.liveCount(), counts.pendingDiscussionCount(),
                    counts.pendingGrading(), counts.activeExamCount(), counts.upcomingLiveCount(),
                    counts.weeklyLearningCount(), recent, pending, schedules);
        });
    }

    /** 工作台时间展示：今天/明天 HH:mm，其余日期显示 MM-dd HH:mm（数据库存 UTC）。 */
    private static String formatScheduleTime(java.time.LocalDateTime utc) {
        if (utc == null) {
            return "时间待定";
        }
        java.time.LocalDateTime local = utc.atOffset(java.time.ZoneOffset.UTC)
                .atZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDateTime();
        java.time.LocalDate today = java.time.LocalDate.now();
        String hm = String.format("%02d:%02d", local.getHour(), local.getMinute());
        if (local.toLocalDate().equals(today)) {
            return "今天 " + hm;
        }
        if (local.toLocalDate().equals(today.plusDays(1))) {
            return "明天 " + hm;
        }
        return String.format("%02d-%02d %s", local.getMonthValue(), local.getDayOfMonth(), hm);
    }

    public static List<TeacherDtos.TeacherQuestionDto> listQuestions(long teacherId,
                                                                    Long courseId) {
        return Tx.query(connection -> {
            List<TeacherDtos.TeacherQuestionDto> result = new ArrayList<>();
            for (TeacherInsightDao.QuestionRow row : TeacherInsightDao.listQuestions(connection,
                    teacherId, courseId)) {
                result.add(toQuestionDto(connection, row));
            }
            return result;
        });
    }

    /** 新建或更新题目；questionId 为空表示新建。返回题目 ID。 */
    public static long saveQuestion(User teacher, Long questionId,
                                    TeacherDtos.CreateQuestionRequest request) {
        if (request == null || request.courseId() == null || request.questionType() == null
                || request.stem() == null || request.stem().isBlank()) {
            throw ApiException.validation("题目参数不完整");
        }
        if (!QUESTION_TYPES.contains(request.questionType())) {
            throw ApiException.validation("题型不合法");
        }
        List<TeacherInsightDao.OptionRow> options = toOptionRows(request);
        return Tx.inTransaction(connection -> {
            if (questionId == null) {
                long courseId = request.courseId();
                CourseDao.requireCourseOwner(connection, courseId, teacher.id());
                return ExamDao.insertQuestion(connection, courseId, teacher.id(),
                        request.questionType(), request.stem().trim(), request.analysis(),
                        request.knowledgeTag(), request.score() == null ? 5 : request.score(),
                        options.stream()
                                .map(o -> new ExamDao.OptionRow(o.key(), o.content(), o.correct()))
                                .toList());
            }
            requireQuestionOwner(connection, questionId, teacher.id());
            TeacherInsightDao.updateQuestion(connection, questionId, request.questionType(),
                    request.stem().trim(), request.analysis(), request.knowledgeTag(),
                    request.score() == null ? 5 : request.score());
            TeacherInsightDao.replaceOptions(connection, questionId, options);
            return questionId;
        });
    }

    public static CourseDtos.MessageDto deleteQuestion(long questionId, long teacherId) {
        return Tx.inTransaction(connection -> {
            requireQuestionOwner(connection, questionId, teacherId);
            TeacherInsightDao.deleteQuestion(connection, questionId);
            return new CourseDtos.MessageDto("题目已删除");
        });
    }

    public static CourseDtos.MessageDto setQuestionEnabled(long questionId, long teacherId,
                                                           boolean enabled) {
        return Tx.inTransaction(connection -> {
            requireQuestionOwner(connection, questionId, teacherId);
            TeacherInsightDao.setQuestionEnabled(connection, questionId, enabled);
            return new CourseDtos.MessageDto(enabled ? "题目已启用" : "题目已停用");
        });
    }

    public static List<TeacherDtos.TeacherExamDto> listExams(long teacherId) {
        return Tx.query(connection -> {
            List<TeacherDtos.TeacherExamDto> result = new ArrayList<>();
            for (TeacherInsightDao.ExamRow row : TeacherInsightDao.listExams(connection,
                    teacherId)) {
                result.add(toExamDto(connection, row));
            }
            return result;
        });
    }

    public static TeacherDtos.TeacherExamDto getExam(long teacherId, long examId) {
        return Tx.query(connection -> {
            for (TeacherInsightDao.ExamRow row : TeacherInsightDao.listExams(connection,
                    teacherId)) {
                if (row.id() == examId) {
                    return toExamDto(connection, row);
                }
            }
            throw ApiException.examNotFound();
        });
    }

    public static CourseDtos.MessageDto unpublishExam(long examId, long teacherId) {
        return Tx.inTransaction(connection -> {
            ExamDao.ExamRow exam = ExamDao.findExam(connection, examId);
            if (exam == null) {
                throw ApiException.examNotFound();
            }
            CourseDao.requireCourseOwner(connection, exam.courseId(), teacherId);
            TeacherInsightDao.unpublishExam(connection, examId, teacherId);
            return new CourseDtos.MessageDto("考试已下架");
        });
    }

    public static List<TeacherDtos.TeacherStudentDto> listStudents(long teacherId, Long courseId) {
        return Tx.query(connection -> {
            List<TeacherDtos.TeacherStudentDto> result = new ArrayList<>();
            Map<Long, Integer> lessonCounts = new LinkedHashMap<>();
            for (TeacherInsightDao.EnrollmentRow row : TeacherInsightDao.listEnrollments(
                    connection, teacherId, courseId)) {
                int totalLessons = lessonCounts.computeIfAbsent(row.courseId(), key -> {
                    try {
                        return TeacherInsightDao.countLessons(connection, key);
                    } catch (SQLException e) {
                        return 0;
                    }
                });
                TeacherInsightDao.ProgressStat progress = TeacherInsightDao.progressStat(
                        connection, row.studentId(), row.courseId());
                TeacherInsightDao.ScoreStat score = TeacherInsightDao.scoreStat(connection,
                        row.studentId(), row.courseId());
                int percent = totalLessons == 0 ? 0
                        : TeacherInsightDao.progressPercent(connection, row.studentId(),
                        row.courseId());
                result.add(new TeacherDtos.TeacherStudentDto(
                        row.studentId(),
                        row.studentName() == null || row.studentName().isBlank()
                                ? row.username() : row.studentName(),
                        row.username(),
                        row.courseId(),
                        row.courseTitle(),
                        percent,
                        progress.lastStudiedAt() == null ? "暂无学习记录"
                                : TimeUtil.toRelativeText(progress.lastStudiedAt()),
                        score.averageScore(),
                        score.examCount(),
                        progress.completedLessons(),
                        totalLessons));
            }
            return result;
        });
    }

    public static List<TeacherDtos.TeacherDiscussionDto> listDiscussions(long teacherId,
                                                                        Long courseId) {
        return Tx.query(connection -> {
            List<TeacherDtos.TeacherDiscussionDto> result = new ArrayList<>();
            for (TeacherInsightDao.DiscussionRow row : TeacherInsightDao.listDiscussions(
                    connection, teacherId, courseId)) {
                result.add(toDiscussionDto(connection, row));
            }
            return result;
        });
    }

    public static CourseDtos.MessageDto deleteResource(long resourceId, long teacherId) {
        return Tx.inTransaction(connection -> {
            CourseDao.ResourceFileRow resource = CourseDao.findResourceFile(connection,
                    resourceId);
            if (resource == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, resource.courseId(), teacherId);
            TeacherInsightDao.withdrawResource(connection, resourceId);
            return new CourseDtos.MessageDto("资料已下架");
        });
    }

    private static final List<String> QUESTION_TYPES = List.of("single", "multiple", "judge",
            "blank", "short");

    /** 解析 ISO-8601 时间并统一转换为 UTC（数据库统一存 UTC）。 */
    private static LocalDateTime parseUtc(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.trim())
                    .withOffsetSameInstant(java.time.ZoneOffset.UTC)
                    .toLocalDateTime();
        } catch (RuntimeException e) {
            throw ApiException.validation("时间格式不正确，应为 ISO-8601");
        }
    }

    private static List<TeacherInsightDao.OptionRow> toOptionRows(
            TeacherDtos.CreateQuestionRequest request) {
        List<TeacherInsightDao.OptionRow> options = new ArrayList<>();
        if (request.options() != null) {
            for (TeacherDtos.QuestionOptionRequest option : request.options()) {
                if (option == null || option.key() == null || option.content() == null) {
                    continue;
                }
                options.add(new TeacherInsightDao.OptionRow(option.key().trim().toUpperCase(),
                        option.content().trim(), Boolean.TRUE.equals(option.correct())));
            }
        }
        if (List.of("single", "multiple", "judge").contains(request.questionType())
                && options.size() < 2) {
            throw ApiException.validation("选择题至少需要两个选项");
        }
        if (List.of("blank", "short").contains(request.questionType())) {
            options.clear();
            if (request.answerKey() != null && !request.answerKey().isBlank()) {
                // 判分约定：填空题答案键必须是 ANSWER（ExamService.isCorrect 使用），
                // 简答题用 REFERENCE 仅作人工批阅参考，不能参与自动判分。
                String key = "blank".equals(request.questionType()) ? "ANSWER" : "REFERENCE";
                options.add(new TeacherInsightDao.OptionRow(key,
                        request.answerKey().trim(), true));
            }
        }
        return options;
    }

    private static Long findAnswerId(java.sql.Connection connection, long attemptId,
                                     long questionId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id FROM exam_answers WHERE attempt_id = ? AND question_id = ?")) {
            ps.setLong(1, attemptId);
            ps.setLong(2, questionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    private static void requireQuestionOwner(java.sql.Connection connection, long questionId,
                                             long teacherId) throws SQLException {
        long owner = TeacherInsightDao.findQuestionOwner(connection, questionId);
        if (owner < 0) {
            throw ApiException.notFound();
        }
        if (owner != teacherId) {
            throw ApiException.forbidden();
        }
    }

    private static TeacherDtos.TeacherQuestionDto toQuestionDto(java.sql.Connection connection,
                                                                TeacherInsightDao.QuestionRow row)
            throws SQLException {
        List<TeacherDtos.QuestionOptionDto> options = new ArrayList<>();
        for (TeacherInsightDao.OptionRow option : TeacherInsightDao.listOptions(connection,
                row.id())) {
            options.add(new TeacherDtos.QuestionOptionDto(option.key(), option.content(),
                    option.correct()));
        }
        boolean enabled = true;
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT enabled FROM questions WHERE id = ?")) {
            ps.setLong(1, row.id());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    enabled = rs.getBoolean(1);
                }
            }
        }
        StringBuilder answerKey = new StringBuilder();
        for (TeacherInsightDao.OptionRow option : TeacherInsightDao.listOptions(connection,
                row.id())) {
            if (!option.correct()) {
                continue;
            }
            if (List.of("blank", "short").contains(row.questionType())) {
                answerKey.append(option.content());
            } else if (!answerKey.isEmpty()) {
                answerKey.append(",").append(option.key());
            } else {
                answerKey.append(option.key());
            }
        }
        return new TeacherDtos.TeacherQuestionDto(row.id(), row.courseId(), row.courseTitle(),
                row.questionType(), row.stem(), options, answerKey.toString(),
                row.analysis() == null ? "" : row.analysis(),
                row.knowledgeTag() == null ? "" : row.knowledgeTag(), row.score(), enabled);
    }

    private static TeacherDtos.TeacherExamDto toExamDto(java.sql.Connection connection,
                                                        TeacherInsightDao.ExamRow row)
            throws SQLException {
        List<String> questionIds = new ArrayList<>();
        for (Long id : TeacherInsightDao.listExamQuestionIds(connection, row.id())) {
            questionIds.add(String.valueOf(id));
        }
        List<TeacherDtos.TeacherExamAttemptDto> attempts = new ArrayList<>();
        for (TeacherInsightDao.AttemptRow attempt : TeacherInsightDao.listAttempts(connection,
                row.id())) {
            attempts.add(new TeacherDtos.TeacherExamAttemptDto(attempt.id(), attempt.examId(),
                    attempt.studentId(),
                    attempt.studentName() == null ? "" : attempt.studentName(),
                    attempt.status(), attempt.totalScore(), attempt.objectiveScore(),
                    attempt.subjectiveScore(), attempt.graded(),
                    TimeUtil.toIso(attempt.submittedAt()), attempt.durationMinutes()));
        }
        return new TeacherDtos.TeacherExamDto(row.id(), row.title(), row.courseId(),
                row.courseTitle(), row.examType(), row.durationMinutes(), row.totalScore(),
                row.passScore(), row.maxAttempts(), row.status(), row.resultReleased(),
                TimeUtil.toIso(row.startAt()), TimeUtil.toIso(row.endAt()),
                questionIds.size() == 0 ? row.questionCount() : questionIds.size(),
                questionIds, attempts);
    }

    private static TeacherDtos.TeacherDiscussionDto toDiscussionDto(java.sql.Connection connection,
                                                                    TeacherInsightDao.DiscussionRow row)
            throws SQLException {
        List<TeacherDtos.TeacherDiscussionReplyDto> replies = new ArrayList<>();
        boolean teacherReplied = false;
        for (TeacherInsightDao.ReplyRow reply : TeacherInsightDao.listRepliesWithRole(connection,
                row.id())) {
            teacherReplied = teacherReplied || reply.teacher();
            replies.add(new TeacherDtos.TeacherDiscussionReplyDto(reply.id(), reply.author(),
                    reply.content(), TimeUtil.toRelativeText(reply.createdAt()), reply.teacher()));
        }
        return new TeacherDtos.TeacherDiscussionDto(row.id(), row.courseId(), row.courseTitle(),
                row.authorName(), row.category(), TimeUtil.toRelativeText(row.createdAt()),
                row.content(), teacherReplied ? "REPLIED" : "PENDING", replies);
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


