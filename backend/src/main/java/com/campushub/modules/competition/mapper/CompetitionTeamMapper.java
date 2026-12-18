package com.campushub.modules.competition.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campushub.modules.competition.entity.CompetitionTeam;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CompetitionTeamMapper extends BaseMapper<CompetitionTeam> {

    /**
     * 某用户在指定竞赛中所在的队伍数（一人一赛只能加入一支队伍）
     */
    @Select("SELECT COUNT(*) FROM team_member tm JOIN competition_team t ON t.id = tm.team_id "
            + "WHERE t.competition_id = #{competitionId} AND tm.user_id = #{userId} "
            + "AND (tm.status IS NULL OR tm.status IN ('PENDING','APPROVED'))")
    long countUserTeamsInCompetition(@Param("competitionId") Long competitionId, @Param("userId") Long userId);
}
