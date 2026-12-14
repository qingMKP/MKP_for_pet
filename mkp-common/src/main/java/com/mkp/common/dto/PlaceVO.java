package com.mkp.common.dto;

import java.math.BigDecimal;

/**
 * 宠物友好地点展示对象。
 */
public class PlaceVO {
    private Long id;
    private String name;
    private String category;
    private String city;
    private String district;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String petPolicy;
    private boolean allowIndoor;
    private boolean needLeash;
    private boolean hasPetArea;
    private String coverImage;
    private BigDecimal rating;
    private Integer visitCount;
    private Integer reportCount;
    private String source;
    private BigDecimal distanceKm;
    private boolean visited;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public boolean isAllowIndoor() { return allowIndoor; }
    public void setAllowIndoor(boolean allowIndoor) { this.allowIndoor = allowIndoor; }
    public boolean isNeedLeash() { return needLeash; }
    public void setNeedLeash(boolean needLeash) { this.needLeash = needLeash; }
    public boolean isHasPetArea() { return hasPetArea; }
    public void setHasPetArea(boolean hasPetArea) { this.hasPetArea = hasPetArea; }
    public String getCoverImage() { return coverImage; }
    public void setCoverImage(String coverImage) { this.coverImage = coverImage; }
    public BigDecimal getRating() { return rating; }
    public void setRating(BigDecimal rating) { this.rating = rating; }
    public Integer getVisitCount() { return visitCount; }
    public void setVisitCount(Integer visitCount) { this.visitCount = visitCount; }
    public Integer getReportCount() { return reportCount; }
    public void setReportCount(Integer reportCount) { this.reportCount = reportCount; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public BigDecimal getDistanceKm() { return distanceKm; }
    public void setDistanceKm(BigDecimal distanceKm) { this.distanceKm = distanceKm; }
    public boolean isVisited() { return visited; }
    public void setVisited(boolean visited) { this.visited = visited; }
}
