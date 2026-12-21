package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报修处理进度，对应表 repair_progress。只追加，不更新、不删除。
 */
@Data
@TableName("repair_progress")
public class RepairProgress {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long ticketId;

    private Long operatorId;

    /** 变更后的状态 */
    private String toStatus;

    private String remark;

    private LocalDateTime createdAt;
}
