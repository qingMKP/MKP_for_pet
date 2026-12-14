package com.mkp.common.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 一份食谱的营养汇总与达标结论（全部由营养引擎计算） */
@Data
public class RecipeNutritionVO {
    private BigDecimal totalKcal;
    private BigDecimal proteinG;
    private BigDecimal fatG;
    private BigDecimal carbG;
    private BigDecimal caPRatio;
    /** 蛋白/脂肪/碳水供能占比（%） */
    private BigDecimal proteinPct;
    private BigDecimal fatPct;
    private BigDecimal carbPct;
    /** 该宠物在该目的下的每日目标热量（MER） */
    private BigDecimal targetKcal;
    /** 相对目标的偏差比例，0.1 表示超出 10% */
    private BigDecimal kcalDeviation;
    /** 是否全部达标（热量、钙磷比、无禁忌食材） */
    private Boolean ok;
}
