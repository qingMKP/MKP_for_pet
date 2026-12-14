package com.mkp.post.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.Place;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface PlaceMapper extends BaseMapper<Place> {

    /**
     * 地点检索：
     * - 传了经纬度就用 Haversine 公式算距离（公里），可直接按距离排序；
     * - 不传就按评分和热度排。
     * LEAST(1, ...) 是防止浮点误差让 ACOS 参数超过 1 返回 NULL。
     */
    @Select("<script>" +
            "SELECT p.*, " +
            "<choose>" +
            "<when test='lat != null and lng != null'>" +
            "ROUND(6371 * ACOS(LEAST(1, " +
            "COS(RADIANS(p.lat)) * COS(RADIANS(#{lat})) * COS(RADIANS(p.lng) - RADIANS(#{lng})) + " +
            "SIN(RADIANS(p.lat)) * SIN(RADIANS(#{lat})))), 2)" +
            "</when>" +
            "<otherwise>NULL</otherwise>" +
            "</choose> AS distance_km " +
            "FROM mkp_place p WHERE p.deleted = 0 AND p.status = 1 " +
            "<if test='category != null and category != \"\"'>AND p.category = #{category} </if>" +
            "<if test='city != null and city != \"\"'>AND p.city = #{city} </if>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (p.name LIKE CONCAT('%', #{keyword}, '%') " +
            "OR p.address LIKE CONCAT('%', #{keyword}, '%') " +
            "OR p.pet_policy LIKE CONCAT('%', #{keyword}, '%')) " +
            "</if>" +
            "<choose>" +
            "<when test='sort == \"near\" and lat != null'>ORDER BY distance_km ASC</when>" +
            "<when test='sort == \"hot\"'>ORDER BY p.visit_count DESC, p.rating DESC</when>" +
            "<otherwise>ORDER BY p.rating DESC, p.visit_count DESC</otherwise>" +
            "</choose> " +
            "LIMIT #{offset}, #{size}" +
            "</script>")
    List<Place> searchPage(@Param("category") String category,
                           @Param("city") String city,
                           @Param("keyword") String keyword,
                           @Param("lng") BigDecimal lng,
                           @Param("lat") BigDecimal lat,
                           @Param("sort") String sort,
                           @Param("offset") int offset,
                           @Param("size") int size);

    @Select("<script>" +
            "SELECT COUNT(*) FROM mkp_place p WHERE p.deleted = 0 AND p.status = 1 " +
            "<if test='category != null and category != \"\"'>AND p.category = #{category} </if>" +
            "<if test='city != null and city != \"\"'>AND p.city = #{city} </if>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (p.name LIKE CONCAT('%', #{keyword}, '%') " +
            "OR p.address LIKE CONCAT('%', #{keyword}, '%') " +
            "OR p.pet_policy LIKE CONCAT('%', #{keyword}, '%')) " +
            "</if>" +
            "</script>")
    long countSearch(@Param("category") String category,
                     @Param("city") String city,
                     @Param("keyword") String keyword);

    @Select("SELECT category AS k, COUNT(*) AS c FROM mkp_place " +
            "WHERE deleted = 0 AND status = 1 GROUP BY category ORDER BY c DESC")
    List<Map<String, Object>> countByCategory();

    @Select("SELECT city AS k, COUNT(*) AS c FROM mkp_place " +
            "WHERE deleted = 0 AND status = 1 GROUP BY city ORDER BY c DESC")
    List<Map<String, Object>> countByCity();

    @Update("UPDATE mkp_place SET visit_count = visit_count + 1 WHERE id = #{placeId} AND deleted = 0")
    int incrementVisit(@Param("placeId") Long placeId);

    /** 纠错计数；累计 3 次自动转「待复核」，从列表撤下 */
    @Update("UPDATE mkp_place SET report_count = report_count + 1 WHERE id = #{placeId} AND deleted = 0")
    int incrementReport(@Param("placeId") Long placeId);

    @Update("UPDATE mkp_place SET status = 0 WHERE id = #{placeId} AND report_count >= 3 AND status = 1")
    int downgradeIfReported(@Param("placeId") Long placeId);
}
