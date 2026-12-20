package com.zhixing.smartlearning.live.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 直播间实体（表 live_room）。status：0 未开播，1 直播中，2 已结束。 */
@Data
@TableName("live_room")
public class LiveRoom {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** ZEGO 房间号，业务唯一 ID */
    private String roomId;

    /** 所属课程 ID */
    private String courseId;

    /** 创建/授课教师用户 ID */
    private Long teacherId;

    private String title;

    /** 0-未开播，1-直播中，2-已结束 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime startTime;

    private LocalDateTime endTime;
}
