package com.zhixing.smartlearning.live.dto;

import com.zhixing.smartlearning.live.entity.LiveCohostRequest;
import com.zhixing.smartlearning.live.util.TimeUtil;

/**
 * 连麦申请响应体（同时作为 WebSocket 广播 JSON 结构）。
 * type 固定为 COHOST，action 说明本次事件：apply / approved / rejected / ended。
 */
public record LiveCohostResponse(
        String type,
        String action,
        Long requestId,
        String roomId,
        Long userId,
        String userName,
        String streamId,
        String status,
        String createTime,
        String updateTime
) {

    public static LiveCohostResponse of(LiveCohostRequest request, String action) {
        return new LiveCohostResponse(
                "COHOST",
                action,
                request.getId(),
                request.getRoomId(),
                request.getUserId(),
                request.getUserName(),
                request.getStreamId(),
                request.getStatus(),
                TimeUtil.formatUtc(request.getCreateTime()),
                TimeUtil.formatUtc(request.getUpdateTime())
        );
    }
}
