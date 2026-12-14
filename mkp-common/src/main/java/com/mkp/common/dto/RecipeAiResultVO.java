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
    /** ai = 模型生成；rule = 模型不可用时的规则兜底 */
    private String source;
}
