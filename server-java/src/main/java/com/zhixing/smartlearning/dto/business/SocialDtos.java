package com.zhixing.smartlearning.dto.business;

import java.util.List;

/**
 * 讨论 / 公告模块 DTO。
 */
public final class SocialDtos {

    private SocialDtos() {
    }

    public record AuthorDto(long id, String name, String avatarUrl) {
    }

    public record DiscussionDto(long id, long courseId, AuthorDto author, String createdAt,
                                String content, int replyCount, int likeCount, String category,
                                boolean liked, boolean mine) {
    }

    public record DiscussionListDto(List<DiscussionDto> items) {
    }

    public record CreateDiscussionRequest(Long courseId, String content, String category) {
    }

    public record ReplyDto(long id, long discussionId, AuthorDto author, String createdAt,
                           String content, int likeCount, boolean mine) {
    }

    public record ReplyListDto(List<ReplyDto> items) {
    }

    public record CreateReplyRequest(String content) {
    }

    public record LikeDto(int likeCount, boolean liked) {
    }

    public record AnnouncementDto(long id, String title, String publishedAt, String content,
                                  Long courseId, String courseTitle) {
    }

    public record AnnouncementListDto(List<AnnouncementDto> items) {
    }
}
