package com.mkp.common.dto;

import java.util.List;

/**
 * 申请入参。
 * 没有 amount 字段：订单金额只由发布单价格决定（发布时必须定价），申请人不再报价。
 */
public class ApplySaveDTO {
    private String requestId;
    private String message;
    /** 寄养环境照片（寄养单必填至少 1 张） */
    private List<String> envImages;
    /** 寄养地址（寄养单必填） */
    private String address;
    /** 联系电话（寄养单必填） */
    private String contactPhone;
    /** 环境补充说明，选填 */
    private String envNote;

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public List<String> getEnvImages() { return envImages; }
    public void setEnvImages(List<String> envImages) { this.envImages = envImages; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getEnvNote() { return envNote; }
    public void setEnvNote(String envNote) { this.envNote = envNote; }
}
