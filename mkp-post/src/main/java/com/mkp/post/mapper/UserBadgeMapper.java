package com.mkp.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.UserBadge;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserBadgeMapper extends BaseMapper<UserBadge> {

    /**
     * INSERT IGNORE 依赖 uk_user_badge 唯一索引做幂等：
     * 重复发放返回 0，第一次发放返回 1，据此判断要不要弹「新徽章」。
     */
    @Insert("INSERT IGNORE INTO mkp_user_badge(user_id, badge_id, challenge_id, create_time) " +
            "VALUES (#{userId}, #{badgeId}, #{challengeId}, NOW())")
    int insertIgnore(@Param("userId") Long userId,
                     @Param("badgeId") Long badgeId,
                     @Param("challengeId") Long challengeId);

    @Select("SELECT badge_id FROM mkp_user_badge WHERE user_id = #{userId}")
    List<Long> listBadgeIds(@Param("userId") Long userId);
}
