package com.mkp.common.dto;

import lombok.Data;

import java.util.List;

/**
 * AI 配餐结果。
 * 模型只提供 title / summary / ingredients / steps / portionG / mealsPerDay，
 * 营养值与 warnings 全部由营养引擎计算校验后补齐。
 */
@Data
public class RecipeAiResultVO {
    private String title;
    private String summary;
    private List<RecipeIngredientDetailVO> ingredients;
    private List<String> steps;
    private Integer portionG;
    private Integer mealsPerDay;
    private RecipeNutritionVO nutrition;
    /** 校验中发现的问题（禁忌剔除、热量偏差、食材未收录等），前端要显式展示 */
    private List<String> warnings;
    /* ---------- 「只用现有食材」模式的结果说明 ---------- */
    /** 本次是否启用了「只用已有食材」的硬约束 */
    private Boolean onlyExisting;
    /** 实际用到的自有食材名称 */
    private List<String> usedExisting;
    /** 被忽略的自有食材（禁忌食材或营养库未收录） */
    private List<String> ignoredExisting;
    /** 现有食材是否足够达标 */
    private Boolean enough;
    /** 缺什么、该补什么 */
    private List<String> shortageHints;
    /** 建议补充的具体食材（含克数与原因） */
    private List<IngredientSuggestionVO> suggestions;
    /** ai = 模型生成；rule = 模型不可用时的规则兜底 */
    private String source;
}
