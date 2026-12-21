package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 楼栋，对应表 building。
 */
@Data
@TableName("building")
public class Building {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 楼栋名称，唯一 */
    private String name;

    /** ENABLED / DISABLED */
    private String status;
}
