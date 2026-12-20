package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.dao.DiscussionDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.dto.business.SocialDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.util.TimeUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 课程讨论、回复、点赞与公告业务（发帖/回复均校验课程成员身份）。
 */
public final class SocialService {

    private SocialService() {
    }

    private static final List<String> CATEGORIES = List.of("提问", "分享", "讨论");

    public static List<SocialDtos.DiscussionDto> listDiscussions(long courseId, long userId,
                                                                 String role, String category,
                                                                 String keyword, String sort) {
        return Tx.query(connection -> {
            DiscussionDao.requireCourseMember(connection, courseId, userId, role);
            List<SocialDtos.DiscussionDto> result = new ArrayList<>();
            for (DiscussionDao.DiscussionRow row : DiscussionDao.listDiscussions(connection,
                    courseId, userId, category, keyword, "hot".equalsIgnoreCase(sort))) {
                result.add(toDto(row, userId));
            }
            return result;
        });
    }

    public static SocialDtos.DiscussionDto getDiscussion(long courseId, long discussionId,
                                                         long userId, String role) {
        return Tx.query(connection -> {
            DiscussionDao.requireCourseMember(connection, courseId, userId, role);
            DiscussionDao.DiscussionRow row = DiscussionDao.findDiscussion(connection,
                    discussionId, userId);
            if (row == null || row.courseId() != courseId) {
                throw ApiException.notFound();
            }
            return toDto(row, userId);
        });
    }

    public static SocialDtos.DiscussionDto createDiscussion(long userId, String role,
                                                            SocialDtos.CreateDiscussionRequest request) {
        if (request == null || request.courseId() == null) {
            throw ApiException.validation("缺少课程参数");
        }
        String content = request.content() == null ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw ApiException.validation("讨论内容不能为空");
        }
        if (content.length() > 2000) {
            throw ApiException.validation("讨论内容不能超过 2000 字");
        }
        String category = request.category() == null ? "讨论" : request.category().trim();
        if (!CATEGORIES.contains(category)) {
            category = "讨论";
        }
        final String finalCategory = category;
        final String finalContent = content;
        return Tx.inTransaction(connection -> {
            DiscussionDao.requireCourseMember(connection, request.courseId(), userId, role);
            long id = DiscussionDao.createDiscussion(connection, request.courseId(), userId,
                    finalCategory, finalContent);
            DiscussionDao.DiscussionRow row = DiscussionDao.findDiscussion(connection, id, userId);
            return toDto(row, userId);
        });
    }

    public static CourseDtos.MessageDto deleteDiscussion(long discussionId, long courseId,
                                                         long userId, String role) {
        return Tx.inTransaction(connection -> {
            DiscussionDao.requireCourseMember(connection, courseId, userId, role);
            DiscussionDao.softDeleteDiscussion(connection, discussionId, userId,
                    "teacher".equals(role));
            return new CourseDtos.MessageDto("已删除");
        });
    }

    public static List<SocialDtos.ReplyDto> listReplies(long courseId, long discussionId,
                                                        long userId, String role) {
        return Tx.query(connection -> {
            DiscussionDao.requireCourseMember(connection, courseId, userId, role);
            List<SocialDtos.ReplyDto> result = new ArrayList<>();
            for (DiscussionDao.ReplyRow row : DiscussionDao.listReplies(connection, discussionId)) {
                result.add(new SocialDtos.ReplyDto(row.id(), row.discussionId(),
                        new SocialDtos.AuthorDto(row.authorId(), row.authorName(),
                                row.authorAvatar()),
                        TimeUtil.toRelativeText(row.createdAt()), row.content(), row.likeCount(),
                        row.authorId() == userId));
            }
            return result;
        });
    }

    public static SocialDtos.ReplyDto createReply(long courseId, long discussionId, long userId,
                                                  String role, SocialDtos.CreateReplyRequest request) {
        String content = request == null || request.content() == null
                ? "" : request.content().trim();
        if (content.isEmpty()) {
            throw ApiException.validation("回复内容不能为空");
        }
        if (content.length() > 1000) {
            throw ApiException.validation("回复内容不能超过 1000 字");
        }
        return Tx.inTransaction(connection -> {
            DiscussionDao.requireCourseMember(connection, courseId, userId, role);
            DiscussionDao.DiscussionRow discussion = DiscussionDao.findDiscussion(connection,
                    discussionId, userId);
            if (discussion == null) {
                throw ApiException.notFound();
            }
            long id = DiscussionDao.createReply(connection, discussionId, userId, content);
            for (DiscussionDao.ReplyRow row : DiscussionDao.listReplies(connection, discussionId)) {
                if (row.id() == id) {
                    return new SocialDtos.ReplyDto(row.id(), row.discussionId(),
                            new SocialDtos.AuthorDto(row.authorId(), row.authorName(),
                                    row.authorAvatar()),
                            TimeUtil.toRelativeText(row.createdAt()), row.content(),
                            row.likeCount(), true);
                }
            }
            throw ApiException.internal();
        });
    }

    public static CourseDtos.MessageDto deleteReply(long replyId, long courseId, long userId,
                                                    String role) {
        return Tx.inTransaction(connection -> {
            DiscussionDao.requireCourseMember(connection, courseId, userId, role);
            DiscussionDao.softDeleteReply(connection, replyId, userId, "teacher".equals(role));
            return new CourseDtos.MessageDto("已删除");
        });
    }

    public static SocialDtos.LikeDto likeDiscussion(long courseId, long discussionId, long userId,
                                                    String role) {
        return Tx.inTransaction(connection -> {
            DiscussionDao.requireCourseMember(connection, courseId, userId, role);
            DiscussionDao.LikeResult result = DiscussionDao.toggleLike(connection, discussionId,
                    userId);
            return new SocialDtos.LikeDto(result.likeCount(), result.liked());
        });
    }

    public static List<SocialDtos.AnnouncementDto> listAnnouncements(long studentId) {
        return Tx.query(connection -> {
            List<SocialDtos.AnnouncementDto> result = new ArrayList<>();
            for (DiscussionDao.AnnouncementRow row : DiscussionDao.listAnnouncements(connection,
                    studentId)) {
                result.add(toAnnouncementDto(row));
            }
            return result;
        });
    }

    public static SocialDtos.AnnouncementDto getAnnouncement(long announcementId, long studentId) {
        return Tx.query(connection -> {
            DiscussionDao.AnnouncementRow row = DiscussionDao.findAnnouncement(connection,
                    announcementId, studentId);
            if (row == null) {
                throw ApiException.notFound();
            }
            return toAnnouncementDto(row);
        });
    }

    public static SocialDtos.AnnouncementDto toAnnouncementDto(DiscussionDao.AnnouncementRow row) {
        return new SocialDtos.AnnouncementDto(row.id(), row.title(),
                TimeUtil.toDateText(row.publishedAt()), row.content(), row.courseId(),
                row.courseTitle());
    }

    private static SocialDtos.DiscussionDto toDto(DiscussionDao.DiscussionRow row, long viewerId) {
        return new SocialDtos.DiscussionDto(row.id(), row.courseId(),
                new SocialDtos.AuthorDto(row.authorId(), row.authorName(), row.authorAvatar()),
                TimeUtil.toRelativeText(row.createdAt()), row.content(), row.replyCount(),
                row.likeCount(), row.category(), row.liked(), row.authorId() == viewerId);
    }
}
