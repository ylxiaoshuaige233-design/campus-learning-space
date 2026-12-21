package com.campus.learning.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.learning.space.entity.Notification;
import com.campus.learning.space.vo.NotificationVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 个人通知 Mapper，所有查询按 user_id 限定。
 */
@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {

    @Select("""
            <script>
            SELECT id, user_id, category, title, content, biz_type, biz_id, read_flag, created_at
            FROM notification
            WHERE user_id = #{userId}
            <if test="category != null and category != ''">
              AND category = #{category}
            </if>
            <if test="readFlag != null">
              AND read_flag = #{readFlag}
            </if>
            ORDER BY created_at DESC, id DESC
            </script>
            """)
    List<NotificationVo> selectMine(@Param("userId") Long userId,
                                    @Param("category") String category,
                                    @Param("readFlag") Integer readFlag);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId} AND read_flag = 0")
    Long countUnread(@Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId}")
    Long countAll(@Param("userId") Long userId);

    @Update("UPDATE notification SET read_flag = 1 WHERE id = #{id} AND user_id = #{userId} AND read_flag = 0")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE notification SET read_flag = 1 WHERE user_id = #{userId} AND read_flag = 0")
    int markAllRead(@Param("userId") Long userId);

    @Select("""
            SELECT COUNT(*) FROM notification
            WHERE user_id = #{userId} AND category = #{category}
              AND biz_type = #{bizType} AND biz_id = #{bizId} AND title = #{title}
            """)
    int countByBiz(@Param("userId") Long userId,
                   @Param("category") String category,
                   @Param("bizType") String bizType,
                   @Param("bizId") Long bizId,
                   @Param("title") String title);
}
