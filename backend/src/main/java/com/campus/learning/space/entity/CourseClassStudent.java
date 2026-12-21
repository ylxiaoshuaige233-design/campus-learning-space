package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 教学班签到资格名单，对应表 course_class_student。
 */
@Data
@TableName("course_class_student")
public class CourseClassStudent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long courseClassId;

    private Long studentId;
}
