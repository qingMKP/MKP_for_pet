package com.mkp.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 宠物食谱。
 *
 * 与普通帖子最大的区别：它带结构化食材（名称 + 克数）和由系统算出的营养值，
 * 是可复现、可校验、可收藏的内容，而不是一段自由文本。
 */
@Data
@TableName("mkp_recipe")
public class Recipe {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String title;
    private String summary;
    /** 适用物种：猫 / 狗 / 通用 */
    private String species;
    /** 喂养目的：daily=日常 loss=减重 gain=增肌 digest=肠胃敏感 postop=术后恢复 */
    private String purpose;
    /** 食材清单 JSON：[{"name":"鸡胸肉","amountG":80}] */
    private String ingredientsJson;
    /** 制作步骤，一行一步 */
    private String steps;
    private String coverImage;
    /** 多图，逗号分隔 */
    private String images;
    /** 每餐份量（g） */
    private Integer portionG;
    /** 每日餐次 */
    private Integer mealsPerDay;
    /** 以下营养值全部由营养引擎按食材库计算，不来自模型 */
    private BigDecimal totalKcal;
    private BigDecimal proteinG;
    private BigDecimal fatG;
    private BigDecimal carbG;
    /** 钙磷比 */
    private BigDecimal caPRatio;
    /** 生成时的提示（禁忌剔除、热量偏差等），供详情页展示 */
    private String nutritionNote;
    /** 来源：ugc=用户自制 ai=AI 生成 */
    private String source;
    /** 0=草稿 1=已发布 2=已下架 */
    private Integer status;
    private Integer likeCount;
    private Integer favoriteCount;
    private Integer commentCount;
    private Integer viewCount;

    @TableLogic
    private Integer deleted;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
