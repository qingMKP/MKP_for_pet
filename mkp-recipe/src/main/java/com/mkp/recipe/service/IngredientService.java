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

    /* ==================== 后台管理 ==================== */

    R<com.mkp.common.dto.PageResult<Ingredient>> adminList(String keyword, String category,
                                                          Integer page, Integer size);

    /** id 为空是新增，否则是编辑；名称唯一 */
    R<Ingredient> save(Long id, Ingredient body);

    R<Void> remove(Long id);

    /* ---------- 给 AI 配餐用的匹配 ---------- */

    /** 按名称/别名在营养库里找一种食材，找不到返回 null */
    Ingredient findByName(String name);

    /**
     * 把用户填写的「家里已有食材」映射成营养库条目。
     * 匹配不上的、以及被标记为禁忌的，会写进 ignored 由上层提示用户。
     */
    List<Ingredient> matchExisting(List<String> names, List<String> ignored);
}
