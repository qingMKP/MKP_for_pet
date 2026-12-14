package com.mkp.recipe.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mkp.common.dto.RecipeIngredientDetailVO;
import com.mkp.common.dto.RecipeIngredientItem;
import com.mkp.common.entity.Ingredient;
import com.mkp.common.result.R;
import com.mkp.recipe.mapper.IngredientMapper;
import com.mkp.recipe.service.IngredientService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class IngredientServiceImpl implements IngredientService {

    private final IngredientMapper ingredientMapper;

    public IngredientServiceImpl(IngredientMapper ingredientMapper) {
        this.ingredientMapper = ingredientMapper;
    }

    @Override
    public R<List<Ingredient>> list(String category, String keyword) {
        LambdaQueryWrapper<Ingredient> wrapper = new LambdaQueryWrapper<Ingredient>()
                .orderByAsc(Ingredient::getCategory)
                .orderByAsc(Ingredient::getId);
        if (category != null && !category.isBlank()) {
            wrapper.eq(Ingredient::getCategory, category);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(Ingredient::getName, keyword)
                    .or().like(Ingredient::getAlias, keyword));
        }
        return R.ok(ingredientMapper.selectList(wrapper));
    }

    @Override
    public List<RecipeIngredientDetailVO> buildDetails(List<RecipeIngredientItem> items, List<String> warnings) {
        List<Ingredient> all = ingredientMapper.selectList(null);
        List<RecipeIngredientDetailVO> result = new ArrayList<>();
        if (items == null) {
            return result;
        }
        for (RecipeIngredientItem item : items) {
            if (item == null || item.getName() == null || item.getName().isBlank()) {
                continue;
            }
            BigDecimal amount = item.getAmountG() == null ? BigDecimal.ZERO : item.getAmountG();
            Ingredient ing = match(all, item.getName());

            RecipeIngredientDetailVO vo = new RecipeIngredientDetailVO();
            vo.setName(item.getName().trim());
            vo.setAmountG(amount);

            if (ing == null) {
                vo.setMatched(false);
                vo.setForbidden(false);
                if (warnings != null) {
                    warnings.add("食材「" + item.getName().trim() + "」不在营养库中，营养值未计入，建议换成库内已有食材");
                }
            } else {
                vo.setMatched(true);
                vo.setForbidden(ing.getForbidden() != null && ing.getForbidden() == 1);
                vo.setForbiddenReason(ing.getForbiddenReason());
                vo.setKcal(scale(ing.getKcal(), amount));
                vo.setProteinG(scale(ing.getProteinG(), amount));
                vo.setFatG(scale(ing.getFatG(), amount));
                vo.setCarbG(scale(ing.getCarbG(), amount));
                vo.setCalciumMg(scale(ing.getCalciumMg(), amount));
                vo.setPhosphorusMg(scale(ing.getPhosphorusMg(), amount));
                if (vo.getForbidden() && warnings != null) {
                    warnings.add("「" + ing.getName() + "」属于宠物禁忌食材"
                            + (ing.getForbiddenReason() == null ? "" : "（" + ing.getForbiddenReason() + "）")
                            + "，已标记，请务必删除");
                }
            }
            result.add(vo);
        }
        return result;
    }

    /** 每 100g 营养值 × 克数 / 100 */
    private BigDecimal scale(BigDecimal per100, BigDecimal amountG) {
        if (per100 == null) {
            return null;
        }
        return per100.multiply(amountG).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /** 三级匹配：精确名 → 别名精确 → 互相包含（模型可能写成「鸡胸」「鸡脯肉」） */
    private Ingredient match(List<Ingredient> all, String raw) {
        String key = raw.trim().toLowerCase(Locale.ROOT);

        for (Ingredient ing : all) {
            if (ing.getName() != null && ing.getName().toLowerCase(Locale.ROOT).equals(key)) {
                return ing;
            }
        }
        for (Ingredient ing : all) {
            for (String alias : splitAlias(ing.getAlias())) {
                if (alias.equals(key)) {
                    return ing;
                }
            }
        }
        for (Ingredient ing : all) {
            if (ing.getName() == null) {
                continue;
            }
            String name = ing.getName().toLowerCase(Locale.ROOT);
            if (key.contains(name) || name.contains(key)) {
                return ing;
            }
            for (String alias : splitAlias(ing.getAlias())) {
                if (key.contains(alias) || alias.contains(key)) {
                    return ing;
                }
            }
        }
        return null;
    }

    private List<String> splitAlias(String alias) {
        List<String> list = new ArrayList<>();
        if (alias == null || alias.isBlank()) {
            return list;
        }
        for (String s : alias.split("[,，、;；\\s]+")) {
            if (!s.isBlank()) {
                list.add(s.toLowerCase(Locale.ROOT));
            }
        }
        return list;
    }
}
