package com.zhixing.smartlearning.live.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhixing.smartlearning.live.dto.LiveMessageResponse;
import com.zhixing.smartlearning.live.entity.LiveMessage;
import com.zhixing.smartlearning.live.entity.LiveRoom;
import com.zhixing.smartlearning.live.mapper.LiveMessageMapper;
import com.zhixing.smartlearning.live.security.AuthUser;
import com.zhixing.smartlearning.live.util.TimeUtil;
import com.zhixing.smartlearning.live.ws.LiveWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 直播弹幕服务：历史查询、发送落库与 WebSocket 广播。 */
@Service
@RequiredArgsConstructor
public class LiveMessageService {

    private final LiveMessageMapper liveMessageMapper;
    private final LiveRoomService liveRoomService;
    private final CoursePermissionService coursePermissionService;
    private final LiveWebSocketHandler liveWebSocketHandler;

    /** 查询历史弹幕（按 id 升序，afterId 用于增量拉取）。 */
    public List<LiveMessageResponse> listMessages(AuthUser user, String roomId, Long afterId, int limit) {
        LiveRoom room = liveRoomService.findRoomByRoomId(roomId);
        coursePermissionService.requireRoomAccess(user, room);
        int size = Math.min(Math.max(limit, 1), 200);
        LambdaQueryWrapper<LiveMessage> query = new LambdaQueryWrapper<>();
        query.eq(LiveMessage::getRoomId, room.getRoomId());
        if (afterId != null && afterId > 0) {
            query.gt(LiveMessage::getId, afterId);
        }
        query.orderByAsc(LiveMessage::getId).last("LIMIT " + size);
        return liveMessageMapper.selectList(query).stream()
                .map(LiveMessageResponse::from)
                .toList();
    }

    /** 发送弹幕：校验直播间访问权限 → 落库 → WebSocket 广播给同房间所有在线用户。 */
    @Transactional
    public LiveMessageResponse sendMessage(AuthUser user, String roomId, String content) {
        LiveRoom room = liveRoomService.findRoomByRoomId(roomId);
        coursePermissionService.requireRoomAccess(user, room);
        String trimmed = content == null ? "" : content.trim();
        if (trimmed.isEmpty()) {
            throw com.zhixing.smartlearning.live.common.ApiException.badRequest("弹幕内容不能为空");
        }
        if (trimmed.length() > 300) {
            throw com.zhixing.smartlearning.live.common.ApiException.badRequest("弹幕内容不能超过 300 个字符");
        }
        LiveMessage message = new LiveMessage();
        message.setRoomId(room.getRoomId());
        message.setUserId(user.id());
        message.setUserName(user.displayName() != null && !user.displayName().isBlank()
                ? user.displayName() : user.username());
        message.setRole(user.role());
        message.setContent(trimmed);
        message.setCreateTime(TimeUtil.nowUtc());
        liveMessageMapper.insert(message);

        LiveMessageResponse response = LiveMessageResponse.from(message);
        liveWebSocketHandler.broadcast(room.getRoomId(), response);
        return response;
    }
}
