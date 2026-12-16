package com.mkp.common.dto;

public class ReviewSaveDTO {
    private Long orderId;
    private Integer rating;
    private String content;
    /** 评价标签（可选，前端传数组/字符串均可，服务端会归一成逗号分隔） */
    private String tags;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
}
