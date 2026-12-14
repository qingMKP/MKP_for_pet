package com.mkp.recipe.service;

import com.mkp.common.dto.RecipeIngredientDetailVO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 份量合理性规则：营养达标不代表方案可执行。
 *
 * 典型反例：5kg 的猫，模型为了凑够 374 kcal 给出「南瓜 1442g」——
 * 热量算是对了，但现实中没有哪只猫一天能吃掉 1.4kg 南瓜，而且单一食材占比 100%。
 *
 * 所以补两条与营养无关、但与「能不能照着喂」直接相关的硬约束：
 *   1. 单一食材不超过总克数的 50%（强制多样化，避免全南瓜/全鸡胸）；
 *   2. 一天总克数不超过体重的 8%（5kg 猫约 400g/天，是常识区间上限）。
 */
@Component
public class PortionRule {

    public static final double MAX_SINGLE_SHARE = 0.5;
    public static final double MAX_DAILY_WEIGHT_RATIO = 0.08;

    /** 该体重下一天允许的最大克数 */
    public BigDecimal maxDailyGram(BigDecimal weightKg) {
        if (weightKg == null || weightKg.signum() <= 0) {
            return null;
        }
        return weightKg.multiply(BigDecimal.valueOf(1000 * MAX_DAILY_WEIGHT_RATIO))
                .setScale(0, RoundingMode.HALF_UP);
    }

    /** 返回违规说明；空列表表示份量合理。与营养校验分开，便于单独测试与调参。 */
    public List<String> check(List<RecipeIngredientDetailVO> items, BigDecimal weightKg) {
        List<String> issues = new ArrayList<>();
        if (items == null || items.isEmpty()) {
            return issues;
        }
        BigDecimal total = BigDecimal.ZERO;
        for (RecipeIngredientDetailVO item : items) {
            if (item != null && item.getAmountG() != null) {
                total = total.add(item.getAmountG());
            }
        }
        if (total.signum() <= 0) {
            return issues;
        }

        BigDecimal max = maxDailyGram(weightKg);
        if (max != null && total.compareTo(max) > 0) {
            issues.add("一天总克数 " + total.setScale(0, RoundingMode.HALF_UP) + "g 超过上限 "
                    + max + "g（体重的 8%）");
        }

        for (RecipeIngredientDetailVO item : items) {
            if (item == null || item.getAmountG() == null) {
                continue;
            }
            double share = item.getAmountG().doubleValue() / total.doubleValue();
            if (share > MAX_SINGLE_SHARE) {
                BigDecimal pct = BigDecimal.valueOf(share * 100).setScale(0, RoundingMode.HALF_UP);
                issues.add("「" + item.getName() + "」占总克数 " + pct + "%，单一食材不应超过 50%");
            }
        }
        return issues;
    }
}
