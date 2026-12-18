package com.campushub.modules.stat.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 统计专用 Mapper：所有跨表聚合 SQL 收口在本模块自己的 Mapper 中，
 * 不注入其他业务模块的 Mapper（修复违反"禁止跨模块直接调用 Mapper"规范的问题）
 */
@Mapper
public interface StatMapper {

    @Select("SELECT COUNT(*) FROM sys_user")
    long countUsers();

    @Select("SELECT COUNT(*) FROM club WHERE status <> 'DISBANDED'")
    long countClubs();

    @Select("SELECT COUNT(*) FROM activity")
    long countActivities();

    @Select("SELECT COUNT(*) FROM secondhand_item")
    long countSecondhand();

    @Select("SELECT COUNT(*) FROM lost_found")
    long countLostFound();

    @Select("SELECT COUNT(*) FROM secondhand_item WHERE status = 'SOLD'")
    long countSecondhandSold();

    @Select("SELECT COUNT(*) FROM lost_found WHERE status = 'RESOLVED'")
    long countLostFoundResolved();

    @Select("SELECT COUNT(*) FROM club WHERE status = 'PENDING'")
    long countPendingClubs();

    @Select("SELECT COUNT(*) FROM activity WHERE status = 'REGISTERING'")
    long countRegisteringActivities();

    @Select("SELECT COUNT(*) FROM sys_user WHERE create_time >= #{start} AND create_time < #{end}")
    long countNewUsers(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(*) FROM activity WHERE create_time >= #{start} AND create_time < #{end}")
    long countNewActivities(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(*) FROM secondhand_item WHERE create_time >= #{start} AND create_time < #{end}")
    long countNewSecondhand(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(*) FROM club WHERE create_time >= #{start} AND create_time < #{end}")
    long countNewClubs(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COUNT(DISTINCT user_id) FROM operation_log WHERE create_time >= #{start} AND create_time < #{end}")
    long countActiveUsers(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** 社团分类分布 */
    @Select("SELECT IFNULL(category, '其他') AS name, COUNT(*) AS value FROM club "
            + "WHERE status <> 'DISBANDED' GROUP BY IFNULL(category, '其他')")
    List<Map<String, Object>> clubCategory();

    /** 活动状态分布 */
    @Select("SELECT status AS name, COUNT(*) AS value FROM activity GROUP BY status")
    List<Map<String, Object>> activityStatus();

    /** 热门活动 Top5（按有效报名人次） */
    @Select("SELECT a.title AS name, COUNT(r.id) AS value FROM activity a "
            + "LEFT JOIN activity_registration r ON r.activity_id = a.id AND r.status IN ('REGISTERED','CHECKED_IN') "
            + "WHERE a.status <> 'DRAFT' GROUP BY a.id, a.title ORDER BY value DESC, a.id ASC LIMIT 5")
    List<Map<String, Object>> topActivities();

    /** 活动参与率：非草稿/取消活动的已报名人次 / 总名额 */
    @Select("SELECT IFNULL(SUM(current_participants), 0) AS joined, IFNULL(SUM(max_participants), 0) AS capacity "
            + "FROM activity WHERE status NOT IN ('DRAFT','CANCELLED')")
    Map<String, Object> activityParticipation();

    /** 二手分类分布 */
    @Select("SELECT IFNULL(category, '其他') AS name, COUNT(*) AS value FROM secondhand_item "
            + "WHERE status <> 'OFF_SHELF' GROUP BY IFNULL(category, '其他') ORDER BY value DESC")
    List<Map<String, Object>> secondhandCategory();

    /** 社团活跃度排行（按成员数） */
    @Select("SELECT name, member_count AS value FROM club WHERE status = 'APPROVED' "
            + "ORDER BY member_count DESC LIMIT 6")
    List<Map<String, Object>> topClubs();
}