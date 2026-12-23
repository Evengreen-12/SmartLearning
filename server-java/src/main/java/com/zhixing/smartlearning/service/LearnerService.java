package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.DiscussionDao;
import com.zhixing.smartlearning.dao.ExamDao;
import com.zhixing.smartlearning.dao.LearningDao;
import com.zhixing.smartlearning.dao.PortalDao;
import com.zhixing.smartlearning.dao.UserBehaviorDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.dto.business.PortalDtos;
import com.zhixing.smartlearning.dto.business.SocialDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.model.User;
import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学生首页、学习画像、个人中心、学习资产与直播业务。
 * 所有统计均来自真实数据库记录，无学习数据时返回空状态。
 */
public final class LearnerService {

    private LearnerService() {
    }

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("M/d");
    private static final String[] WEEK_LABELS = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    // ==================================================================
    // 首页
    // ==================================================================
    public static PortalDtos.HomeDto home(long studentId) {
        PortalDtos.HomeDto base = Tx.query(connection -> {
            LocalDateTime todayStart = toUtc(LocalDate.now(ZONE).atStartOfDay());
            int todayMinutes = LearningDao.totalMinutes(connection, studentId, null, todayStart);
            List<CourseDao.MyCourseRow> myCourses = CourseDao.listMyCourses(connection, studentId);

            LearningDao.ContinueRow continueRow = LearningDao.findContinueLearning(connection,
                    studentId);
            PortalDtos.ContinueLearningDto continueLearning = null;
            if (continueRow != null) {
                double progress = continueRow.durationSeconds() > 0
                        ? Math.min(1d, (double) continueRow.positionSeconds()
                        / continueRow.durationSeconds()) : 0d;
                continueLearning = new PortalDtos.ContinueLearningDto(continueRow.courseId(),
                        continueRow.courseTitle(), continueRow.chapterTitle(),
                        continueRow.lessonId(), continueRow.lessonTitle(), progress,
                        continueRow.positionSeconds());
            }

            List<PortalDtos.TodoDto> todos = new ArrayList<>();
            for (ExamDao.ExamListRow row : ExamDao.listExamsForStudent(connection, studentId, null)) {
                ExamDao.ExamRow exam = row.exam();
                if (row.lastScore() != null) {
                    continue;
                }
                long deadlineMillis = exam.endAt() == null ? 0L : toMillis(exam.endAt());
                String deadlineText = exam.endAt() == null ? "随时可参加"
                        : "截止 " + TimeUtil.toScheduleText(exam.endAt());
                todos.add(new PortalDtos.TodoDto(exam.id(), "参加《" + exam.title() + "》",
                        "EXAM", exam.courseTitle(), deadlineText, deadlineMillis,
                        exam.endAt() != null && deadlineMillis - System.currentTimeMillis()
                                < 24L * 3600 * 1000,
                        exam.description() == null ? "在线考试，请在规定时间内完成。" : exam.description(),
                        exam.courseId(), null));
            }
            for (PortalDao.LiveRow live : PortalDao.listLiveSessions(connection, studentId, null)) {
                String status = effectiveLiveStatus(live);
                if ("ended".equals(status)) {
                    continue;
                }
                todos.add(new PortalDtos.TodoDto(live.id(), "观看直播《" + live.title() + "》",
                        "VIDEO", live.courseTitle(), TimeUtil.toScheduleText(live.scheduledStart()),
                        toMillis(live.scheduledStart()), "live".equals(status),
                        live.description() == null ? "课程直播课堂。" : live.description(),
                        live.courseId(), null));
            }
            if (continueLearning != null) {
                todos.add(new PortalDtos.TodoDto(continueLearning.lessonId(),
                        "继续学习《" + continueLearning.lessonTitle() + "》", "VIDEO",
                        continueLearning.courseTitle(),
                        "已学习 " + continueLearning.lastPositionSeconds() + " 秒", 0L, false,
                        "继续上次的学习进度。", continueLearning.courseId(),
                        continueLearning.lessonId()));
            }
            todos.sort((a, b) -> {
                long left = a.deadlineAtMillis() == 0 ? Long.MAX_VALUE : a.deadlineAtMillis();
                long right = b.deadlineAtMillis() == 0 ? Long.MAX_VALUE : b.deadlineAtMillis();
                return Long.compare(left, right);
            });
            if (todos.size() > 5) {
                todos = new ArrayList<>(todos.subList(0, 5));
            }

            List<SocialDtos.AnnouncementDto> announcements = new ArrayList<>();
            for (DiscussionDao.AnnouncementRow row : DiscussionDao.listAnnouncements(connection,
                    studentId)) {
                announcements.add(SocialService.toAnnouncementDto(row));
                if (announcements.size() >= 3) {
                    break;
                }
            }

            int enrolledCount = myCourses.size();
            return new PortalDtos.HomeDto(announcements.size(),
                    new PortalDtos.StatsDto(todayMinutes, todos.size(), enrolledCount),
                    continueLearning, todos, announcements, List.of());
        });
        return new PortalDtos.HomeDto(base.unreadCount(), base.stats(), base.continueLearning(),
                base.todos(), base.announcements(), CourseService.recommend(studentId, 4));
    }

    public static PortalDtos.TodoDto findTodo(long studentId, String todoId) {
        for (PortalDtos.TodoDto todo : home(studentId).todos()) {
            if (String.valueOf(todo.id()).equals(todoId)) {
                return todo;
            }
        }
        throw ApiException.notFound();
    }

    // ==================================================================
    // 学情总览
    // ==================================================================
    public static PortalDtos.PeriodSummaryDto overview(long studentId, String period) {
        return Tx.query(connection -> {
            LocalDateTime from = periodStart(period);
            Map<String, Integer> daily = LearningDao.dailyMinutes(connection, studentId, null, from);
            int studyMinutes = daily.values().stream().mapToInt(Integer::intValue).sum();
            int activeDays = (int) daily.values().stream().filter(value -> value > 0).count();
            int[] tasks = ExamDao.examTaskStats(connection, studentId);
            int averageScore = ExamDao.averageScore(connection, studentId, from);
            int wrongCount = ExamDao.listWrongQuestions(connection, studentId).size();

            List<PortalDtos.DailyPointDto> durations = buildDailySeries(daily, period);
            List<PortalDtos.CourseProgressDto> courseProgress = new ArrayList<>();
            for (CourseDao.MyCourseRow row : CourseDao.listMyCourses(connection, studentId)) {
                int percent = row.totalLessons() > 0
                        ? row.completedLessons() * 100 / row.totalLessons() : 0;
                String lastText = row.lastLessonTitle() == null ? "尚未开始学习"
                        : TimeUtil.toRelativeText(row.lastStudiedAt()) + "学习 " + row.lastLessonTitle();
                courseProgress.add(new PortalDtos.CourseProgressDto(row.course().id(),
                        row.course().title(), percent, lastText));
            }
            return new PortalDtos.PeriodSummaryDto(normalizePeriod(period), studyMinutes, activeDays,
                    tasks[1], tasks[0], 0, 0, averageScore, durations, courseProgress, wrongCount,
                    activeDays > 0 || studyMinutes > 0);
        });
    }

    // ==================================================================
    // 学习足迹
    // ==================================================================
    public static PortalDtos.FootprintDto footprint(long studentId, Long courseId) {
        return Tx.query(connection -> {
            List<LearningDao.SessionRow> sessions = LearningDao.listSessions(connection, studentId,
                    courseId, null);
            Map<String, int[]> byDate = new LinkedHashMap<>();
            for (LearningDao.SessionRow row : sessions) {
                String key = TimeUtil.toDateKey(row.startedAt());
                int[] value = byDate.computeIfAbsent(key, k -> new int[]{0, 0});
                value[0]++;
                value[1] += Math.max(0, row.durationSeconds() / 60);
            }
            LocalDate today = LocalDate.now(ZONE);
            List<PortalDtos.DayCellDto> dayCells = new ArrayList<>();
            for (int offset = 34; offset >= 0; offset--) {
                LocalDate date = today.minusDays(offset);
                int[] value = byDate.getOrDefault(date.toString(), new int[]{0, 0});
                dayCells.add(new PortalDtos.DayCellDto(date.toString(),
                        date.format(MONTH_DAY), value[0], value[1]));
            }
            List<PortalDtos.MonthCellDto> monthCells = new ArrayList<>();
            for (int offset = 11; offset >= 0; offset--) {
                java.time.YearMonth month = java.time.YearMonth.from(today).minusMonths(offset);
                final java.time.YearMonth current = month;
                int count = 0;
                int minutes = 0;
                for (Map.Entry<String, int[]> entry : byDate.entrySet()) {
                    if (java.time.YearMonth.from(LocalDate.parse(entry.getKey())).equals(current)) {
                        count += entry.getValue()[0];
                        minutes += entry.getValue()[1];
                    }
                }
                monthCells.add(new PortalDtos.MonthCellDto(month.toString(),
                        month.getMonthValue() + "月", count, minutes));
            }
            List<PortalDtos.BarPointDto> dailyBars = new ArrayList<>();
            for (int offset = 6; offset >= 0; offset--) {
                LocalDate date = today.minusDays(offset);
                int minutes = byDate.getOrDefault(date.toString(), new int[]{0, 0})[1];
                String label = offset == 0 ? "今天" : offset == 1 ? "昨天" : date.format(MONTH_DAY);
                dailyBars.add(new PortalDtos.BarPointDto(label,
                        date.getMonthValue() + "月" + date.getDayOfMonth() + "日", minutes,
                        List.of(date.toString())));
            }
            List<PortalDtos.BarPointDto> weeklyBars = new ArrayList<>();
            for (int weekOffset = 7; weekOffset >= 0; weekOffset--) {
                LocalDate end = today.minusDays(weekOffset * 7L);
                LocalDate start = end.minusDays(6);
                List<String> keys = new ArrayList<>();
                int minutes = 0;
                for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
                    keys.add(date.toString());
                    minutes += byDate.getOrDefault(date.toString(), new int[]{0, 0})[1];
                }
                String label = weekOffset == 0 ? "本周" : weekOffset == 1 ? "上周"
                        : weekOffset + "周前";
                weeklyBars.add(new PortalDtos.BarPointDto(label,
                        start.format(MONTH_DAY) + "-" + end.format(MONTH_DAY), minutes, keys));
            }
            Map<Long, String> titles = new LinkedHashMap<>();
            List<PortalDtos.CourseOptionDto> courseOptions = new ArrayList<>();
            for (CourseDao.MyCourseRow row : CourseDao.listMyCourses(connection, studentId)) {
                titles.put(row.course().id(), row.course().title());
                courseOptions.add(new PortalDtos.CourseOptionDto(row.course().id(),
                        row.course().title()));
            }
            Map<Long, Integer> byCourse = LearningDao.minutesByCourse(connection, studentId, null);
            List<PortalDtos.CourseShareDto> shares = new ArrayList<>();
            for (Map.Entry<Long, Integer> entry : byCourse.entrySet()) {
                String title = titles.get(entry.getKey());
                if (title != null && entry.getValue() > 0) {
                    shares.add(new PortalDtos.CourseShareDto(entry.getKey(), title,
                            entry.getValue()));
                }
            }
            shares.sort((a, b) -> Integer.compare(b.minutes(), a.minutes()));

            List<PortalDtos.SessionRecordDto> records = new ArrayList<>();
            for (LearningDao.SessionRow row : sessions) {
                LocalDateTime start = row.startedAt();
                String dateKey = TimeUtil.toDateKey(start);
                records.add(new PortalDtos.SessionRecordDto(row.id(), dateKey,
                        LocalDate.parse(dateKey).format(MONTH_DAY), row.courseId(),
                        row.courseTitle(), row.lessonId(), row.lessonTitle(),
                        Math.max(0, row.durationSeconds() / 60),
                        TimeUtil.toRangeText(start, start.plusSeconds(row.durationSeconds()))));
            }
            int totalMinutes = sessions.stream()
                    .mapToInt(row -> Math.max(0, row.durationSeconds() / 60)).sum();
            int activeDays = (int) byDate.values().stream().filter(value -> value[1] > 0).count();
            return new PortalDtos.FootprintDto(totalMinutes, activeDays, dayCells, monthCells,
                    dailyBars, weeklyBars, shares, records, courseOptions);
        });
    }

    // ==================================================================
    // 单课程学情
    // ==================================================================
    public static PortalDtos.CourseAnalyticsDto courseAnalytics(long studentId, long courseId,
                                                                String period) {
        return Tx.query(connection -> {
            CourseDao.CourseRow course = CourseDao.findCourse(connection, courseId);
            if (course == null) {
                throw ApiException.courseNotFound();
            }
            CourseService.requireEnrolled(connection, courseId, studentId);
            LocalDateTime from = periodStart(period);
            List<PortalDtos.ChapterProgressDto> chapters = new ArrayList<>();
            int completedLessons = 0;
            int totalLessons = 0;
            for (CourseDtos.ChapterDto chapter : CourseDao.listChapters(connection, courseId,
                    studentId)) {
                int completed = (int) chapter.lessons().stream()
                        .filter(CourseDtos.LessonBriefDto::completed).count();
                completedLessons += completed;
                totalLessons += chapter.lessons().size();
                long firstLessonId = chapter.lessons().isEmpty() ? 0
                        : chapter.lessons().get(0).id();
                chapters.add(new PortalDtos.ChapterProgressDto(chapter.id(), chapter.title(),
                        completed, chapter.lessons().size(), firstLessonId));
            }
            List<PortalDtos.TaskItemDto> tasks = new ArrayList<>();
            for (ExamDao.ExamListRow row : ExamDao.listExamsForStudent(connection, studentId,
                    courseId)) {
                ExamDao.ExamRow exam = row.exam();
                String status = row.lastScore() != null ? "COMPLETED" : "NOT_STARTED";
                String deadline = exam.endAt() == null ? "随时可参加"
                        : "截止 " + TimeUtil.toScheduleText(exam.endAt());
                tasks.add(new PortalDtos.TaskItemDto(exam.id(), exam.title(), status, deadline));
            }
            int studyMinutes = LearningDao.totalMinutes(connection, studentId, courseId, from);
            List<PortalDtos.ScoreTrendDto> trend = new ArrayList<>();
            for (ExamDao.TrendRow row : ExamDao.scoreTrend(connection, studentId, courseId)) {
                trend.add(new PortalDtos.ScoreTrendDto(row.label(), row.score()));
            }
            List<PortalDtos.UnfinishedLessonDto> unfinished = new ArrayList<>();
            for (LearningDao.UnfinishedRow row : LearningDao.listUnfinished(connection, studentId,
                    courseId, 5)) {
                int percent = row.durationSeconds() > 0
                        ? Math.min(99, row.positionSeconds() * 100 / row.durationSeconds()) : 0;
                unfinished.add(new PortalDtos.UnfinishedLessonDto(row.lessonId(),
                        row.chapterTitle(), row.lessonTitle(), percent));
            }
            List<PortalDtos.KnowledgeMasteryDto> mastery = new ArrayList<>();
            for (Map<String, Object> row : ExamDao.knowledgeStats(connection, studentId,
                    courseId)) {
                mastery.add(new PortalDtos.KnowledgeMasteryDto((String) row.get("tag"),
                        (Integer) row.get("accuracy"), (Integer) row.get("wrong")));
            }
            int overall = totalLessons > 0 ? completedLessons * 100 / totalLessons : 0;
            return new PortalDtos.CourseAnalyticsDto(courseId, course.title(), course.teacherName(),
                    normalizePeriod(period), overall, chapters, tasks, studyMinutes, 0, trend,
                    unfinished, mastery);
        });
    }

    // ==================================================================
    // 个人资料
    // ==================================================================
    public static PortalDtos.ProfileDto profile(User user) {
        return Tx.query(connection -> {
            PortalDao.ProfileRow row = PortalDao.findProfile(connection, user.id());
            String nickname = row == null || isBlank(row.nickname()) ? user.displayName()
                    : row.nickname();
            String realName = row == null || isBlank(row.realName()) ? user.displayName()
                    : row.realName();
            return new PortalDtos.ProfileDto(nickname, realName,
                    row == null ? "" : nullToEmpty(row.school()),
                    row == null ? "" : nullToEmpty(row.major()),
                    row == null ? "" : nullToEmpty(row.studentNumber()),
                    user.email(), "teacher".equals(user.role()) ? "教师" : "学生",
                    row == null ? user.avatarUrl() : row.avatarUrl());
        });
    }

    public static PortalDtos.ProfileDto updateProfile(User user,
                                                      PortalDtos.UpdateProfileRequest request) {
        if (request == null) {
            throw ApiException.validation("缺少资料内容");
        }
        checkLength(request.nickname(), 64, "昵称");
        checkLength(request.realName(), 64, "姓名");
        checkLength(request.school(), 128, "学校");
        checkLength(request.major(), 128, "专业");
        checkLength(request.studentNumber(), 64, "学号");
        Tx.inTransaction(connection -> {
            PortalDao.upsertProfile(connection, user.id(), trim(request.nickname()),
                    trim(request.realName()), trim(request.school()), trim(request.major()),
                    trim(request.studentNumber()), trim(request.avatarUrl()));
            return null;
        });
        return profile(user);
    }

    public static List<CourseDtos.CategoryDto> interests(long userId) {
        return Tx.query(connection -> PortalDao.listInterests(connection, userId));
    }

    public static List<CourseDtos.CategoryDto> updateInterests(long userId, List<Long> categoryIds) {
        return Tx.inTransaction(connection -> {
            PortalDao.replaceInterests(connection, userId,
                    categoryIds == null ? List.of() : categoryIds);
            return PortalDao.listInterests(connection, userId);
        });
    }

    // ==================================================================
    // 学习资产
    // ==================================================================
    public static List<PortalDtos.FavoriteDto> favorites(long studentId) {
        return Tx.query(connection -> {
            List<PortalDtos.FavoriteDto> result = new ArrayList<>();
            for (PortalDao.FavoriteRow row : PortalDao.listFavorites(connection, studentId)) {
                result.add(new PortalDtos.FavoriteDto(row.id(), row.courseId(),
                        row.courseTitle(), row.title(), row.summary(),
                        TimeUtil.toRelativeText(row.updatedAt()), row.withdrawn()));
            }
            return result;
        });
    }

    public static CourseDtos.MessageDto deleteFavorite(long studentId, long favoriteId) {
        return Tx.inTransaction(connection -> {
            PortalDao.deleteFavorite(connection, studentId, favoriteId);
            return new CourseDtos.MessageDto("已取消收藏");
        });
    }

    /**
     * 新增课程收藏（幂等）。
     *
     * <p>同一学生对同一课程重复收藏不会产生多条记录：若已存在（含已撤回）则复位并刷新标题/简介。
     * 收藏成功后写入 behavior 埋点 {@code favorite}（权重 3.0），作为推荐协同过滤的主动兴趣信号。</p>
     */
    public static PortalDtos.FavoriteDto addFavorite(long studentId,
                                                     PortalDtos.AddFavoriteRequest request) {
        if (request == null || request.courseId() == null) {
            throw ApiException.validation("缺少课程 ID");
        }
        long courseId = request.courseId();
        PortalDao.FavoriteRow row = Tx.inTransaction(connection -> {
            String courseTitle = PortalDao.courseTitle(connection, courseId);
            if (courseTitle == null) {
                throw ApiException.courseNotFound();
            }
            String title = request.title() == null || request.title().isBlank()
                    ? courseTitle : request.title().trim();
            String summary = request.summary() == null ? "" : request.summary().trim();
            LocalDateTime now = TimeUtil.utcNow();
            PortalDao.FavoriteRow exist =
                    PortalDao.findFavoriteByCourse(connection, studentId, courseId);
            if (exist != null) {
                PortalDao.restoreFavorite(connection, exist.id(), title, summary, now);
            } else {
                PortalDao.insertFavorite(connection, studentId, courseId, title, summary, now);
            }
            return PortalDao.findFavoriteByCourse(connection, studentId, courseId);
        });
        // 主动兴趣信号：参与推荐矩阵（内部独立事务且吞异常，失败不影响收藏本身）
        RecommendationService.recordBehavior(studentId, courseId,
                UserBehaviorDao.TYPE_FAVORITE);
        if (row == null) {
            throw ApiException.internal();
        }
        return new PortalDtos.FavoriteDto(row.id(), row.courseId(), row.courseTitle(),
                row.title(), row.summary(), TimeUtil.toRelativeText(row.updatedAt()),
                row.withdrawn());
    }

    public static List<PortalDtos.NoteDto> notes(long studentId) {
        return Tx.query(connection -> {
            List<PortalDtos.NoteDto> result = new ArrayList<>();
            for (PortalDao.NoteRow row : PortalDao.listNotes(connection, studentId)) {
                result.add(new PortalDtos.NoteDto(row.id(), row.courseId(), row.courseTitle(),
                        row.lessonId(), row.lessonTitle(), row.content(),
                        TimeUtil.toRelativeText(row.updatedAt()), row.withdrawn()));
            }
            return result;
        });
    }

    public static PortalDtos.NoteDto saveNote(long studentId, Long noteId,
                                              PortalDtos.SaveNoteRequest request) {
        if (request == null || request.courseId() == null) {
            throw ApiException.validation("缺少课程参数");
        }
        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw ApiException.validation("笔记内容不能为空");
        }
        if (content.length() > 5000) {
            throw ApiException.validation("笔记内容不能超过 5000 字");
        }
        return Tx.inTransaction(connection -> {
            CourseService.requireEnrolled(connection, request.courseId(), studentId);
            long id = PortalDao.saveNote(connection, studentId, noteId, request.courseId(),
                    request.lessonId(), content);
            for (PortalDao.NoteRow row : PortalDao.listNotes(connection, studentId)) {
                if (row.id() == id) {
                    return new PortalDtos.NoteDto(row.id(), row.courseId(), row.courseTitle(),
                            row.lessonId(), row.lessonTitle(), row.content(),
                            TimeUtil.toRelativeText(row.updatedAt()), row.withdrawn());
                }
            }
            throw ApiException.internal();
        });
    }

    public static CourseDtos.MessageDto deleteNote(long studentId, long noteId) {
        return Tx.inTransaction(connection -> {
            PortalDao.deleteNote(connection, studentId, noteId);
            return new CourseDtos.MessageDto("已删除笔记");
        });
    }

    public static List<PortalDtos.PostDto> posts(long studentId) {
        return Tx.query(connection -> {
            List<PortalDtos.PostDto> result = new ArrayList<>();
            for (PortalDao.PostRow row : PortalDao.listPosts(connection, studentId)) {
                String summary = row.content().length() > 60
                        ? row.content().substring(0, 60) + "…" : row.content();
                String title = row.content().length() > 30
                        ? row.content().substring(0, 30) + "…" : row.content();
                result.add(new PortalDtos.PostDto(row.id(), row.courseId(), row.courseTitle(),
                        title, summary, row.content(), TimeUtil.toRelativeText(row.createdAt()),
                        false));
            }
            return result;
        });
    }

    public static PortalDtos.PostDto findPost(long studentId, long postId) {
        return Tx.query(connection -> {
            PortalDao.PostRow row = PortalDao.findPost(connection, studentId, postId);
            if (row == null) {
                throw ApiException.notFound();
            }
            String summary = row.content().length() > 60
                    ? row.content().substring(0, 60) + "…" : row.content();
            String title = row.content().length() > 30
                    ? row.content().substring(0, 30) + "…" : row.content();
            return new PortalDtos.PostDto(row.id(), row.courseId(), row.courseTitle(), title,
                    summary, row.content(), TimeUtil.toRelativeText(row.createdAt()), false);
        });
    }

    public static List<PortalDtos.LearningRecordDto> learningRecords(long studentId) {
        return Tx.query(connection -> {
            List<PortalDtos.LearningRecordDto> result = new ArrayList<>();
            for (PortalDao.LearningRecordRow row : PortalDao.listLearningRecords(connection,
                    studentId)) {
                result.add(new PortalDtos.LearningRecordDto(row.id(), row.courseTitle(),
                        row.lessonTitle(), TimeUtil.toRelativeText(row.studiedAt())));
            }
            return result;
        });
    }

    // ==================================================================
    // 直播
    // ==================================================================
    public static List<PortalDtos.LiveSessionDto> liveSessions(long studentId, Long courseId) {
        return Tx.query(connection -> {
            List<PortalDtos.LiveSessionDto> result = new ArrayList<>();
            for (PortalDao.LiveRow row : PortalDao.listLiveSessions(connection, studentId,
                    courseId)) {
                result.add(toLiveDto(row));
            }
            return result;
        });
    }

    public static PortalDtos.LiveSessionDto liveSession(long studentId, long liveId) {
        return Tx.query(connection -> {
            PortalDao.LiveRow row = PortalDao.findLive(connection, studentId, liveId);
            if (row == null) {
                throw ApiException.notFound();
            }
            return toLiveDto(row);
        });
    }

    private static PortalDtos.LiveSessionDto toLiveDto(PortalDao.LiveRow row) {
        String status = effectiveLiveStatus(row);
        String streamUrl = "live".equals(status) ? row.streamUrl() : null;
        return new PortalDtos.LiveSessionDto(row.id(), row.courseId(), row.title(),
                row.courseTitle(), row.teacherName(), TimeUtil.toScheduleText(row.scheduledStart()),
                status, streamUrl, TimeUtil.toIso(row.scheduledStart()));
    }

    private static String effectiveLiveStatus(PortalDao.LiveRow row) {
        if ("ended".equals(row.status())) {
            return "ended";
        }
        // 超过计划开始时间 2 小时仍停留在 scheduled，视为已结束，避免长期挂在“直播中”
        if (row.scheduledStart() != null
                && row.scheduledStart().plusHours(2).isBefore(TimeUtil.utcNow())) {
            return "ended";
        }
        if ("live".equals(row.status())) {
            return "live";
        }
        return !row.scheduledStart().isAfter(TimeUtil.utcNow()) ? "live" : "upcoming";
    }

    // ==================================================================
    // 工具
    // ==================================================================
    private static List<PortalDtos.DailyPointDto> buildDailySeries(Map<String, Integer> daily,
                                                                   String period) {
        LocalDate today = LocalDate.now(ZONE);
        List<PortalDtos.DailyPointDto> points = new ArrayList<>();
        switch (normalizePeriod(period)) {
            case "TODAY" -> points.add(new PortalDtos.DailyPointDto("今天",
                    daily.getOrDefault(today.toString(), 0)));
            case "WEEK" -> {
                for (int offset = 6; offset >= 0; offset--) {
                    LocalDate date = today.minusDays(offset);
                    points.add(new PortalDtos.DailyPointDto(WEEK_LABELS[date.getDayOfWeek()
                            .getValue() - 1], daily.getOrDefault(date.toString(), 0)));
                }
            }
            case "MONTH" -> {
                for (int offset = 29; offset >= 0; offset--) {
                    LocalDate date = today.minusDays(offset);
                    points.add(new PortalDtos.DailyPointDto(date.format(MONTH_DAY),
                            daily.getOrDefault(date.toString(), 0)));
                }
            }
            default -> {
                for (int weekOffset = 11; weekOffset >= 0; weekOffset--) {
                    LocalDate end = today.minusDays(weekOffset * 7L);
                    LocalDate start = end.minusDays(6);
                    int minutes = 0;
                    for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
                        minutes += daily.getOrDefault(date.toString(), 0);
                    }
                    points.add(new PortalDtos.DailyPointDto(start.format(MONTH_DAY), minutes));
                }
            }
        }
        return points;
    }

    public static String normalizePeriod(String period) {
        if (period == null) {
            return "WEEK";
        }
        String upper = period.trim().toUpperCase(java.util.Locale.ROOT);
        return switch (upper) {
            case "TODAY", "WEEK", "MONTH", "ALL" -> upper;
            default -> "WEEK";
        };
    }

    private static LocalDateTime periodStart(String period) {
        LocalDate today = LocalDate.now(ZONE);
        LocalDate start = switch (normalizePeriod(period)) {
            case "TODAY" -> today;
            case "WEEK" -> today.minusDays(6);
            case "MONTH" -> today.minusDays(29);
            default -> null;
        };
        return start == null ? null : toUtc(start.atStartOfDay());
    }

    private static LocalDateTime toUtc(LocalDateTime displayTime) {
        return displayTime.atZone(ZONE).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    private static long toMillis(LocalDateTime utc) {
        return utc.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static void checkLength(String value, int max, String label) {
        if (value != null && value.trim().length() > max) {
            throw ApiException.validation(label + "长度不能超过 " + max + " 个字符");
        }
    }
}
