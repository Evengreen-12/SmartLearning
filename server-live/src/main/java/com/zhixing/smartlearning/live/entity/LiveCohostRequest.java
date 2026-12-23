package com.zhixing.smartlearning.live.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 直播连麦申请实体（表 live_cohost_request）。 */
@Data
@TableName("live_cohost_request")
public class LiveCohostRequest {

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_APPROVED = "approved";
    public static final String STATUS_REJECTED = "rejected";
    public static final String STATUS_ENDED = "ended";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String roomId;

    private Long userId;

    private String userName;

    /** 连麦流ID：{roomId}_cohost_{userId} */
    private String streamId;

    /** pending / approved / rejected / ended */
    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
