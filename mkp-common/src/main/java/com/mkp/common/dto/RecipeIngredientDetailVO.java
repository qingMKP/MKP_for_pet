package com.mkp.common.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 食材 + 折算后的营养值（按克数等比换算自食材库每 100g 数据） */
@Data
public class RecipeIngredientDetailVO {
    private String name;
    private BigDecimal amountG;
    private BigDecimal kcal;
    private BigDecimal proteinG;
    private BigDecimal fatG;
    private BigDecimal carbG;
    private BigDecimal calciumMg;
    private BigDecimal phosphorusMg;
    /** 是否在食材营养库里匹配到（匹配不到时营养值为 null，前端要提示） */
    private Boolean matched;
    private Boolean forbidden;
    private String forbiddenReason;
}
