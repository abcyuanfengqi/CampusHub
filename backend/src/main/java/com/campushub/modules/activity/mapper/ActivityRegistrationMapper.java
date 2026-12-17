package com.campushub.modules.activity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campushub.modules.activity.entity.ActivityRegistration;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface ActivityRegistrationMapper extends BaseMapper<ActivityRegistration> {

    /**
     * 活动报名/签到名单（关联用户信息），供组织者在详情页查看
     */
    @Select("SELECT r.id, r.activity_id AS activityId, r.user_id AS userId, u.username, u.nickname, u.avatar, "
            + "r.status, r.register_time AS registerTime, r.check_in_time AS checkInTime "
            + "FROM activity_registration r LEFT JOIN sys_user u ON u.id = r.user_id "
            + "WHERE r.activity_id = #{activityId} ORDER BY r.register_time DESC")
    List<Map<String, Object>> selectRegistrationsByActivity(@Param("activityId") Long activityId);
}