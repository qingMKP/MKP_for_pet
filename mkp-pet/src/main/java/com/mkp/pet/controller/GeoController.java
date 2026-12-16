package com.mkp.pet.controller;

import com.mkp.common.dto.GeoAddressVO;
import com.mkp.common.result.R;
import com.mkp.pet.service.GeoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当前位置 -> 大致地址。
 * 路径挂在 /api/apply/** 下，网关已有该路由和 JWT 鉴权，无需新增网关配置。
 */
@RestController
@RequestMapping("/api/apply/geo")
public class GeoController {

    private final GeoService geoService;

    public GeoController(GeoService geoService) {
        this.geoService = geoService;
    }

    /** 入参是浏览器定位得到的 WGS-84 经纬度（lat=纬度，lng=经度） */
    @GetMapping("/reverse")
    public R<GeoAddressVO> reverse(@RequestParam(required = false) Double lat,
                                   @RequestParam(required = false) Double lng,
                                   HttpServletRequest request) {
        String userId = request.getHeader("X-User-Id");
        if (userId == null || userId.isBlank()) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        return geoService.reverse(lat, lng);
    }
}
