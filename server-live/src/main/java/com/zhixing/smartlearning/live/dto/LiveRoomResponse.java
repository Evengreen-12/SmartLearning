package com.zhixing.smartlearning.live.dto;

import com.zhixing.smartlearning.live.entity.LiveRoom;
import com.zhixing.smartlearning.live.util.TimeUtil;

/** 直播间信息响应体。streamId 为 ZEGO 推拉流使用的流ID（推导规则：stream_ + roomId）。 */
public record LiveRoomResponse(
        Long id,
        String roomId,
        String courseId,
        String courseTitle,
        Long teacherId,
        String title,
        Integer status,
        String statusText,
        String streamId,
        String createTime,
        String startTime,
        String endTime
) {

    public static String streamIdOf(String roomId) {
        return "stream_" + roomId;
    }

    public static LiveRoomResponse from(LiveRoom room, String courseTitle) {
        return new LiveRoomResponse(
                room.getId(),
                room.getRoomId(),
                room.getCourseId(),
                courseTitle,
                room.getTeacherId(),
                room.getTitle(),
                room.getStatus(),
                statusText(room.getStatus()),
                streamIdOf(room.getRoomId()),
                TimeUtil.formatUtc(room.getCreateTime()),
                TimeUtil.formatUtc(room.getStartTime()),
                TimeUtil.formatUtc(room.getEndTime())
        );
    }

    private static String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "未开播";
            case 1 -> "直播中";
            case 2 -> "已结束";
            default -> "未知";
        };
    }
}
