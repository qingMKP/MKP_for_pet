package com.mkp.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.ChallengeParticipant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ChallengeParticipantMapper extends BaseMapper<ChallengeParticipant> {

    /**
     * 行锁读取：打卡时先锁住这一行，再算连续天数，避免同一个人并发打卡把 streak 加两次。
     */
    @Select("SELECT * FROM mkp_challenge_participant " +
            "WHERE challenge_id = #{challengeId} AND user_id = #{userId} FOR UPDATE")
    ChallengeParticipant lockOne(@Param("challengeId") Long challengeId, @Param("userId") Long userId);

    /** 排行榜兜底：Redis 不可用时直接按累计次数排 */
    @Select("SELECT * FROM mkp_challenge_participant WHERE challenge_id = #{challengeId} " +
            "ORDER BY total_count DESC, streak DESC, update_time ASC LIMIT #{limit}")
    List<ChallengeParticipant> topParticipants(@Param("challengeId") Long challengeId,
                                               @Param("limit") int limit);

    /** 我参与的所有挑战（用于总览的连续天数聚合） */
    @Select("SELECT * FROM mkp_challenge_participant WHERE user_id = #{userId}")
    List<ChallengeParticipant> listByUser(@Param("userId") Long userId);
}
