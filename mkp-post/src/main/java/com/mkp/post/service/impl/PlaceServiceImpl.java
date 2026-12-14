package com.mkp.post.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mkp.common.dto.PageResult;
import com.mkp.common.dto.PlaceSaveDTO;
import com.mkp.common.dto.PlaceVO;
import com.mkp.common.entity.Place;
import com.mkp.common.entity.PlaceReport;
import com.mkp.common.entity.PlaceVisit;
import com.mkp.common.result.R;
import com.mkp.post.mapper.PlaceMapper;
import com.mkp.post.mapper.PlaceReportMapper;
import com.mkp.post.mapper.PlaceVisitMapper;
import com.mkp.post.service.PlaceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class PlaceServiceImpl implements PlaceService {

    private static final Map<String, String> CATEGORY_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> CATEGORY_ICONS = new LinkedHashMap<>();

    static {
        CATEGORY_LABELS.put("park", "公园绿地");
        CATEGORY_LABELS.put("restaurant", "餐厅咖啡");
        CATEGORY_LABELS.put("hotel", "宠物住宿");
        CATEGORY_LABELS.put("hospital", "宠物医院");
        CATEGORY_LABELS.put("mall", "商场街区");

        CATEGORY_ICONS.put("park", "🌳");
        CATEGORY_ICONS.put("restaurant", "☕");
        CATEGORY_ICONS.put("hotel", "🏠");
        CATEGORY_ICONS.put("hospital", "🏥");
        CATEGORY_ICONS.put("mall", "🛍️");
    }

    private final PlaceMapper placeMapper;
    private final PlaceReportMapper reportMapper;
    private final PlaceVisitMapper visitMapper;

    public PlaceServiceImpl(PlaceMapper placeMapper,
                            PlaceReportMapper reportMapper,
                            PlaceVisitMapper visitMapper) {
        this.placeMapper = placeMapper;
        this.reportMapper = reportMapper;
        this.visitMapper = visitMapper;
    }

    @Override
    public R<PageResult<PlaceVO>> list(String category, String city, String keyword,
                                       BigDecimal lng, BigDecimal lat, String sort,
                                       Integer page, Integer size, Long userId) {
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 20 : Math.min(size, 60);
        String sortKey = sort == null ? "" : sort;

        // 没有坐标就不按距离排，避免 ORDER BY 一个全是 NULL 的列
        if ("near".equals(sortKey) && (lat == null || lng == null)) {
            sortKey = "";
        }

        long total = placeMapper.countSearch(category, city, keyword);
        List<Place> rows = placeMapper.searchPage(category, city, keyword,
                lng, lat, sortKey, (p - 1) * s, s);

        List<PlaceVO> list = new ArrayList<>(rows.size());
        for (Place place : rows) {
            list.add(toVO(place, false));
        }
        return R.ok(new PageResult<>(list, total, p, s));
    }

    @Override
    public R<PlaceVO> detail(Long placeId, Long userId) {
        Place place = placeMapper.selectById(placeId);
        if (place == null) {
            return R.fail(404, "地点不存在");
        }
        boolean visited = false;
        if (userId != null) {
            Long count = visitMapper.selectCount(new LambdaQueryWrapper<PlaceVisit>()
                    .eq(PlaceVisit::getPlaceId, placeId)
                    .eq(PlaceVisit::getUserId, userId));
            visited = count != null && count > 0;
        }
        return R.ok(toVO(place, visited));
    }

    @Override
    public R<PlaceVO> create(Long userId, PlaceSaveDTO dto) {
        if (dto == null || dto.getName() == null || dto.getName().isBlank()) {
            return R.fail("地点名称不能为空");
        }
        String category = dto.getCategory();
        if (category == null || !CATEGORY_LABELS.containsKey(category)) {
            return R.fail("请选择正确的分类");
        }
        if (dto.getLng() == null || dto.getLat() == null) {
            return R.fail("请填写经纬度");
        }
        Place place = new Place();
        place.setName(dto.getName().trim());
        place.setCategory(category);
        place.setCity(dto.getCity() == null ? "" : dto.getCity().trim());
        place.setDistrict(dto.getDistrict());
        place.setAddress(dto.getAddress());
        place.setLng(dto.getLng());
        place.setLat(dto.getLat());
        place.setPetPolicy(dto.getPetPolicy());
        place.setAllowIndoor(Boolean.TRUE.equals(dto.getAllowIndoor()) ? 1 : 0);
        place.setNeedLeash(dto.getNeedLeash() == null || dto.getNeedLeash() ? 1 : 0);
        place.setHasPetArea(Boolean.TRUE.equals(dto.getHasPetArea()) ? 1 : 0);
        place.setRating(BigDecimal.ZERO);
        place.setVisitCount(0);
        place.setReportCount(0);
        place.setSource("ugc");
        place.setStatus(1);
        place.setCreateUser(userId);
        try {
            placeMapper.insert(place);
        } catch (DuplicateKeyException e) {
            return R.fail("这个地点已经有人提交过了");
        }
        return R.ok(toVO(place, false));
    }

    @Override
    @Transactional
    public R<Void> report(Long userId, Long placeId, String reason, String detail) {
        Place place = placeMapper.selectById(placeId);
        if (place == null) {
            return R.fail(404, "地点不存在");
        }
        PlaceReport report = new PlaceReport();
        report.setPlaceId(placeId);
        report.setUserId(userId);
        report.setReason(reason == null || reason.isBlank() ? "info" : reason);
        report.setDetail(detail);
        report.setStatus(0);
        reportMapper.insert(report);

        placeMapper.incrementReport(placeId);
        placeMapper.downgradeIfReported(placeId);
        return R.ok();
    }

    @Override
    @Transactional
    public R<Void> visit(Long userId, Long placeId) {
        Place place = placeMapper.selectById(placeId);
        if (place == null) {
            return R.fail(404, "地点不存在");
        }
        int inserted = visitMapper.insertIgnore(placeId, userId, LocalDate.now());
        if (inserted == 1) {
            placeMapper.incrementVisit(placeId);
        }
        return R.ok();
    }

    @Override
    public R<Map<String, Object>> meta() {
        List<Map<String, Object>> categories = new ArrayList<>();
        for (Map.Entry<String, String> entry : CATEGORY_LABELS.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", entry.getKey());
            item.put("label", entry.getValue());
            item.put("icon", CATEGORY_ICONS.get(entry.getKey()));
            item.put("count", 0);
            categories.add(item);
        }
        for (Map<String, Object> row : placeMapper.countByCategory()) {
            String key = String.valueOf(row.get("k"));
            for (Map<String, Object> item : categories) {
                if (key.equals(item.get("key"))) {
                    item.put("count", ((Number) row.get("c")).intValue());
                }
            }
        }
        List<Map<String, Object>> cities = new ArrayList<>();
        for (Map<String, Object> row : placeMapper.countByCity()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("city", String.valueOf(row.get("k")));
            item.put("count", ((Number) row.get("c")).intValue());
            cities.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("categories", categories);
        result.put("cities", cities);
        return R.ok(result);
    }

    private PlaceVO toVO(Place place, boolean visited) {
        PlaceVO vo = new PlaceVO();
        vo.setId(place.getId());
        vo.setName(place.getName());
        vo.setCategory(place.getCategory());
        vo.setCity(place.getCity());
        vo.setDistrict(place.getDistrict());
        vo.setAddress(place.getAddress());
        vo.setLng(place.getLng());
        vo.setLat(place.getLat());
        vo.setPetPolicy(place.getPetPolicy());
        vo.setAllowIndoor(place.getAllowIndoor() != null && place.getAllowIndoor() == 1);
        vo.setNeedLeash(place.getNeedLeash() != null && place.getNeedLeash() == 1);
        vo.setHasPetArea(place.getHasPetArea() != null && place.getHasPetArea() == 1);
        vo.setCoverImage(place.getCoverImage());
        vo.setRating(place.getRating());
        vo.setVisitCount(place.getVisitCount());
        vo.setReportCount(place.getReportCount());
        vo.setSource(place.getSource());
        vo.setDistanceKm(place.getDistanceKm());
        vo.setVisited(visited);
        return vo;
    }
}
