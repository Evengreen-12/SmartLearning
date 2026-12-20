package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.dao.CommerceDao;
import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.CommerceDtos;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.util.TimeUtil;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 课程电商化（订阅 / 订单 / 评价）与社区种草笔记服务。
 *
 * <p>权限模型：</p>
 * <ul>
 *   <li>免费课程：订阅 → 同时写入 course_enrollments（直接获得观看权限）；</li>
 *   <li>付费课程：订阅仅关注（无观看权限）；需下单支付成功后才写入 course_enrollments；</li>
 *   <li>只有已订阅 / 已购买的课程才能发布评价。</li>
 * </ul>
 */
public final class CommerceService {

    private CommerceService() {
    }

    // ------------------------------------------------------------------
    // 订阅
    // ------------------------------------------------------------------

    public static CourseDtos.MessageDto subscribe(long studentId, long courseId) {
        return Tx.inTransaction(connection -> {
            CourseDao.CourseRow course = CourseDao.findCourse(connection, courseId);
            if (course == null) {
                throw ApiException.courseNotFound();
            }
            CommerceDao.subscribe(connection, studentId, courseId);
            boolean free = course.courseType() == null || "free".equals(course.courseType());
            if (free) {
                // 免费课程订阅即获得观看权限
                CourseDao.enroll(connection, courseId, studentId);
            }
            return new CourseDtos.MessageDto("订阅成功");
        });
    }

    public static CourseDtos.MessageDto unsubscribe(long studentId, long courseId) {
        return Tx.inTransaction(connection -> {
            CommerceDao.unsubscribe(connection, studentId, courseId);
            return new CourseDtos.MessageDto("已取消订阅");
        });
    }

    // ------------------------------------------------------------------
    // 订单
    // ------------------------------------------------------------------

    public static CommerceDtos.CreateOrderResponse createOrder(long studentId, long courseId) {
        return Tx.inTransaction(connection -> {
            CourseDao.CourseRow course = CourseDao.findCourse(connection, courseId);
            if (course == null) {
                throw ApiException.courseNotFound();
            }
            if (course.courseType() == null || !"paid".equals(course.courseType())) {
                throw ApiException.validation("免费课程无需购买，直接订阅即可");
            }
            if (CourseDao.isEnrolled(connection, courseId, studentId)) {
                throw ApiException.validation("你已购买该课程，无需重复下单");
            }
            String orderNo = "SL" + System.currentTimeMillis()
                    + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            long orderId = CommerceDao.createOrder(connection, studentId, courseId,
                    course.price(), orderNo);
            return new CommerceDtos.CreateOrderResponse(orderId, orderNo, course.price());
        });
    }

    /** 模拟支付回调：更新订单状态为已完成，赋予观看权限并自动订阅。 */
    public static CourseDtos.MessageDto payOrder(long studentId, String orderNo) {
        return Tx.inTransaction(connection -> {
            if (!CommerceDao.payOrder(connection, studentId, orderNo)) {
                throw ApiException.validation("订单不存在或已处理");
            }
            long courseId = resolveOrderCourse(connection, studentId, orderNo);
            CourseDao.enroll(connection, courseId, studentId);
            CommerceDao.subscribe(connection, studentId, courseId);
            return new CourseDtos.MessageDto("支付成功");
        });
    }

    private static long resolveOrderCourse(java.sql.Connection connection, long studentId,
                                           String orderNo) throws java.sql.SQLException {
        for (CommerceDao.OrderRow row : CommerceDao.listOrders(connection, studentId)) {
            if (orderNo.equals(row.orderNo())) {
                return row.courseId();
            }
        }
        throw ApiException.validation("订单不存在");
    }

    public static CommerceDtos.OrderListDto listOrders(long studentId) {
        return Tx.query(connection -> {
            List<CommerceDtos.OrderDto> items = new ArrayList<>();
            for (CommerceDao.OrderRow row : CommerceDao.listOrders(connection, studentId)) {
                items.add(new CommerceDtos.OrderDto(row.id(), row.orderNo(), row.courseId(),
                        row.courseTitle(), row.coverImg(), row.price(), row.orderStatus(),
                        row.orderTime() == null ? "" : TimeUtil.toIso(row.orderTime())));
            }
            return new CommerceDtos.OrderListDto(items);
        });
    }

    // ------------------------------------------------------------------
    // 评价
    // ------------------------------------------------------------------

    public static CourseDtos.MessageDto submitReview(long studentId,
                                                     CommerceDtos.ReviewRequest request) {
        if (request == null || request.courseId() == null) {
            throw ApiException.validation("缺少课程参数");
        }
        int star = request.starScore() == null ? 5 : request.starScore();
        if (star < 1 || star > 5) {
            throw ApiException.validation("评分需在 1~5 星之间");
        }
        return Tx.inTransaction(connection -> {
            CourseDao.CourseRow course = CourseDao.findCourse(connection, request.courseId());
            if (course == null) {
                throw ApiException.courseNotFound();
            }
            boolean enrolled = CourseDao.isEnrolled(connection, request.courseId(), studentId);
            boolean subscribed = CommerceDao.isSubscribed(connection, studentId, request.courseId());
            if (!enrolled && !subscribed) {
                throw ApiException.forbidden("订阅或购买课程后才能发布评价");
            }
            CommerceDao.insertReview(connection, studentId, request.courseId(), star,
                    request.content(), request.imgUrl());
            return new CourseDtos.MessageDto("评价已发布");
        });
    }

    public static CommerceDtos.ReviewListDto listReviews(long courseId) {
        return Tx.query(connection -> {
            List<CommerceDtos.ReviewDto> items = new ArrayList<>();
            for (CommerceDao.ReviewRow row : CommerceDao.listReviews(connection, courseId)) {
                items.add(new CommerceDtos.ReviewDto(row.id(), row.studentName(), row.starScore(),
                        row.content(), row.imgUrl(),
                        row.createTime() == null ? "" : TimeUtil.toIso(row.createTime())));
            }
            return new CommerceDtos.ReviewListDto(items);
        });
    }

    // ------------------------------------------------------------------
    // 种草笔记
    // ------------------------------------------------------------------

    public static CommerceDtos.NoteDto publishNote(long studentId,
                                                   CommerceDtos.NotePublishRequest request) {
        if (request == null || request.content() == null || request.content().isBlank()) {
            throw ApiException.validation("请填写学习心得");
        }
        if (request.content().length() > 5000) {
            throw ApiException.validation("心得内容过长");
        }
        return Tx.inTransaction(connection -> {
            long noteId = CommerceDao.insertNote(connection, studentId, request.courseId(),
                    request.content().trim(), request.imgUrl());
            return toNoteDto(CommerceDao.findNote(connection, noteId), studentId);
        });
    }

    public static CommerceDtos.NoteListDto listNotes(long studentId, int limit) {
        return Tx.query(connection -> {
            List<CommerceDtos.NoteDto> items = new ArrayList<>();
            for (CommerceDao.NoteRow row : CommerceDao.listNotes(connection, Math.min(50, limit))) {
                items.add(toNoteDto(row, studentId));
            }
            return new CommerceDtos.NoteListDto(items);
        });
    }

    public static CommerceDtos.NoteDetailDto noteDetail(long studentId, long noteId) {
        return Tx.query(connection -> {
            CommerceDao.NoteRow note = CommerceDao.findNote(connection, noteId);
            if (note == null) {
                throw ApiException.notFound();
            }
            List<CommerceDtos.NoteCommentDto> comments = new ArrayList<>();
            for (CommerceDao.CommentRow row : CommerceDao.listComments(connection, noteId)) {
                comments.add(new CommerceDtos.NoteCommentDto(row.id(), row.studentName(),
                        row.content(), row.imgUrl(),
                        row.createTime() == null ? "" : TimeUtil.toIso(row.createTime())));
            }
            return new CommerceDtos.NoteDetailDto(toNoteDto(note, studentId), comments);
        });
    }

    public static CommerceDtos.NoteLikeResponse likeNote(long studentId, long noteId,
                                                         boolean like) {
        return Tx.inTransaction(connection -> {
            boolean changed = like
                    ? CommerceDao.likeNote(connection, studentId, noteId)
                    : CommerceDao.unlikeNote(connection, studentId, noteId);
            CommerceDao.NoteRow note = CommerceDao.findNote(connection, noteId);
            return new CommerceDtos.NoteLikeResponse(
                    CommerceDao.isLiked(connection, studentId, noteId),
                    note == null ? 0 : note.likeCount());
        });
    }

    public static CommerceDtos.NoteCommentDto commentNote(long studentId, long noteId,
                                                          CommerceDtos.NoteCommentRequest request) {
        if (request == null || request.content() == null || request.content().isBlank()) {
            throw ApiException.validation("评论内容不能为空");
        }
        return Tx.inTransaction(connection -> {
            CommerceDao.insertComment(connection, studentId, noteId, request.content().trim(),
                    request.imgUrl());
            return new CommerceDtos.NoteCommentDto(0,
                    CommerceDao.findStudentName(connection, studentId), request.content().trim(),
                    request.imgUrl(), TimeUtil.toIso(TimeUtil.utcNow()));
        });
    }

    // ------------------------------------------------------------------
    // 推荐流（课程 + 笔记混合）
    // ------------------------------------------------------------------

    public static CommerceDtos.RecommendFeedDto recommendFeed(long studentId) {
        List<CommerceDtos.RecommendFeedItemDto> items = new ArrayList<>();
        List<CourseDtos.RecommendationDto> recs =
                RecommendationService.listRecommendationDtos(studentId);

        // 1. 课程：复用协同过滤推荐（不足时热门兜底），补齐电商字段
        Tx.query(connection -> {
            java.util.Set<Long> enrolled = CourseDao.enrolledCourseIds(connection, studentId);
            java.util.Set<Long> subscribed = CourseDao.subscribedCourseIds(connection, studentId);
            for (CourseDtos.RecommendationDto rec : recs) {
                CourseDao.CourseRow row = CourseDao.findCourse(connection, rec.id());
                if (row == null || !"published".equals(row.status())) {
                    continue;
                }
                CourseDtos.CourseDto course = CourseService.toCourseDto(row,
                        enrolled.contains(row.id()), subscribed.contains(row.id()));
                items.add(new CommerceDtos.RecommendFeedItemDto("course", course, null,
                        rec.reason()));
            }
            // 2. 笔记：热门笔记（按点赞数）
            for (CommerceDao.NoteRow row : CommerceDao.listNotes(connection, 6)) {
                items.add(new CommerceDtos.RecommendFeedItemDto("note", null,
                        toNoteDto(row, studentId), "热门学习笔记"));
            }
            return null;
        });
        return new CommerceDtos.RecommendFeedDto(items);
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    private static CommerceDtos.NoteDto toNoteDto(CommerceDao.NoteRow row, long studentId) {
        boolean liked = Tx.query(connection -> CommerceDao.isLiked(connection, studentId, row.id()));
        return new CommerceDtos.NoteDto(row.id(), row.studentName(), row.courseId(),
                row.courseTitle(), row.content(), row.imgUrl(), row.likeCount(), liked,
                row.createTime() == null ? "" : TimeUtil.toIso(row.createTime()));
    }
}
