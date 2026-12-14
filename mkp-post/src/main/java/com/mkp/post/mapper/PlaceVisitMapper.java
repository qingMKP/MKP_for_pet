package com.mkp.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.PlaceVisit;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

@Mapper
public interface PlaceVisitMapper extends BaseMapper<PlaceVisit> {

    /** 同一天同一地点只记一次：靠 uk_place_visit 唯一索引兜底 */
    @Insert("INSERT IGNORE INTO mkp_place_visit(place_id, user_id, visit_date, create_time) " +
            "VALUES (#{placeId}, #{userId}, #{visitDate}, NOW())")
    int insertIgnore(@Param("placeId") Long placeId,
                     @Param("userId") Long userId,
                     @Param("visitDate") LocalDate visitDate);
}
