package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动签到结果，对应表 activity_sign_record。
 * 只允许引用 APPROVED 状态的报名。
 */
@Data
@TableName("activity_sign_record")
public class ActivitySignRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long signTaskId;

    private Long enrollmentId;

    private Long studentId;

    private LocalDateTime signTime;
}
