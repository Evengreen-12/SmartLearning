package com.zhixing.smartlearning.live.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 发送直播弹幕请求体。 */
public record SendLiveMessageRequest(
        @NotBlank(message = "弹幕内容不能为空")
        @Size(max = 300, message = "弹幕内容不能超过 300 个字符")
        String content
) {
}
