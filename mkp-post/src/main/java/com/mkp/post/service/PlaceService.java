package com.mkp.post.service;

import com.mkp.common.dto.PageResult;
import com.mkp.common.dto.PlaceSaveDTO;
import com.mkp.common.dto.PlaceVO;
import com.mkp.common.result.R;

import java.math.BigDecimal;
import java.util.Map;

public interface PlaceService {

    R<PageResult<PlaceVO>> list(String category, String city, String keyword,
                                BigDecimal lng, BigDecimal lat, String sort,
                                Integer page, Integer size, Long userId);

    R<PlaceVO> detail(Long placeId, Long userId);

    /** UGC 提交：先发后审，直接展示，被纠错 3 次后自动转待复核 */
    R<PlaceVO> create(Long userId, PlaceSaveDTO dto);

    R<Void> report(Long userId, Long placeId, String reason, String detail);

    R<Void> visit(Long userId, Long placeId);

    R<Map<String, Object>> meta();
}
