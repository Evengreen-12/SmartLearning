package com.zhixing.smartlearning.live.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.dto.LiveCohostResponse;
import com.zhixing.smartlearning.live.entity.LiveCohostRequest;
import com.zhixing.smartlearning.live.entity.LiveRoom;
import com.zhixing.smartlearning.live.mapper.LiveCohostRequestMapper;
import com.zhixing.smartlearning.live.mapper.LiveRoomMapper;
import com.zhixing.smartlearning.live.security.AuthUser;
import com.zhixing.smartlearning.live.util.TimeUtil;
import com.zhixing.smartlearning.live.ws.LiveWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 直播连麦服务：
 * - 学生申请上麦（同一房间可多人同时连麦，每人一条记录，重复申请幂等）；
 * - 教师审批（approve / reject），教师或本人可结束连麦；
 * - 每次状态变化通过 WebSocket 广播 COHOST 事件，教师端与学生端据此更新界面；
 * - 连麦流ID固定为 {roomId}_cohost_{userId}，学生推流、教师拉流。
 */
@Service
@RequiredArgsConstructor
public class LiveCohostService {

    private final LiveCohostRequestMapper cohostMapper;
    private final LiveRoomMapper liveRoomMapper;
    private final CoursePermissionService coursePermissionService;
    private final LiveWebSocketHandler liveWebSocketHandler;

    public static String streamIdOf(String roomId, Long userId) {
        return roomId + "_cohost_" + userId;
    }

    /** 该学生在当前直播间是否有已通过的连麦（用于 Token 推流权限判定）。 */
    public boolean hasApproved(String roomId, Long userId) {
        if (roomId == null || userId == null) {
            return false;
        }
        Long count = cohostMapper.selectCount(new LambdaQueryWrapper<LiveCohostRequest>()
                .eq(LiveCohostRequest::getRoomId, roomId)
                .eq(LiveCohostRequest::getUserId, userId)
                .eq(LiveCohostRequest::getStatus, LiveCohostRequest.STATUS_APPROVED));
        return count != null && count > 0;
    }

    /** 学生申请连麦：已有待审批记录时直接返回该记录（幂等）；已接通时提示无需重复申请。 */
    @Transactional
    public LiveCohostResponse apply(AuthUser user, String roomId) {
        LiveRoom room = findRoom(roomId);
        coursePermissionService.requireRoomAccess(user, room);
        if (!user.isStudent()) {
            throw ApiException.forbidden("仅学生可以申请连麦");
        }
        if (room.getStatus() == null || room.getStatus() != 1) {
            throw ApiException.badRequest("直播未开始或已结束，无法申请连麦");
        }
        LiveCohostRequest existing = cohostMapper.selectOne(new LambdaQueryWrapper<LiveCohostRequest>()
                .eq(LiveCohostRequest::getRoomId, room.getRoomId())
                .eq(LiveCohostRequest::getUserId, user.id())
                .in(LiveCohostRequest::getStatus,
                        List.of(LiveCohostRequest.STATUS_PENDING, LiveCohostRequest.STATUS_APPROVED))
                .orderByDesc(LiveCohostRequest::getId)
                .last("LIMIT 1"));
        if (existing != null) {
            if (LiveCohostRequest.STATUS_APPROVED.equals(existing.getStatus())) {
                throw ApiException.badRequest("你已在连麦中");
            }
            return LiveCohostResponse.of(existing, "apply");
        }

        LiveCohostRequest request = new LiveCohostRequest();
        request.setRoomId(room.getRoomId());
        request.setUserId(user.id());
        request.setUserName(displayName(user));
        request.setStreamId(streamIdOf(room.getRoomId(), user.id()));
        request.setStatus(LiveCohostRequest.STATUS_PENDING);
        request.setCreateTime(TimeUtil.nowUtc());
        request.setUpdateTime(TimeUtil.nowUtc());
        cohostMapper.insert(request);

        LiveCohostResponse response = LiveCohostResponse.of(request, "apply");
        liveWebSocketHandler.broadcast(room.getRoomId(), response);
        return response;
    }

    /** 连麦列表：教师看到该房间全部待审批与已接通记录；学生只看到自己的记录。 */
    public List<LiveCohostResponse> list(AuthUser user, String roomId) {
        LiveRoom room = findRoom(roomId);
        coursePermissionService.requireRoomAccess(user, room);
        LambdaQueryWrapper<LiveCohostRequest> query = new LambdaQueryWrapper<>();
        query.eq(LiveCohostRequest::getRoomId, room.getRoomId());
        if (user.isTeacher() && Objects.equals(room.getTeacherId(), user.id())) {
            query.in(LiveCohostRequest::getStatus,
                    List.of(LiveCohostRequest.STATUS_PENDING, LiveCohostRequest.STATUS_APPROVED));
        } else if (user.isStudent()) {
            query.eq(LiveCohostRequest::getUserId, user.id())
                    .in(LiveCohostRequest::getStatus,
                            List.of(LiveCohostRequest.STATUS_PENDING,
                                    LiveCohostRequest.STATUS_APPROVED,
                                    LiveCohostRequest.STATUS_REJECTED));
        } else {
            throw ApiException.forbidden("无权查看连麦列表");
        }
        query.orderByDesc(LiveCohostRequest::getId).last("LIMIT 50");
        return cohostMapper.selectList(query).stream()
                .map(request -> LiveCohostResponse.of(request, "sync"))
                .toList();
    }

    /** 教师同意连麦。 */
    @Transactional
    public LiveCohostResponse approve(AuthUser user, String roomId, Long requestId) {
        return transit(user, roomId, requestId, LiveCohostRequest.STATUS_APPROVED, "approved");
    }

    /** 教师拒绝连麦。 */
    @Transactional
    public LiveCohostResponse reject(AuthUser user, String roomId, Long requestId) {
        return transit(user, roomId, requestId, LiveCohostRequest.STATUS_REJECTED, "rejected");
    }

    /** 结束连麦：教师可结束任意一条，学生只能结束自己那条。 */
    @Transactional
    public LiveCohostResponse end(AuthUser user, String roomId, Long requestId) {
        LiveRoom room = findRoom(roomId);
        coursePermissionService.requireRoomAccess(user, room);
        LiveCohostRequest request = requireRequest(room.getRoomId(), requestId);
        boolean isOwnerTeacher = user.isTeacher() && Objects.equals(room.getTeacherId(), user.id());
        boolean isSelf = user.isStudent() && Objects.equals(request.getUserId(), user.id());
        if (!isOwnerTeacher && !isSelf) {
            throw ApiException.forbidden("无权结束该连麦");
        }
        return updateStatus(request, LiveCohostRequest.STATUS_ENDED, "ended");
    }

    private LiveCohostResponse transit(
            AuthUser user,
            String roomId,
            Long requestId,
            String targetStatus,
            String action
    ) {
        LiveRoom room = findRoom(roomId);
        coursePermissionService.requireRoomAccess(user, room);
        if (!user.isTeacher() || !Objects.equals(room.getTeacherId(), user.id())) {
            throw ApiException.forbidden("仅授课教师可以处理连麦申请");
        }
        if (room.getStatus() == null || room.getStatus() != 1) {
            throw ApiException.badRequest("直播未在进行中，无法处理连麦申请");
        }
        LiveCohostRequest request = requireRequest(room.getRoomId(), requestId);
        if (!LiveCohostRequest.STATUS_PENDING.equals(request.getStatus())) {
            throw ApiException.badRequest("该申请已处理，当前状态：" + request.getStatus());
        }
        return updateStatus(request, targetStatus, action);
    }

    private LiveCohostResponse updateStatus(LiveCohostRequest request, String status, String action) {
        request.setStatus(status);
        request.setUpdateTime(TimeUtil.nowUtc());
        cohostMapper.updateById(request);
        LiveCohostResponse response = LiveCohostResponse.of(request, action);
        liveWebSocketHandler.broadcast(request.getRoomId(), response);
        return response;
    }

    private LiveCohostRequest requireRequest(String roomId, Long requestId) {
        LiveCohostRequest request = cohostMapper.selectById(requestId);
        if (request == null || !Objects.equals(request.getRoomId(), roomId)) {
            throw ApiException.notFound("连麦申请不存在");
        }
        return request;
    }

    private LiveRoom findRoom(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            throw ApiException.badRequest("房间号不能为空");
        }
        LiveRoom room = liveRoomMapper.selectOne(
                new LambdaQueryWrapper<LiveRoom>().eq(LiveRoom::getRoomId, roomId.trim())
        );
        if (room == null) {
            throw ApiException.notFound("直播间不存在");
        }
        return room;
    }

    private String displayName(AuthUser user) {
        return user.displayName() != null && !user.displayName().isBlank()
                ? user.displayName() : user.username();
    }
}
