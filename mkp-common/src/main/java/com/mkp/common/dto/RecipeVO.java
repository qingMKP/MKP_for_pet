package com.mkp.common.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 食谱卡片（列表页用） */
@Data
public class RecipeVO {
    private Long id;
    private Long userId;
    private String authorName;
    private String authorAvatar;
    private String title;
    private String summary;
    private String species;
    private String purpose;
    private String coverImage;
    private Integer portionG;
    private Integer mealsPerDay;
    private BigDecimal totalKcal;
    private BigDecimal proteinG;
    private BigDecimal fatG;
    private BigDecimal carbG;
    private String source;
    private Integer status;
    private Integer likeCount;
    private Integer favoriteCount;
    private Integer commentCount;
    private Integer viewCount;
    /** 当前登录用户是否已点赞 / 已收藏 */
    private Boolean liked;
    private Boolean favorited;
    /** 是否本人发布的（决定能否编辑 / 下架） */
    private Boolean mine;
    private LocalDateTime createTime;
    /** 列表页展示的食材名摘要 */
    private List<String> ingredientNames;
}
