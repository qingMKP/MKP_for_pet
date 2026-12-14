package com.mkp.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.CheckinRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface CheckinRecordMapper extends BaseMapper<CheckinRecord> {

    /** 最近 N 天的打卡分布：交给热力图渲染 */
    @Select("SELECT DATE_FORMAT(checkin_date, '%Y-%m-%d') AS d, COUNT(*) AS c " +
            "FROM mkp_checkin_record WHERE user_id = #{userId} AND checkin_date >= #{from} " +
            "GROUP BY checkin_date ORDER BY checkin_date")
    List<Map<String, Object>> heatmap(@Param("userId") Long userId, @Param("from") LocalDate from);

    /** 某挑战下的打卡日期（前端画日历） */
    @Select("SELECT DATE_FORMAT(checkin_date, '%Y-%m-%d') FROM mkp_checkin_record " +
            "WHERE challenge_id = #{challengeId} AND user_id = #{userId} " +
            "ORDER BY checkin_date DESC LIMIT #{limit}")
    List<String> recentDates(@Param("challengeId") Long challengeId,
                             @Param("userId") Long userId,
                             @Param("limit") int limit);
}
