package com.campus.learning.space.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 课次，对应表 course_session。
 * 创建时同步写入 room_occupation，保证教室时段不冲突。
 */
@Data
@TableName("course_session")
public class CourseSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long courseClassId;

    private Long roomId;

    private LocalDate sessionDate;

    private LocalTime startTime;

    private LocalTime endTime;

    /** NORMAL / ADJUSTED / CANCELLED */
    private String status;
}
