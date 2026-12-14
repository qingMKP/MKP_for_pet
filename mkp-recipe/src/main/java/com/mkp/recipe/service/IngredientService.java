package com.mkp.recipe.service;

import com.mkp.common.dto.RecipeIngredientDetailVO;
import com.mkp.common.dto.RecipeIngredientItem;
import com.mkp.common.entity.Ingredient;
import com.mkp.common.result.R;

import java.util.List;

public interface IngredientService {

    R<List<Ingredient>> list(String category, String keyword);

    /**
     * 把「名称 + 克数」翻译成带营养值的明细。
     * 未收录的食材不抛异常，而是打进 warnings 由前端提示，
     * 避免一份食谱因为一个词写错就存不下来。
     */
    List<RecipeIngredientDetailVO> buildDetails(List<RecipeIngredientItem> items, List<String> warnings);
}
