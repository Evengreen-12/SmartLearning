package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.LearningDao;
import com.zhixing.smartlearning.dao.UserBehaviorDao;
import com.zhixing.smartlearning.dao.VideoDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 课程广场、课程详情、章节、订阅、我的课程、推荐、视频与资料业务。
 */
public final class CourseService {

    /** 单课时最长时长上限（秒）：4 小时，用于拦截异常上报，避免完成率被拉到不可达。 */
    private static final int MAX_LESSON_SECONDS = 4 * 3600;

    private CourseService() {
    }

    // ------------------------------------------------------------------
    // 分类与课程广场
    // ------------------------------------------------------------------
    public static List<CourseDtos.CategoryDto> listCategories() {
        return Tx.query(CourseDao::listCategories);
    }

    public static CourseDtos.CoursePageDto listCourses(String keyword, Long categoryId, String sort,
                                                       int page, int pageSize, long studentId) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(1, pageSize));
        return Tx.query(connection -> {
            int total = CourseDao.countCourses(connection, keyword, categoryId);
            List<CourseDao.CourseRow> rows = CourseDao.searchCourses(connection, keyword,
                    categoryId, "hot".equalsIgnoreCase(sort), safeSize,
                    (safePage - 1) * safeSize);
            Set<Long> enrolled = CourseDao.enrolledCourseIds(connection, studentId);
            Set<Long> subscribed = CourseDao.subscribedCourseIds(connection, studentId);
            List<CourseDtos.CourseDto> items = rows.stream()
                    .map(row -> toCourseDto(row, enrolled.contains(row.id()),
                            subscribed.contains(row.id())))
                    .toList();
            return new CourseDtos.CoursePageDto(items, safePage * safeSize < total, safePage,
                    total);
        });
    }

    public static CourseDtos.CourseDetailDto getDetail(long courseId, long studentId) {
        CourseDtos.CourseDetailDto detail = Tx.query(connection -> {
            CourseDao.CourseRow row = CourseDao.findCourse(connection, courseId);
            if (row == null) {
                throw ApiException.courseNotFound();
            }
            boolean enrolled = CourseDao.isEnrolled(connection, courseId, studentId);
            boolean subscribed = CourseDao.subscribedCourseIds(connection, studentId)
                    .contains(courseId);
            return new CourseDtos.CourseDetailDto(row.id(), row.title(), row.coverImg(),
                    row.summary(), row.teacherName(), row.categoryName(),
                    splitObjectives(row.objectives()), row.difficulty() == null ? "入门到进阶"
                    : row.difficulty(), row.targetAudience(), subscribed,
                    row.courseType() == null ? "free" : row.courseType(), row.price(), enrolled);
        });
        // 推荐埋点：浏览课程（最低权重）
        RecommendationService.recordBehavior(studentId, courseId, UserBehaviorDao.TYPE_BROWSE);
        return detail;
    }

    public static List<CourseDtos.ChapterDto> listChapters(long courseId, long studentId) {
        return Tx.query(connection -> {
            if (CourseDao.findCourse(connection, courseId) == null) {
                throw ApiException.courseNotFound();
            }
            return CourseDao.listChapters(connection, courseId, studentId);
        });
    }

    public static CourseDtos.EnrollmentDto getEnrollment(long courseId, long studentId) {
        return Tx.query(connection -> {
            if (CourseDao.findCourse(connection, courseId) == null) {
                throw ApiException.courseNotFound();
            }
            boolean enrolled = CourseDao.isEnrolled(connection, courseId, studentId);
            return new CourseDtos.EnrollmentDto(enrolled ? "subscribed" : "unsubscribed");
        });
    }

    /** 免费订阅：重复订阅不产生新记录，直接返回已订阅状态。 */
    public static CourseDtos.EnrollmentDto enroll(long courseId, long studentId) {
        return Tx.inTransaction(connection -> {
            CourseDao.CourseRow course = CourseDao.findCourse(connection, courseId);
            if (course == null) {
                throw ApiException.courseNotFound();
            }
            boolean paid = "paid".equals(course.courseType());
            if (paid && !CourseDao.isEnrolled(connection, courseId, studentId)) {
                // 付费课程不可通过选课接口白嫖观看权限，必须下单支付
                throw ApiException.forbidden("付费课程需要购买后才能观看");
            }
            CourseDao.enroll(connection, courseId, studentId);
            return new CourseDtos.EnrollmentDto("subscribed");
        });
    }

    public static List<CourseDtos.ResourceDto> listResources(long courseId, long studentId) {
        return Tx.query(connection -> {
            CourseDao.CourseRow course = CourseDao.findCourse(connection, courseId);
            if (course == null) {
                throw ApiException.courseNotFound();
            }
            if (!CourseDao.isEnrolled(connection, courseId, studentId)) {
                throw ApiException.notEnrolled();
            }
            return CourseDao.listResources(connection, courseId, studentId);
        });
    }

    public static CourseDtos.MessageDto completeResource(long resourceId, long courseId,
                                                         long studentId) {
        return Tx.inTransaction(connection -> {
            if (!CourseDao.isEnrolled(connection, courseId, studentId)) {
                throw ApiException.notEnrolled();
            }
            if (!LearningDao.resourceExistsInCourse(connection, resourceId, courseId)) {
                throw ApiException.notFound();
            }
            LearningDao.completeResource(connection, studentId, resourceId);
            return new CourseDtos.MessageDto("已标记为完成");
        });
    }

    // ------------------------------------------------------------------
    // 我的课程
    // ------------------------------------------------------------------
    public static List<CourseDtos.MyCourseDto> listMyCourses(long studentId) {
        return Tx.query(connection -> {
            List<CourseDao.MyCourseRow> rows = CourseDao.listMyCourses(connection, studentId);
            List<CourseDtos.MyCourseDto> result = new ArrayList<>();
            for (CourseDao.MyCourseRow row : rows) {
                double progress = row.totalLessons() > 0
                        ? (double) row.completedLessons() / row.totalLessons() : 0d;
                boolean completed = row.totalLessons() > 0
                        && row.completedLessons() >= row.totalLessons();
                String lastStudyText = row.lastLessonTitle() == null ? "尚未开始学习"
                        : TimeUtil.toRelativeText(row.lastStudiedAt()) + "学习 " + row.lastLessonTitle();
                CourseDao.CourseRow course = row.course();
                // 封面优先取课程实际上传的封面图（cover_img），没有才回退初始 cover_url
                String cover = course.coverImg() != null && !course.coverImg().isBlank()
                        ? course.coverImg() : course.coverUrl();
                result.add(new CourseDtos.MyCourseDto(course.id(), course.title(), cover,
                        course.summary(), course.teacherName(), course.categoryName(),
                        completed ? "completed" : "learning", round(progress), lastStudyText));
            }
            return result;
        });
    }

    // ------------------------------------------------------------------
    // 推荐
    // ------------------------------------------------------------------
    public static List<CourseDtos.RecommendationDto> recommend(long studentId, int limit) {
        return Tx.query(connection -> {
            List<CourseDao.CourseRow> all = CourseDao.listPublishedCourses(connection);
            Set<Long> enrolled = CourseDao.enrolledCourseIds(connection, studentId);
            List<Long> interestIds = com.zhixing.smartlearning.dao.PortalDao
                    .listInterestIds(connection, studentId);
            Map<Long, Integer> learningMinutes = LearningDao.minutesByCourse(connection, studentId,
                    null);

            Set<Long> historyCategories = new LinkedHashSet<>();
            for (CourseDao.CourseRow row : all) {
                if (enrolled.contains(row.id()) && row.categoryId() != null) {
                    historyCategories.add(row.categoryId());
                }
            }
            Long recentCategory = null;
            long recentMinutes = -1;
            for (Map.Entry<Long, Integer> entry : learningMinutes.entrySet()) {
                for (CourseDao.CourseRow row : all) {
                    if (row.id() == entry.getKey() && entry.getValue() > recentMinutes) {
                        recentMinutes = entry.getValue();
                        recentCategory = row.categoryId();
                    }
                }
            }

            record Scored(CourseDao.CourseRow course, String reason, double score) {
            }
            List<Scored> scored = new ArrayList<>();
           //算法一：首页规则打分        
           //规则 1：已订阅的课程直接不推荐
            for (CourseDao.CourseRow row : all) {
                if (enrolled.contains(row.id())) {
                    continue;
                }
            //基础分 = 热度换算， 热度/100×10 
                double score = row.popularity() / 100d * 10;
                String reason = "本课程近期热度较高";
            //规则 3：命中用户选的兴趣类目，加 40 分 
                if (row.categoryId() != null && interestIds.contains(row.categoryId())) {
                    score += 40;
                    reason = "与你选择的兴趣方向「" + row.categoryName() + "」匹配";
               //规则 4：命中已订阅课程的类目，加 30 分
                } else if (row.categoryId() != null && historyCategories.contains(row.categoryId())) {
                    score += 30;
                    reason = "根据你已订阅的「" + row.categoryName() + "」类课程推荐";
                //规则 5：命中最近学习类目，加 20 分
                } else if (row.categoryId() != null && row.categoryId().equals(recentCategory)) {
                    score += 20;
                    reason = "继续探索你最近学习的「" + row.categoryName() + "」类课程";
                }
                scored.add(new Scored(row, reason, score));
            }
            //规则 6：排序取前 4
            scored.sort(Comparator.comparingDouble(Scored::score).reversed()
                    .thenComparing(s -> s.course().popularity(), Comparator.reverseOrder()));
            List<CourseDtos.RecommendationDto> result = new ArrayList<>();
            for (Scored item : scored) {
                if (result.size() >= Math.max(1, limit)) {
                    break;
                }
                CourseDao.CourseRow row = item.course();
                result.add(new CourseDtos.RecommendationDto(row.id(), row.title(), row.coverImg(),
                        row.summary(), row.teacherName(), row.categoryName(), item.reason()));
            }
            return result;
        });
    }
    

    // ------------------------------------------------------------------
    // 视频学习
    // ------------------------------------------------------------------
    public static CourseDtos.LessonDetailDto getLesson(long lessonId, long studentId) {
        CourseDtos.LessonDetailDto detail = Tx.query(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            if (lesson == null) {
                throw ApiException.notFound();
            }
            if (!CourseDao.isEnrolled(connection, lesson.courseId(), studentId)) {
                throw ApiException.notEnrolled();
            }
            LearningDao.ProgressRow progress = LearningDao.findProgress(connection, studentId,
                    lessonId);
            List<CourseDtos.MaterialDto> materials = new ArrayList<>();
            // 课时自有资料优先，其后追加课程级通用资料（lesson_id 为空），
            // 保证学生在任意课时下都能看到该课程的全部课件。
            List<CourseDtos.ResourceDto> materialRows = new ArrayList<>(
                    CourseDao.listLessonResources(connection, lessonId, studentId));
            materialRows.addAll(CourseDao.listCourseLevelResources(connection,
                    lesson.courseId(), studentId));
            for (CourseDtos.ResourceDto resource : materialRows) {
                boolean duplicated = materials.stream()
                        .anyMatch(existing -> existing.id() == resource.id());
                if (duplicated) {
                    continue;
                }
                materials.add(new CourseDtos.MaterialDto(resource.id(), resource.title(),
                        resource.fileUrl(), resource.fileType(), resource.required(),
                        resource.completed()));
            }
            List<Long> ordered = CourseDao.orderedLessonIds(connection, lesson.courseId());
            int index = ordered.indexOf(lessonId);
            Long prev = index > 0 ? ordered.get(index - 1) : null;
            Long next = index >= 0 && index < ordered.size() - 1 ? ordered.get(index + 1) : null;
            // 有托管视频时用流式地址（相对路径，客户端拼接 Base URL）；否则回退原外链
            String videoUrl = lesson.videoUrl();
            VideoDao.VideoRow hosted = VideoDao.findByLesson(connection, lessonId);
            if (hosted != null) {
                videoUrl = VideoService.streamRelativePath(hosted.id());
            }
            return new CourseDtos.LessonDetailDto(lesson.id(), lesson.courseId(),
                    lesson.courseTitle(), lesson.chapterTitle(), lesson.title(), videoUrl,
                    lesson.durationSeconds(), lesson.description(), materials,
                    progress == null ? 0 : progress.positionSeconds(),
                    progress == null ? 0 : progress.watchedSeconds(),
                    progress != null && progress.completed(), prev, next,
                    hosted == null ? null : hosted.id(), lesson.chapterId());
        });
        // 推荐埋点：进入视频学习
        RecommendationService.recordBehavior(studentId, detail.courseId(),
                UserBehaviorDao.TYPE_VIEW_VIDEO);
        return detail;
    }

    public static CourseDtos.ProgressDto getProgress(long lessonId, long studentId) {
        return Tx.query(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            if (lesson == null) {
                throw ApiException.notFound();
            }
            if (!CourseDao.isEnrolled(connection, lesson.courseId(), studentId)) {
                throw ApiException.notEnrolled();
            }
            LearningDao.ProgressRow row = LearningDao.findProgress(connection, studentId, lessonId);
            if (row == null) {
                return new CourseDtos.ProgressDto(0, 0, lesson.durationSeconds(), false);
            }
            return new CourseDtos.ProgressDto(row.positionSeconds(), row.watchedSeconds(),
                    row.durationSeconds() > 0 ? row.durationSeconds() : lesson.durationSeconds(),
                    row.completed());
        });
    }

    /**
     * 上报播放进度：服务端保存真实观看区间，按覆盖率达到阈值（默认 90%）判定完成，
     * 不依赖客户端拖动到末尾或本地倒计时。
     */
    public static CourseDtos.ProgressDto reportProgress(long lessonId, long studentId,
                                                        CourseDtos.ProgressReportRequest request) {
        if (request == null) {
            throw ApiException.validation("缺少进度参数");
        }
        int maxReport = AppConfig.get().learningMaxReportSeconds();
        double ratio = AppConfig.get().learningCompletionRatio();

        return Tx.inTransaction(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            if (lesson == null) {
                throw ApiException.notFound();
            }
            if (!CourseDao.isEnrolled(connection, lesson.courseId(), studentId)) {
                throw ApiException.notEnrolled();
            }
            // 时长口径：托管视频以服务端探测值（videos.duration_seconds）为准，
            // 其次客户端媒体元数据，最后回退课时设置值，避免客户端上报错误时长放大/缩小完成率。
            VideoDao.VideoRow hosted = VideoDao.findByLesson(connection, lessonId);
            int duration;
            if (hosted != null && hosted.durationSeconds() != null && hosted.durationSeconds() > 0) {
                duration = hosted.durationSeconds();
            } else if (request.durationSeconds() != null && request.durationSeconds() > 0) {
                duration = Math.min(request.durationSeconds(), MAX_LESSON_SECONDS);
            } else {
                duration = lesson.durationSeconds();
            }
            int position = clamp(request.positionSeconds() == null ? 0 : request.positionSeconds(),
                    0, Math.max(0, duration));
            List<int[]> segments = new ArrayList<>();
            if (request.segments() != null) {
                for (CourseDtos.SegmentDto segment : request.segments()) {
                    if (segment == null) {
                        continue;
                    }
                    int start = clamp(segment.startSecond(), 0, Math.max(0, duration));
                    int end = clamp(segment.endSecond(), 0, Math.max(0, duration));
                    if (end - start >= 1) {
                        segments.add(new int[]{start, end});
                    }
                }
            }
            int coveredBefore = LearningDao.coveredSeconds(connection, studentId, lessonId);
            LearningDao.addWatchSegments(connection, studentId, lessonId, segments);
            int covered = LearningDao.coveredSeconds(connection, studentId, lessonId);
            int required = (int) Math.ceil(Math.max(1, duration) * ratio);
            boolean completed = duration > 0 && covered >= required;
            LearningDao.saveProgress(connection, studentId, lesson.courseId(), lessonId, position,
                    duration, completed);
            LearningDao.updateWatchedSeconds(connection, studentId, lessonId, covered, completed);

            // 学习时长只按「新增的观看覆盖秒数」累计：重复提交同一区间不会重复计时
            int addedCoverage = Math.max(0, covered - coveredBefore);
            int reported = request.watchedSeconds() == null ? 0 : request.watchedSeconds();
            if (reported <= 0) {
                for (int[] segment : segments) {
                    reported += segment[1] - segment[0];
                }
            }
            int billable = Math.min(Math.min(maxReport, Math.max(0, reported)), addedCoverage);
            LearningDao.recordSession(connection, studentId, lesson.courseId(), lessonId, billable);

            // 推荐埋点：完成课时（高权重行为，与完成判定同事务原子写入）
            if (completed) {
                UserBehaviorDao.record(connection, studentId, lesson.courseId(),
                        UserBehaviorDao.TYPE_COMPLETE_LESSON, 12);
            }
            return new CourseDtos.ProgressDto(position, covered, duration, completed);
        });
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------
    public static CourseDtos.CourseDto toCourseDto(CourseDao.CourseRow row, boolean enrolled,
                                                   boolean subscribed) {
        return new CourseDtos.CourseDto(row.id(), row.title(), row.coverImg(), row.summary(),
                row.teacherName(), row.categoryName(),
                enrolled ? "subscribed" : "unsubscribed",
                row.courseType() == null ? "free" : row.courseType(), row.price(),
                enrolled, subscribed);
    }

    private static List<String> splitObjectives(String objectives) {
        List<String> result = new ArrayList<>();
        if (objectives == null || objectives.isBlank()) {
            return result;
        }
        for (String part : objectives.split("\\|")) {
            if (!part.isBlank()) {
                result.add(part.trim());
            }
        }
        return result;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double round(double value) {
        return Math.round(value * 100d) / 100d;
    }

    /** 供其它服务复用：确认学生已订阅课程。 */
    public static void requireEnrolled(Connection connection, long courseId, long studentId)
            throws SQLException {
        if (!CourseDao.isEnrolled(connection, courseId, studentId)) {
            throw ApiException.notEnrolled();
        }
    }

    /** 供首页/学情复用：已订阅课程集合。 */
    public static Set<Long> enrolledIds(long studentId) {
        return Tx.query(connection -> new HashSet<>(CourseDao.enrolledCourseIds(connection,
                studentId)));
    }
}
