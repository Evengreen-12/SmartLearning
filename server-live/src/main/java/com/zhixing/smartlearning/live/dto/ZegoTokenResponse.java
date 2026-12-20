package com.zhixing.smartlearning.live.dto;

/** ZEGO Token04 响应体。 */
public record ZegoTokenResponse(
        long appId,
        String roomId,
        String userId,
        String token,
        int effectiveSeconds,
        long expireAtEpochSeconds,
        boolean canPublish
) {
}
