package com.zhixing.smartlearning.live.dto;

import com.zhixing.smartlearning.live.entity.LiveMessage;
import com.zhixing.smartlearning.live.util.TimeUtil;

/**
 * 直播弹幕消息响应体（同时作为 WebSocket 广播 JSON 结构）。
 * type 固定为 CHAT，客户端据此区分弹幕、在线人数与连麦事件。
 */
public record LiveMessageResponse(
        String type,
        Long id,
        String roomId,
        Long userId,
        String author,
        String role,
        String content,
        String createTime
) {

    public static LiveMessageResponse from(LiveMessage message) {
        return new LiveMessageResponse(
                "CHAT",
                message.getId(),
                message.getRoomId(),
                message.getUserId(),
                message.getUserName(),
                message.getRole(),
                message.getContent(),
                TimeUtil.formatUtc(message.getCreateTime())
        );
    }
}
