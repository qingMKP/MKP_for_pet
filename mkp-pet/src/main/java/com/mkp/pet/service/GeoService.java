package com.mkp.pet.service;

import com.mkp.common.dto.GeoAddressVO;
import com.mkp.common.result.R;

/** 当前位置 -> 大致地址（由后端代理地图服务，key 不下发前端） */
public interface GeoService {

    /**
     * @param lat 浏览器 Geolocation 返回的 WGS-84 纬度
     * @param lng 浏览器 Geolocation 返回的 WGS-84 经度
     */
    R<GeoAddressVO> reverse(Double lat, Double lng);
}
