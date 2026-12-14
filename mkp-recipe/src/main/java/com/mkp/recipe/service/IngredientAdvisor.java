package com.mkp.recipe.service;

import com.mkp.common.dto.IngredientSuggestionVO;
import com.mkp.common.dto.RecipeNutritionVO;
import com.mkp.common.entity.Ingredient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 「还缺什么」的建议器：把营养缺口翻译成「买什么、买多少」。
 *
 * 这是「只用现有食材」模式的关键一环——如果现有食材凑不出达标方案，
 * 不能糊弄过去，也不能偷偷加料，而要明确告诉用户差多少、加什么能补上。
 */
@Component
public class IngredientAdvisor {

    private static final int MAX_SUGGESTIONS = 4;

    public List<IngredientSuggestionVO> suggest(RecipeNutritionVO nutrition, BigDecimal targetKcal,
                                                NutritionStandard std, List<Ingredient> library,
                                                String species) {
        List<IngredientSuggestionVO> list = new ArrayList<>();
        if (nutrition == null || library == null || library.isEmpty()) {
            return list;
        }
        Set<String> used = new LinkedHashSet<>();
        double target = targetKcal == null ? 0 : targetKcal.doubleValue();
        double kcal = nutrition.getTotalKcal() == null ? 0 : nutrition.getTotalKcal().doubleValue();
        double protein = nutrition.getProteinG() == null ? 0 : nutrition.getProteinG().doubleValue();
        double fat = nutrition.getFatG() == null ? 0 : nutrition.getFatG().doubleValue();

        // 1) 蛋白不足：按「每 100g 能提供的蛋白」排序，算出补齐缺口需要的克数
        if (target > 0 && nutrition.getProteinPct() != null
                && nutrition.getProteinPct().doubleValue() < std.getProteinMin()) {
            double needProtein = target * std.getProteinMin() / 100 / 4 - protein;
            if (needProtein > 1) {
                addBest(list, used, library, species, "meat", needProtein, 0.0,
                        "蛋白还差约 " + round(needProtein) + "g，可用它补上");
                if (list.isEmpty()) {
                    addBest(list, used, library, species, "fish", needProtein, 0.0,
                            "蛋白还差约 " + round(needProtein) + "g，可用它补上");
                }
            }
        }

        // 2) 钙磷比偏低：必须定向补「钙」，不能随便在 supplement 里挑一个
        if (nutrition.getCaPRatio() != null && nutrition.getCaPRatio().doubleValue() < std.getCaPMin()) {
            double currentP = nutrition.getPhosphorusMg() == null
                    ? 0 : nutrition.getPhosphorusMg().doubleValue();
            double currentCa = nutrition.getCalciumMg() == null
                    ? 0 : nutrition.getCalciumMg().doubleValue();
            // 目标钙（mg）= 磷 × 钙磷比下限；缺口 = 目标 − 当前
            double needCa = std.getCaPMin() * currentP - currentCa;
            if (needCa > 0) {
                addBestCalcium(list, used, library, species, needCa,
                        "钙磷比 " + nutrition.getCaPRatio() + " 偏低，需要补约 " + round(needCa) + "mg 钙");
            } else {
                addTextHint(list, "钙磷比 " + nutrition.getCaPRatio() + " 偏低：增加含钙食材，或减少高磷食材（内脏、蛋黄）");
            }
        }

        // 3) 脂肪不足：鱼油/肉类少量补
        if (target > 0 && nutrition.getFatPct() != null
                && nutrition.getFatPct().doubleValue() < std.getFatMin()) {
            double needFat = target * std.getFatMin() / 100 / 9 - fat;
            if (needFat > 1) {
                boolean added = addBest(list, used, library, species, "supplement", 0.0, needFat,
                        "脂肪供能偏低，加一点它补脂肪");
                if (!added) {
                    addBest(list, used, library, species, "meat", 0.0, needFat,
                            "脂肪供能偏低，可用它提高脂肪比例");
                }
            }
        }

        // 4) 热量不足：优先主食类
        if (target > 0 && kcal < target * (1 - 0.2)) {
            double needKcal = target - kcal;
            addBest(list, used, library, species, "grain", 0.0, 0.0,
                    "热量还差约 " + round(needKcal) + " kcal，加主食类补足");
            // 用热量缺口反推克数
            if (!list.isEmpty()) {
                IngredientSuggestionVO last = list.get(list.size() - 1);
                Ingredient ing = find(library, last.getName());
                if (ing != null && ing.getKcal() != null && ing.getKcal().signum() > 0) {
                    last.setAmountG(BigDecimal.valueOf(needKcal)
                            .multiply(BigDecimal.valueOf(100))
                            .divide(ing.getKcal(), 0, RoundingMode.HALF_UP));
                }
            }
        }

        // 5) 超标提醒（不推荐食材，只给方向）
        if (nutrition.getProteinPct() != null
                && nutrition.getProteinPct().doubleValue() > std.getProteinMax()) {
            addTextHint(list, "蛋白供能 " + nutrition.getProteinPct() + "% 偏高：减少肉类比例，增加主食/蔬菜");
        }
        if (nutrition.getFatPct() != null
                && nutrition.getFatPct().doubleValue() > std.getFatMax()) {
            addTextHint(list, "脂肪供能 " + nutrition.getFatPct() + "% 偏高：换用更瘦的部位，或减少补充剂");
        }
        return list;
    }

    /**
     * 「补钙」专用：按每 100g 的钙含量挑，而不是按热量或蛋白密度。
     * 用钙缺口反推克数，并优先选 supplement 类（蛋壳粉这类纯钙源不会顺带引入大量磷）。
     */
    private void addBestCalcium(List<IngredientSuggestionVO> out, Set<String> used,
                                List<Ingredient> library, String species, double needCaMg, String reason) {
        Ingredient best = null;
        for (Ingredient ing : library) {
            if (ing.getForbidden() != null && ing.getForbidden() == 1) {
                continue;
            }
            if (!speciesAllowed(ing, species) || used.contains(ing.getName())) {
                continue;
            }
            if (ing.getCalciumMg() == null || ing.getCalciumMg().signum() <= 0) {
                continue;
            }
            if (best == null || ing.getCalciumMg().compareTo(best.getCalciumMg()) > 0) {
                best = ing;
            }
        }
        if (best == null) {
            addTextHint(out, reason + "（营养库里没有合适的补钙食材，建议咨询兽医选用钙制剂）");
            return;
        }
        IngredientSuggestionVO vo = new IngredientSuggestionVO();
        vo.setName(best.getName());
        vo.setCategory(best.getCategory());
        vo.setReason(reason);
        vo.setAmountG(BigDecimal.valueOf(needCaMg)
                .multiply(BigDecimal.valueOf(100))
                .divide(best.getCalciumMg(), 2, RoundingMode.HALF_UP));
        out.add(vo);
        used.add(best.getName());
    }

    /** 在指定分类里挑「营养密度最高」的一种，并算出补齐缺口所需的克数 */
    private boolean addBest(List<IngredientSuggestionVO> out, Set<String> used,
                            List<Ingredient> library, String species, String category,
                            double needProtein, double needFat, String reason) {
        List<Ingredient> candidates = new ArrayList<>();
        for (Ingredient ing : library) {
            if (ing.getCategory() == null || !ing.getCategory().equals(category)) {
                continue;
            }
            if (ing.getForbidden() != null && ing.getForbidden() == 1) {
                continue;
            }
            if (!speciesAllowed(ing, species)) {
                continue;
            }
            if (used.contains(ing.getName())) {
                continue;
            }
            candidates.add(ing);
        }
        if (candidates.isEmpty()) {
            return false;
        }
        candidates.sort(Comparator.comparingDouble((Ingredient i) -> density(i, needProtein, needFat)).reversed());
        Ingredient best = candidates.get(0);

        IngredientSuggestionVO vo = new IngredientSuggestionVO();
        vo.setName(best.getName());
        vo.setCategory(best.getCategory());
        vo.setReason(reason);
        vo.setAmountG(estimateGram(best, needProtein, needFat));
        out.add(vo);
        used.add(best.getName());
        return true;
    }

    private void addTextHint(List<IngredientSuggestionVO> out, String text) {
        if (out.size() >= MAX_SUGGESTIONS + 2) {
            return;
        }
        IngredientSuggestionVO vo = new IngredientSuggestionVO();
        vo.setName("调整建议");
        vo.setReason(text);
        out.add(vo);
    }

    /** 营养密度：每 100g 能提供多少目标营养素（蛋白或脂肪），都没有则按热量 */
    private double density(Ingredient ing, double needProtein, double needFat) {
        if (needProtein > 0 && ing.getProteinG() != null) {
            return ing.getProteinG().doubleValue();
        }
        if (needFat > 0 && ing.getFatG() != null) {
            return ing.getFatG().doubleValue();
        }
        return ing.getKcal() == null ? 0 : ing.getKcal().doubleValue();
    }

    private BigDecimal estimateGram(Ingredient ing, double needProtein, double needFat) {
        if (needProtein > 0 && ing.getProteinG() != null && ing.getProteinG().signum() > 0) {
            return BigDecimal.valueOf(needProtein * 100)
                    .divide(ing.getProteinG(), 0, RoundingMode.HALF_UP);
        }
        if (needFat > 0 && ing.getFatG() != null && ing.getFatG().signum() > 0) {
            return BigDecimal.valueOf(needFat * 100)
                    .divide(ing.getFatG(), 0, RoundingMode.HALF_UP);
        }
        return null;
    }

    private Ingredient find(List<Ingredient> library, String name) {
        for (Ingredient ing : library) {
            if (ing.getName() != null && ing.getName().equals(name)) {
                return ing;
            }
        }
        return null;
    }

    private boolean speciesAllowed(Ingredient ing, String species) {
        String scope = ing.getSpeciesScope();
        if (scope == null || scope.isBlank() || "all".equalsIgnoreCase(scope)) {
            return true;
        }
        return species != null && scope.contains(species);
    }

    private double round(double v) {
        return BigDecimal.valueOf(v).setScale(0, RoundingMode.HALF_UP).doubleValue();
    }
}
