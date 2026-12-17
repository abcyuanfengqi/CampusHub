package com.campushub.modules.favorite.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campushub.modules.favorite.entity.Favorite;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface FavoriteMapper extends BaseMapper<Favorite> {

    /**
     * 我的收藏（按类型关联对应业务表取标题，SQL 内完成，不跨模块注入其他 Mapper）
     */
    @Select("SELECT f.id, f.target_type AS targetType, f.target_id AS targetId, f.create_time AS createTime, "
            + "CASE f.target_type "
            + "  WHEN 'ACTIVITY' THEN a.title "
            + "  WHEN 'SECONDHAND' THEN s.title "
            + "  WHEN 'LOST_FOUND' THEN l.title ELSE '' END AS title "
            + "FROM favorite f "
            + "LEFT JOIN activity a ON f.target_type = 'ACTIVITY' AND a.id = f.target_id "
            + "LEFT JOIN secondhand_item s ON f.target_type = 'SECONDHAND' AND s.id = f.target_id "
            + "LEFT JOIN lost_found l ON f.target_type = 'LOST_FOUND' AND l.id = f.target_id "
            + "WHERE f.user_id = #{userId} AND (#{targetType} IS NULL OR f.target_type = #{targetType}) "
            + "ORDER BY f.create_time DESC")
    List<Map<String, Object>> selectMine(@Param("userId") Long userId, @Param("targetType") String targetType);
}