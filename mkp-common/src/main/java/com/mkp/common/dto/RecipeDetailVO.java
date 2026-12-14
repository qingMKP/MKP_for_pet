package com.mkp.common.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.util.List;

/** 食谱详情：在卡片基础上补食材明细、步骤、营养结论与生成提示 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RecipeDetailVO extends RecipeVO {
    private List<String> images;
    private List<RecipeIngredientDetailVO> ingredients;
    private String steps;
    private RecipeNutritionVO nutrition;
    private String nutritionNote;
    private BigDecimal caPRatio;
}
