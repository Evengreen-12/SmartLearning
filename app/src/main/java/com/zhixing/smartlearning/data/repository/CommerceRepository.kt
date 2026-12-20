package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.remote.CreateOrderDto
import com.zhixing.smartlearning.data.remote.StudyNoteCommentDto
import com.zhixing.smartlearning.data.remote.StudyNoteDetailDto
import com.zhixing.smartlearning.data.remote.StudyNoteDto
import com.zhixing.smartlearning.data.remote.StudyNoteLikeDto
import com.zhixing.smartlearning.data.remote.StudyNoteListDto
import com.zhixing.smartlearning.data.remote.NotePublishRequest
import com.zhixing.smartlearning.data.remote.OrderDto
import com.zhixing.smartlearning.data.remote.OrderListDto
import com.zhixing.smartlearning.data.remote.PayOrderRequest
import com.zhixing.smartlearning.data.remote.RecommendFeedDto
import com.zhixing.smartlearning.data.remote.ReviewDto
import com.zhixing.smartlearning.data.remote.ReviewListDto
import com.zhixing.smartlearning.data.remote.ReviewRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId

/**
 * 课程电商化（订阅 / 订单 / 评价）与社区种草笔记仓库。
 */
object CommerceRepository {

    private val api get() = StudentServiceLocator.api

    suspend fun subscribe(courseId: String) =
        apiCall { api.subscribe(courseId.toRemoteId()) }

    suspend fun unsubscribe(courseId: String) =
        apiCall { api.unsubscribe(courseId.toRemoteId()) }

    suspend fun createOrder(courseId: String): CreateOrderDto =
        apiCall { api.createOrder(courseId.toRemoteId()) }

    suspend fun payOrder(orderNo: String) =
        apiCall { api.payOrder(PayOrderRequest(orderNo)) }

    suspend fun getOrders(): List<OrderDto> =
        apiCall { api.orders() }.items

    suspend fun getReviews(courseId: String): List<ReviewDto> =
        apiCall { api.reviews(courseId.toRemoteId()) }.items

    suspend fun submitReview(courseId: String, starScore: Int, content: String) =
        apiCall { api.submitReview(courseId.toRemoteId(), ReviewRequest(courseId.toRemoteId(), starScore, content, null)) }

    suspend fun publishNote(courseId: String?, content: String, imgUrl: String?): StudyNoteDto =
        apiCall { api.publishNote(NotePublishRequest(courseId?.toLongOrNull(), content, imgUrl)) }

    suspend fun getNotes(): List<StudyNoteDto> =
        apiCall { api.noteList() }.items

    suspend fun getNoteDetail(noteId: String): StudyNoteDetailDto =
        apiCall { api.noteDetail(noteId.toRemoteId()) }

    suspend fun likeNote(noteId: String): StudyNoteLikeDto =
        apiCall { api.likeNote(noteId.toRemoteId()) }

    suspend fun unlikeNote(noteId: String): StudyNoteLikeDto =
        apiCall { api.unlikeNote(noteId.toRemoteId()) }

    suspend fun commentNote(noteId: String, content: String): StudyNoteCommentDto =
        apiCall { api.commentNote(noteId.toRemoteId(),
            com.zhixing.smartlearning.data.remote.StudyNoteCommentRequest(content, null)) }

    suspend fun getRecommendFeed(): RecommendFeedDto =
        apiCall { api.recommendFeed() }
}
