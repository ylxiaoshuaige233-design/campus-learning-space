package com.campus.learning.space.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员归还验收说明。数据库无维修/赔付字段，说明写入 return_remark。
 */
@Data
public class ReturnEquipmentBorrowRequest {

    @Size(max = 255, message = "验收说明不能超过 255 字")
    private String remark;
}
