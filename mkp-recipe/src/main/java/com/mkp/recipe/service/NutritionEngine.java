package com.mkp.recipe.service;

import com.mkp.common.dto.RecipeIngredientDetailVO;
import com.mkp.common.dto.RecipeNutritionVO;
import com.mkp.common.entity.PetProfile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 营养引擎：纯规则计算，不调模型、不碰数据库，可以单独写单元测试。
 *
 * 设计原则（答辩要点）：
 *   1. 热量只由「物种 + 体重 + 绝育 + 活动量 + 目的」算出来（RER/MER 经验公式）；
 *   2. 食谱的实际营养值必须回到食材库按克数折算，绝不采信模型报的数字；
 *   3. 达标判定 = 热量落在目标区间 + 钙磷比合理 + 无禁忌食材。
 */
@Component
public class NutritionEngine {

    public static final String PURPOSE_DAILY = "daily";
    public static final String PURPOSE_LOSS = "loss";
    public static final String PURPOSE_GAIN = "gain";
    public static final String PURPOSE_DIGEST = "digest";
    public static final String PURPOSE_POSTOP = "postop";

    /** 允许的热量偏差（±20%），超出即判定为不达标 */
    @Value("${mkp.recipe.ai.kcal-tolerance:0.2}")
    private double kcalTolerance;

    /** 静息能量需求 RER = 70 × 体重(kg)^0.75 */
    public BigDecimal rer(BigDecimal weightKg) {
        if (weightKg == null || weightKg.signum() <= 0) {
            throw new IllegalArgumentException("宠物档案缺少有效体重，无法计算热量");
        }
        double w = weightKg.doubleValue();
        return BigDecimal.valueOf(70 * Math.pow(w, 0.75)).setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * 能量系数。幼年、绝育、活动量只影响「日常」；减重/增肌/肠胃敏感/术后由目的直接决定，
     * 避免两个系数相乘得出不合理的极端值。
     */
    public double factor(PetProfile profile, String purpose) {
        String p = (purpose == null || purpose.isBlank()) ? PURPOSE_DAILY : purpose;
        switch (p) {
            case PURPOSE_LOSS:
                return 1.0;
            case PURPOSE_GAIN:
                return 1.8;
            case PURPOSE_DIGEST:
                return 1.2;
            case PURPOSE_POSTOP:
                return 1.3;
            default:
                boolean young = profile.getAgeMonth() != null
                        && profile.getAgeMonth() > 0 && profile.getAgeMonth() < 12;
                double base = young ? 3.0
                        : (profile.getNeutered() != null && profile.getNeutered() == 1 ? 1.6 : 1.8);
                int activity = profile.getActivity() == null ? 2 : profile.getActivity();
                double mul = activity <= 1 ? 0.9 : (activity >= 3 ? 1.1 : 1.0);
                return base * mul;
        }
    }

    /** 每日目标热量 MER = RER × 系数 */
    public BigDecimal targetKcal(PetProfile profile, String purpose) {
        return rer(profile.getWeightKg())
                .multiply(BigDecimal.valueOf(factor(profile, purpose)))
                .setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * 汇总食材明细，按物种营养标准给出四项结论：热量 / 蛋白供能比 / 脂肪供能比 / 钙磷比。
     *
     * 未匹配到食材库的条目营养值为 null，这里按 0 累加，同时计入 issues 提醒用户
     * （否则「没算进去」会被误判成「达标」）。
     */
    public RecipeNutritionVO calc(List<RecipeIngredientDetailVO> items, BigDecimal targetKcal, String species) {
        BigDecimal kcal = BigDecimal.ZERO;
        BigDecimal protein = BigDecimal.ZERO;
        BigDecimal fat = BigDecimal.ZERO;
        BigDecimal carb = BigDecimal.ZERO;
        BigDecimal calcium = BigDecimal.ZERO;
        BigDecimal phosphorus = BigDecimal.ZERO;
        boolean hasForbidden = false;
        int unmatched = 0;

        if (items != null) {
            for (RecipeIngredientDetailVO item : items) {
                if (item == null || item.getAmountG() == null) {
                    continue;
                }
                kcal = kcal.add(nz(item.getKcal()));
                protein = protein.add(nz(item.getProteinG()));
                fat = fat.add(nz(item.getFatG()));
                carb = carb.add(nz(item.getCarbG()));
                calcium = calcium.add(nz(item.getCalciumMg()));
                phosphorus = phosphorus.add(nz(item.getPhosphorusMg()));
                if (Boolean.TRUE.equals(item.getForbidden())) {
                    hasForbidden = true;
                }
                if (!Boolean.TRUE.equals(item.getMatched())) {
                    unmatched++;
                }
            }
        }

        NutritionStandard std = NutritionStandard.of(species);
        RecipeNutritionVO vo = new RecipeNutritionVO();
        vo.setTotalKcal(kcal.setScale(1, RoundingMode.HALF_UP));
        vo.setProteinG(protein.setScale(1, RoundingMode.HALF_UP));
        vo.setFatG(fat.setScale(1, RoundingMode.HALF_UP));
        vo.setCarbG(carb.setScale(1, RoundingMode.HALF_UP));
        vo.setCaPRatio(phosphorus.signum() > 0
                ? calcium.divide(phosphorus, 2, RoundingMode.HALF_UP) : null);
        vo.setCalciumMg(calcium.setScale(1, RoundingMode.HALF_UP));
        vo.setPhosphorusMg(phosphorus.setScale(1, RoundingMode.HALF_UP));
        vo.setTargetKcal(targetKcal);

        double k = kcal.doubleValue();
        if (k > 0) {
            // 供能占比：蛋白与碳水按 4 kcal/g，脂肪按 9 kcal/g
            vo.setProteinPct(pct(protein.doubleValue() * 4, k));
            vo.setFatPct(pct(fat.doubleValue() * 9, k));
            vo.setCarbPct(pct(carb.doubleValue() * 4, k));
        }

        // 1) 热量：没有目标热量时不做判定（详情页不携带宠物档案）
        boolean kcalOk = true;
        if (targetKcal != null && targetKcal.signum() > 0 && k > 0) {
            BigDecimal dev = kcal.subtract(targetKcal).abs()
                    .divide(targetKcal, 4, RoundingMode.HALF_UP);
            vo.setKcalDeviation(dev);
            if (dev.doubleValue() > kcalTolerance) {
                kcalOk = false;
            }
        }

        // 2) 蛋白 / 脂肪供能比：这是「热量达标但营养失衡」的主要拦截点
        boolean proteinOk = true;
        boolean fatOk = true;
        if (k > 0) {
            double proteinPct = vo.getProteinPct() == null ? 0 : vo.getProteinPct().doubleValue();
            double fatPct = vo.getFatPct() == null ? 0 : vo.getFatPct().doubleValue();
            proteinOk = proteinPct >= std.getProteinMin() && proteinPct <= std.getProteinMax();
            fatOk = fatPct >= std.getFatMin() && fatPct <= std.getFatMax();
        }

        // 3) 钙磷比（按物种区间）
        BigDecimal caP = vo.getCaPRatio();
        boolean caPOk = caP == null
                || (caP.doubleValue() >= std.getCaPMin() && caP.doubleValue() <= std.getCaPMax());

        List<String> issues = new ArrayList<>();
        if (!kcalOk) {
            issues.add("总热量 " + vo.getTotalKcal() + " kcal 偏离目标 " + targetKcal + " kcal 超过 "
                    + Math.round(kcalTolerance * 100) + "%");
        }
        if (!proteinOk) {
            issues.add("蛋白供能比 " + vo.getProteinPct() + "% 不在 " + fmt(std.getProteinMin())
                    + "~" + fmt(std.getProteinMax()) + "% 区间（" + speciesDesc(species) + "）");
        }
        if (!fatOk) {
            issues.add("脂肪供能比 " + vo.getFatPct() + "% 不在 " + fmt(std.getFatMin())
                    + "~" + fmt(std.getFatMax()) + "% 区间（" + speciesDesc(species) + "）");
        }
        if (!caPOk) {
            issues.add("钙磷比 " + caP + " 不在 " + fmt(std.getCaPMin())
                    + "~" + fmt(std.getCaPMax()) + " 区间（" + speciesDesc(species) + "）");
        }
        if (hasForbidden) {
            issues.add("含有宠物禁忌食材");
        }
        if (unmatched > 0) {
            issues.add("有 " + unmatched + " 种食材未收录，营养值未计入，结论可能偏乐观");
        }

        vo.setKcalOk(kcalOk);
        vo.setProteinOk(proteinOk);
        vo.setFatOk(fatOk);
        vo.setCaPOk(caPOk);
        vo.setIssues(issues);
        vo.setOk(issues.isEmpty());
        return vo;
    }

    /** 把结论翻译成人能看懂的提示，供详情页/生成结果展示 */
    public String summarize(RecipeNutritionVO vo) {
        if (vo == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (vo.getTotalKcal() != null && vo.getTargetKcal() != null) {
            sb.append("总热量 ").append(vo.getTotalKcal()).append(" kcal，目标 ")
                    .append(vo.getTargetKcal()).append(" kcal");
            if (vo.getKcalDeviation() != null) {
                BigDecimal pct = vo.getKcalDeviation().multiply(BigDecimal.valueOf(100))
                        .setScale(1, RoundingMode.HALF_UP);
                sb.append("（偏离 ").append(pct).append("%）");
            }
            sb.append("；");
        }
        if (vo.getCaPRatio() != null) {
            sb.append("钙磷比 ").append(vo.getCaPRatio()).append("；");
        }
        if (vo.getProteinPct() != null) {
            sb.append("蛋白供能 ").append(vo.getProteinPct()).append("%、脂肪供能 ")
                    .append(vo.getFatPct()).append("%");
        }
        if (vo.getIssues() != null && !vo.getIssues().isEmpty()) {
            sb.append("；未达标：").append(String.join("；", vo.getIssues()));
        }
        return sb.toString();
    }

    private String fmt(double v) {
        return BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }

    private String speciesDesc(String species) {
        return species == null || species.isBlank() ? "通用标准" : species + "标准";
    }

    private BigDecimal pct(double part, double total) {
        return BigDecimal.valueOf(part / total * 100).setScale(1, RoundingMode.HALF_UP);
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
