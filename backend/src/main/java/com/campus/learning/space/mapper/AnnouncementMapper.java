package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.Announcement;
import com.campus.learning.space.vo.AnnouncementVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公告 Mapper。发布与下架使用带原状态的条件更新。
 */
@Mapper
public interface AnnouncementMapper extends BaseMapper<Announcement> {

    @Select("SELECT * FROM announcement WHERE id = #{id} FOR UPDATE")
    Announcement selectByIdForUpdate(@Param("id") Long id);

    @Update("""
            UPDATE announcement
            SET status = 'PUBLISHED', publish_time = #{now}
            WHERE id = #{id} AND status IN ('DRAFT', 'WITHDRAWN')
            """)
    int publish(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Update("""
            UPDATE announcement
            SET status = 'WITHDRAWN'
            WHERE id = #{id} AND status = 'PUBLISHED'
            """)
    int withdraw(@Param("id") Long id);

    @Select("""
            <script>
            SELECT a.id, a.publisher_id, a.title, a.content, a.status, a.publish_time,
                   u.real_name AS publisher_name
            FROM announcement a
            INNER JOIN sys_user u ON u.id = a.publisher_id
            WHERE a.status = 'PUBLISHED'
            <if test="keyword != null and keyword != ''">
              AND (a.title LIKE CONCAT('%', #{keyword}, '%')
                   OR a.content LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY a.publish_time DESC, a.id DESC
            </script>
            """)
    List<AnnouncementVo> selectPublic(@Param("keyword") String keyword);

    @Select("""
            <script>
            SELECT a.id, a.publisher_id, a.title, a.content, a.status, a.publish_time,
                   u.real_name AS publisher_name
            FROM announcement a
            INNER JOIN sys_user u ON u.id = a.publisher_id
            WHERE 1 = 1
            <if test="status != null and status != ''">
              AND a.status = #{status}
            </if>
            <if test="keyword != null and keyword != ''">
              AND (a.title LIKE CONCAT('%', #{keyword}, '%')
                   OR a.content LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            ORDER BY a.publish_time DESC, a.id DESC
            </script>
            """)
    List<AnnouncementVo> selectAdmin(@Param("status") String status,
                                     @Param("keyword") String keyword);

    @Select("""
            SELECT a.id, a.publisher_id, a.title, a.content, a.status, a.publish_time,
                   u.real_name AS publisher_name
            FROM announcement a
            INNER JOIN sys_user u ON u.id = a.publisher_id
            WHERE a.id = #{id}
            """)
    AnnouncementVo selectDetail(@Param("id") Long id);
}
