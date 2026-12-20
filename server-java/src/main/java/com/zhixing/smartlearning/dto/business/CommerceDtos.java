package com.zhixing.smartlearning.dto.business;

import java.util.List;

/**
 * 课程电商化（订阅 / 订单 / 评价）与社区种草笔记 DTO。
 */
public final class CommerceDtos {

    private CommerceDtos() {
    }

    // ---------------- 订阅 ----------------
    public record SubscribeRequest(Long courseId) {
    }

    // ---------------- 订单 ----------------
    public record CreateOrderResponse(long orderId, String orderNo, java.math.BigDecimal price) {
    }

    public record PayOrderRequest(String orderNo) {
    }

    public record OrderDto(long id, String orderNo, long courseId, String courseTitle,
                           String coverImg, java.math.BigDecimal price, String orderStatus,
                           String orderTime) {
    }

    public record OrderListDto(List<OrderDto> items) {
    }

    // ---------------- 评价 ----------------
    public record ReviewRequest(Long courseId, Integer starScore, String content, String imgUrl) {
    }

    public record ReviewDto(long id, String studentName, int starScore, String content,
                            String imgUrl, String createTime) {
    }

    public record ReviewListDto(List<ReviewDto> items) {
    }

    // ---------------- 种草笔记 ----------------
    public record NotePublishRequest(Long courseId, String content, String imgUrl) {
    }

    public record NoteCommentRequest(String content, String imgUrl) {
    }

    public record NoteDto(long id, String studentName, Long courseId, String courseTitle,
                          String content, String imgUrl, int likeCount, boolean liked,
                          String createTime) {
    }

    public record NoteListDto(List<NoteDto> items) {
    }

    public record NoteCommentDto(long id, String studentName, String content, String imgUrl,
                                 String createTime) {
    }

    public record NoteDetailDto(NoteDto note, List<NoteCommentDto> comments) {
    }

    public record NoteLikeResponse(boolean liked, int likeCount) {
    }

    // ---------------- 推荐流 ----------------
    /** 混合推荐流条目：type = course | note，只填对应类型的数据。 */
    public record RecommendFeedItemDto(String type, CourseDtos.CourseDto course,
                                       NoteDto note, String reason) {
    }

    public record RecommendFeedDto(List<RecommendFeedItemDto> items) {
    }
}
