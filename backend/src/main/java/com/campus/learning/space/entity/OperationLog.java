package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 关键操作日志，对应表 operation_log。
 * 请假/补签的申请、通过、驳回与业务事务同提交。
 */
@Data
@TableName("operation_log")
public class OperationLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long operatorId;

    private String action;

    private String bizType;

    private Long bizId;

    private String detail;

    private LocalDateTime createdAt;
}
