package com.mkp.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.Challenge;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ChallengeMapper extends BaseMapper<Challenge> {

    /** 原子 +1 参与人数：行锁保证并发安全，不读后写 */
    @Update("UPDATE mkp_challenge SET participant_count = participant_count + 1 " +
            "WHERE id = #{challengeId} AND deleted = 0")
    int incrementParticipant(@Param("challengeId") Long challengeId);
}
