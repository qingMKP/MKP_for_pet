package com.mkp.common.dto;

import java.math.BigDecimal;

/**
 * UGC 提交地点。
 */
public class PlaceSaveDTO {
    private String name;
    private String category;
    private String city;
    private String district;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String petPolicy;
    private Boolean allowIndoor;
    private Boolean needLeash;
    private Boolean hasPetArea;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public BigDecimal getLng() { return lng; }
    public void setLng(BigDecimal lng) { this.lng = lng; }
    public BigDecimal getLat() { return lat; }
    public void setLat(BigDecimal lat) { this.lat = lat; }
    public String getPetPolicy() { return petPolicy; }
    public void setPetPolicy(String petPolicy) { this.petPolicy = petPolicy; }
    public Boolean getAllowIndoor() { return allowIndoor; }
    public void setAllowIndoor(Boolean allowIndoor) { this.allowIndoor = allowIndoor; }
    public Boolean getNeedLeash() { return needLeash; }
    public void setNeedLeash(Boolean needLeash) { this.needLeash = needLeash; }
    public Boolean getHasPetArea() { return hasPetArea; }
    public void setHasPetArea(Boolean hasPetArea) { this.hasPetArea = hasPetArea; }
}
