package com.zhixing.smartlearning.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 创建直播间请求体。 */
public record CreateLiveRoomRequest(
        @NotBlank(message = "课程ID不能为空")
        @Size(max = 64, message = "课程ID长度不能超过64个字符")
        String courseId,

        @NotBlank(message = "直播间标题不能为空")
        @Size(max = 128, message = "直播间标题长度不能超过128个字符")
        String title
) {
}
