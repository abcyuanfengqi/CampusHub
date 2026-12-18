package com.campushub.modules.competition.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campushub.modules.competition.entity.TeamMember;
import com.campushub.modules.competition.vo.TeamMemberVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TeamMemberMapper extends BaseMapper<TeamMember> {

    /**
     * 队伍成员列表（关联 sys_user 取用户名、昵称、头像、技能标签）
     */
    @Select("SELECT m.id, m.team_id AS teamId, m.user_id AS userId, u.username, u.nickname, u.avatar, u.skills, "
            + "m.role, m.status, m.join_time AS joinTime FROM team_member m LEFT JOIN sys_user u ON u.id = m.user_id "
            + "WHERE m.team_id = #{teamId} ORDER BY m.join_time ASC")
    List<TeamMemberVO> selectTeamMemberVO(@Param("teamId") Long teamId);
}