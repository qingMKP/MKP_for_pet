package com.mkp.common.dto;

import lombok.Data;

/** 当前位置解析出的大致地址：仅用于快捷填入表单，不落库、不保存坐标 */
@Data
public class GeoAddressVO {
    /** 高德逆地理编码返回的格式化地址，通常只到道路/小区，门牌号需要用户自己补全 */
    private String address;
}
