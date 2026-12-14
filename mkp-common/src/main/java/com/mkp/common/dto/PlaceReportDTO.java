package com.mkp.common.dto;

/**
 * 地点纠错入参。
 */
public class PlaceReportDTO {
    private String reason;
    private String detail;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
}
