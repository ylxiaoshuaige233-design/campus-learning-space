package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.EquipmentBorrow;
import com.campus.learning.space.vo.EquipmentBorrowVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 设备借用数据访问。
 *
 * 审核、取消、领取、归还前先对借用单 SELECT ... FOR UPDATE，
 * 再对设备做条件 UPDATE，保证同一条记录只能流转一次。
 */
@Mapper
public interface EquipmentBorrowMapper extends BaseMapper<EquipmentBorrow> {

    @Select("SELECT * FROM equipment_borrow WHERE id = #{id} FOR UPDATE")
    EquipmentBorrow selectByIdForUpdate(@Param("id") Long id);

    String BASE_COLUMNS = """
            b.id, b.equipment_id, b.applicant_id, b.quantity, b.status,
            b.reviewer_id, b.review_time, b.lock_expire_time,
            b.pickup_time, b.pickup_admin_id, b.due_time,
            b.return_time, b.return_admin_id, b.return_remark, b.overdue_flag,
            e.name AS equipment_name, e.category AS equipment_category, e.pickup_location,
            u.real_name AS applicant_name, u.user_no AS applicant_user_no,
            rv.real_name AS reviewer_name,
            pk.real_name AS pickup_admin_name,
            rt.real_name AS return_admin_name
            """;

    @Select("""
            <script>
            SELECT
            """ + BASE_COLUMNS + """
            FROM equipment_borrow b
            INNER JOIN equipment e ON e.id = b.equipment_id
            INNER JOIN sys_user u ON u.id = b.applicant_id
            LEFT JOIN sys_user rv ON rv.id = b.reviewer_id
            LEFT JOIN sys_user pk ON pk.id = b.pickup_admin_id
            LEFT JOIN sys_user rt ON rt.id = b.return_admin_id
            WHERE 1 = 1
            <if test="status != null and status != ''"> AND b.status = #{status} </if>
            <if test="keyword != null and keyword != ''">
              AND (e.name LIKE CONCAT('%', #{keyword}, '%')
                   OR u.real_name LIKE CONCAT('%', #{keyword}, '%')
                   OR u.user_no LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="overdueOnly != null and overdueOnly"> AND b.overdue_flag = 1 </if>
            ORDER BY b.id DESC
            </script>
            """)
    List<EquipmentBorrowVo> selectAdminList(@Param("status") String status,
                                            @Param("keyword") String keyword,
                                            @Param("overdueOnly") Boolean overdueOnly);

    @Select("""
            <script>
            SELECT
            """ + BASE_COLUMNS + """
            FROM equipment_borrow b
            INNER JOIN equipment e ON e.id = b.equipment_id
            INNER JOIN sys_user u ON u.id = b.applicant_id
            LEFT JOIN sys_user rv ON rv.id = b.reviewer_id
            LEFT JOIN sys_user pk ON pk.id = b.pickup_admin_id
            LEFT JOIN sys_user rt ON rt.id = b.return_admin_id
            WHERE b.applicant_id = #{applicantId}
            <if test="status != null and status != ''"> AND b.status = #{status} </if>
            ORDER BY b.id DESC
            </script>
            """)
    List<EquipmentBorrowVo> selectMine(@Param("applicantId") Long applicantId,
                                       @Param("status") String status);

    @Select("""
            SELECT
            """ + BASE_COLUMNS + """
            FROM equipment_borrow b
            INNER JOIN equipment e ON e.id = b.equipment_id
            INNER JOIN sys_user u ON u.id = b.applicant_id
            LEFT JOIN sys_user rv ON rv.id = b.reviewer_id
            LEFT JOIN sys_user pk ON pk.id = b.pickup_admin_id
            LEFT JOIN sys_user rt ON rt.id = b.return_admin_id
            WHERE b.id = #{id}
            """)
    EquipmentBorrowVo selectDetail(@Param("id") Long id);

    @Select("""
            SELECT id FROM equipment_borrow
            WHERE status = 'APPROVED' AND lock_expire_time <= #{now}
            ORDER BY id
            LIMIT #{limit}
            """)
    List<Long> selectExpireCandidateIds(@Param("now") LocalDateTime now,
                                        @Param("limit") int limit);

    @Select("""
            SELECT id FROM equipment_borrow
            WHERE status = 'BORROWED' AND overdue_flag = 0 AND due_time < #{now}
            ORDER BY id
            LIMIT #{limit}
            """)
    List<Long> selectOverdueCandidateIds(@Param("now") LocalDateTime now,
                                         @Param("limit") int limit);
}
