package com.mkp.pet.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.mkp.common.dto.GeoAddressVO;
import com.mkp.common.result.R;
import com.mkp.pet.service.GeoService;
import com.mkp.pet.util.CoordTransform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Locale;

/**
 * 高德逆地理编码代理。
 * key 从环境变量 AMAP_WEB_KEY 读取（application.yaml 映射到 mkp.geo.amap-key），
 * 前端只能拿到「坐标 -> 大致地址」的结果，拿不到 key。
 */
@Service
public class GeoServiceImpl implements GeoService {

    private static final Logger log = LoggerFactory.getLogger(GeoServiceImpl.class);

    private final RestClient restClient;
    private final String amapKey;

    public GeoServiceImpl(@Value("${mkp.geo.amap-key:}") String amapKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
        this.amapKey = amapKey;
    }

    @Override
    public R<GeoAddressVO> reverse(Double lat, Double lng) {
        if (lat == null || lng == null || !Double.isFinite(lat) || !Double.isFinite(lng)
                || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            return R.fail("定位坐标不合法，请重试");
        }
        if (amapKey == null || amapKey.isBlank()) {
            log.warn("未配置 AMAP_WEB_KEY，无法进行逆地理编码");
            return R.fail("定位服务未配置，请手动填写地址");
        }

        // 浏览器拿到的 WGS-84 先转成高德要求的 GCJ-02，避免地址偏移几百米
        double[] gcj = CoordTransform.wgs84ToGcj02(lng, lat);
        String location = String.format(Locale.ROOT, "%.6f,%.6f", gcj[0], gcj[1]);

        JsonNode body;
        try {
            body = restClient.get()
                    .uri("https://restapi.amap.com/v3/geocode/regeo"
                                    + "?key={key}&location={location}&extensions=base&radius=1000",
                            amapKey, location)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientException e) {
            // 只记异常类型：异常 message 里可能带出含 key 的完整请求 URL
            log.warn("高德逆地理编码请求失败：{}", e.getClass().getSimpleName());
            return R.fail("定位服务暂时不可用，请稍后重试或手动填写地址");
        }
        if (body == null) {
            log.warn("高德逆地理编码返回为空");
            return R.fail("地址解析失败，请手动填写地址");
        }
        if (!"1".equals(body.path("status").asText())) {
            log.warn("高德逆地理编码失败：info={} infocode={}",
                    body.path("info").asText(), body.path("infocode").asText());
            return R.fail("地址解析失败，请手动填写地址");
        }

        String address = body.path("regeocode").path("formatted_address").asText("").trim();
        if (address.isEmpty()) {
            return R.fail("没有解析到地址，请手动填写");
        }
        GeoAddressVO vo = new GeoAddressVO();
        vo.setAddress(address);
        return R.ok(vo);
    }
}
