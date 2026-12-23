package com.zhixing.smartlearning.dto.business;

import java.util.List;

/**
 * 首页 / 学情 / 个人中心 / 直播 / AI 模块 DTO。
 */
public final class PortalDtos {

    private PortalDtos() {
    }

    // ---------------- 首页 ----------------
    public record StatsDto(int todayStudyMinutes, int pendingTaskCount, int courseCount) {
    }

    public record ContinueLearningDto(long courseId, String courseTitle, String chapterTitle,
                                      long lessonId, String lessonTitle, double progress,
                                      int lastPositionSeconds) {
    }

    public record TodoDto(long id, String title, String type, String courseTitle,
                          String deadlineText, long deadlineAtMillis, boolean urgent,
                          String description, Long courseId, Long lessonId) {
    }

    public record HomeDto(int unreadCount, StatsDto stats, ContinueLearningDto continueLearning,
                          List<TodoDto> todos, List<SocialDtos.AnnouncementDto> announcements,
                          List<CourseDtos.RecommendationDto> recommendations) {
    }

    // ---------------- 学情 ----------------
    public record DailyPointDto(String label, int minutes) {
    }

    public record CourseProgressDto(long courseId, String courseTitle, int progressPercent,
                                    String lastStudiedText) {
    }

    public record PeriodSummaryDto(String period, int studyMinutes, int activeDays,
                                   int tasksCompleted, int tasksTotal, int attendancePresent,
                                   int attendanceTotal, int averageScore,
                                   List<DailyPointDto> dailyDurations,
                                   List<CourseProgressDto> courseProgress, int wrongCount,
                                   boolean hasEnoughData) {
    }

    public record DayCellDto(String dateKey, String dateLabel, int recordCount, int totalMinutes) {
    }

    public record MonthCellDto(String monthKey, String label, int recordCount, int totalMinutes) {
    }

    public record BarPointDto(String label, String rangeLabel, int minutes,
                              List<String> dateKeys) {
    }

    public record CourseShareDto(long courseId, String courseTitle, int minutes) {
    }

    public record SessionRecordDto(long id, String dateKey, String dateLabel, long courseId,
                                   String courseTitle, long lessonId, String lessonTitle,
                                   int durationMinutes, String timeRange) {
    }

    public record CourseOptionDto(long id, String title) {
    }

    public record FootprintDto(int totalMinutes, int activeDays, List<DayCellDto> dayCells,
                               List<MonthCellDto> monthCells, List<BarPointDto> dailyBars,
                               List<BarPointDto> weeklyBars, List<CourseShareDto> courseShares,
                               List<SessionRecordDto> sessions,
                               List<CourseOptionDto> courseOptions) {
    }

    public record ChapterProgressDto(long chapterId, String title, int completedLessons,
                                     int totalLessons, long firstLessonId) {
    }

    public record TaskItemDto(long id, String title, String status, String deadlineText) {
    }

    public record ScoreTrendDto(String label, int score) {
    }

    public record KnowledgeMasteryDto(String tag, int accuracyPercent, int wrongCount) {
    }

    public record UnfinishedLessonDto(long lessonId, String chapterTitle, String lessonTitle,
                                      int progressPercent) {
    }

    public record CourseAnalyticsDto(long courseId, String courseTitle, String teacher,
                                     String period, int overallProgressPercent,
                                     List<ChapterProgressDto> chapters, List<TaskItemDto> tasks,
                                     int studyMinutes, int attendanceRatePercent,
                                     List<ScoreTrendDto> scoreTrend,
                                     List<UnfinishedLessonDto> unfinishedLessons,
                                     List<KnowledgeMasteryDto> knowledgeMastery) {
    }

    // ---------------- 个人中心 ----------------
    public record ProfileDto(String nickname, String realName, String school, String major,
                             String studentNumber, String email, String roleLabel,
                             String avatarUrl) {
    }

    public record UpdateProfileRequest(String nickname, String realName, String school,
                                       String major, String studentNumber, String avatarUrl) {
    }

    public record InterestDto(long id, String name) {
    }

    public record InterestListDto(List<InterestDto> items) {
    }

    public record UpdateInterestsRequest(List<Long> categoryIds) {
    }

    public record FavoriteDto(long id, long courseId, String courseTitle, String title,
                              String summary, String updatedAt, boolean withdrawn) {
    }

    public record FavoriteListDto(List<FavoriteDto> items) {
    }

    /**
     * 新增收藏请求。
     *
     * <p>title / summary 可为空：为空时由服务端取课程标题与简介填充，
     * 避免客户端传什么就存什么导致收藏列表出现空白标题。</p>
     */
    public record AddFavoriteRequest(Long courseId, String title, String summary) {
    }

    public record NoteDto(long id, long courseId, String courseTitle, Long lessonId,
                          String lessonTitle, String content, String updatedAt,
                          boolean withdrawn) {
    }

    public record NoteListDto(List<NoteDto> items) {
    }

    public record SaveNoteRequest(Long courseId, Long lessonId, String content) {
    }

    public record PostDto(long id, long courseId, String courseTitle, String title, String summary,
                          String content, String updatedAt, boolean withdrawn) {
    }

    public record PostListDto(List<PostDto> items) {
    }

    public record LearningRecordDto(long id, String courseTitle, String lessonTitle,
                                    String studiedAt) {
    }

    public record LearningRecordListDto(List<LearningRecordDto> items) {
    }

    // ---------------- 直播 ----------------
    public record LiveSessionDto(long id, long courseId, String title, String courseTitle,
                                 String teacher, String startTime, String status,
                                 String streamUrl, String scheduledStart) {
    }

    public record LiveSessionListDto(List<LiveSessionDto> items) {
    }

    // ---------------- AI ----------------
    public record AiChatRequest(Long courseId, Long lessonId, Long conversationId, String message) {
    }

    public record AiChatResponse(long conversationId, String answer, boolean configured) {
    }

    public record AiMessageDto(String role, String content, String createdAt) {
    }

    public record AiConversationDto(long id, Long courseId, Long lessonId, String title,
                                    List<AiMessageDto> messages) {
    }

    /** 章节整体 AI 总结（cached 表示是否命中缓存）。 */
    public record AiChapterSummaryResponse(long chapterId, String content, boolean cached) {
    }

    /** 视频某时间段 AI 知识点（segmentStart/End 为匹配的分片时间范围）。 */
    public record AiVideoKnowledgeResponse(long videoId, int positionSeconds,
                                           int segmentStart, int segmentEnd,
                                           String content, boolean cached) {
    }

    /** 错题 AI 错因分析（cached 表示是否命中缓存）。 */
    public record AiWrongAnalysisResponse(long questionId, String content, boolean cached) {
    }
}
