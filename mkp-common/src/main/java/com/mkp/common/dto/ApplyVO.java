package com.mkp.common.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class ApplyVO {
    private Long id;
    private Long postingId;
    private Long applicantId;
    private String message;
    /** 寄养环境：照片 / 地址 / 电话 / 说明，雇主在决定接受前就能看到 */
    private List<String> envImages;
    private String address;
    private String contactPhone;
    private String envNote;
    /** 申请人信息（雇主选人时参考） */
    private String applicantName;
    private String applicantAvatar;
    /** 申请人历史被评价的平均分与数量 */
    private BigDecimal applicantRating;
    private Integer applicantReviewCount;
    private Integer status;
    private LocalDateTime createTime;
    // 发布单快照（列表展示用）
    private String postingPetName;
    private String postingImage;
    private Integer postingCategory;
    private Integer postingDirection;
    private BigDecimal postingPrice;
    private Integer postingPriceUnit;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPostingId() { return postingId; }
    public void setPostingId(Long postingId) { this.postingId = postingId; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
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
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
    public String getApplicantAvatar() { return applicantAvatar; }
    public void setApplicantAvatar(String applicantAvatar) { this.applicantAvatar = applicantAvatar; }
    public BigDecimal getApplicantRating() { return applicantRating; }
    public void setApplicantRating(BigDecimal applicantRating) { this.applicantRating = applicantRating; }
    public Integer getApplicantReviewCount() { return applicantReviewCount; }
    public void setApplicantReviewCount(Integer applicantReviewCount) { this.applicantReviewCount = applicantReviewCount; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getPostingPetName() { return postingPetName; }
    public void setPostingPetName(String postingPetName) { this.postingPetName = postingPetName; }
    public String getPostingImage() { return postingImage; }
    public void setPostingImage(String postingImage) { this.postingImage = postingImage; }
    public Integer getPostingCategory() { return postingCategory; }
    public void setPostingCategory(Integer postingCategory) { this.postingCategory = postingCategory; }
    public Integer getPostingDirection() { return postingDirection; }
    public void setPostingDirection(Integer postingDirection) { this.postingDirection = postingDirection; }
    public BigDecimal getPostingPrice() { return postingPrice; }
    public void setPostingPrice(BigDecimal postingPrice) { this.postingPrice = postingPrice; }
    public Integer getPostingPriceUnit() { return postingPriceUnit; }
    public void setPostingPriceUnit(Integer postingPriceUnit) { this.postingPriceUnit = postingPriceUnit; }
}
