package com.campus.learning.space.vo;

import lombok.Data;

/**
 * 楼栋展示对象。
 */
@Data
public class BuildingVo {

    private Long id;

    private String name;

    /** ENABLED / DISABLED */
    private String status;

    /** 该楼栋下的自习室数量（仅列表接口填充） */
    private Long studyRoomCount;
}
