package com.campushub.modules.club.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campushub.modules.club.entity.ClubMember;
import com.campushub.modules.club.vo.ClubMemberVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ClubMemberMapper extends BaseMapper<ClubMember> {

    /**
     * 成员列表（关联 sys_user 取用户名、昵称、头像），按加入时间倒序
     */
    @Select("SELECT m.id, m.club_id AS clubId, m.user_id AS userId, u.username, u.nickname, u.avatar, "
            + "m.role, m.status, m.apply_reason AS applyReason, m.join_time AS joinTime "
            + "FROM club_member m LEFT JOIN sys_user u ON u.id = m.user_id "
            + "WHERE m.club_id = #{clubId} ORDER BY m.join_time DESC")
    List<ClubMemberVO> selectMemberVOByClubId(@Param("clubId") Long clubId);
}