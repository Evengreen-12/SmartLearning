package com.zhixing.smartlearning.live.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 直播弹幕消息实体（表 live_message）。 */
@Data
@TableName("live_message")
public class LiveMessage {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String roomId;

    private Long userId;

    private String userName;

    /** teacher / student */
    private String role;

    private String content;

    /** 发送时间（UTC） */
    private LocalDateTime createTime;
}
