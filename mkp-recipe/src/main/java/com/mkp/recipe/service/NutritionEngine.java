package com.mkp.recipe.service;

import com.mkp.common.dto.RecipeIngredientDetailVO;
import com.mkp.common.dto.RecipeNutritionVO;
import com.mkp.common.entity.PetProfile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

    @Value("${mkp.recipe.ai.ca-p-min:1.0}")
    private double caPMin;

    @Value("${mkp.recipe.ai.ca-p-max:2.0}")
    private double caPMax;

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
     * 汇总食材明细，得出营养结论。
     * 未匹配到食材库的条目营养值为 null，这里按 0 累加；是否提示由调用方按 matched 字段补 warning。
     */
    public RecipeNutritionVO calc(List<RecipeIngredientDetailVO> items, BigDecimal targetKcal) {
        BigDecimal kcal = BigDecimal.ZERO;
        BigDecimal protein = BigDecimal.ZERO;
        BigDecimal fat = BigDecimal.ZERO;
        BigDecimal carb = BigDecimal.ZERO;
        BigDecimal calcium = BigDecimal.ZERO;
        BigDecimal phosphorus = BigDecimal.ZERO;
        boolean hasForbidden = false;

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
            }
        }

        RecipeNutritionVO vo = new RecipeNutritionVO();
        vo.setTotalKcal(kcal.setScale(1, RoundingMode.HALF_UP));
        vo.setProteinG(protein.setScale(1, RoundingMode.HALF_UP));
        vo.setFatG(fat.setScale(1, RoundingMode.HALF_UP));
        vo.setCarbG(carb.setScale(1, RoundingMode.HALF_UP));
        vo.setCaPRatio(phosphorus.signum() > 0
                ? calcium.divide(phosphorus, 2, RoundingMode.HALF_UP) : null);
        vo.setTargetKcal(targetKcal);

        double k = kcal.doubleValue();
        if (k > 0) {
            // 供能占比：蛋白与碳水按 4 kcal/g，脂肪按 9 kcal/g
            vo.setProteinPct(pct(protein.doubleValue() * 4, k));
            vo.setFatPct(pct(fat.doubleValue() * 9, k));
            vo.setCarbPct(pct(carb.doubleValue() * 4, k));
        }

        boolean ok = true;
        if (targetKcal != null && targetKcal.signum() > 0 && k > 0) {
            BigDecimal dev = kcal.subtract(targetKcal).abs()
                    .divide(targetKcal, 4, RoundingMode.HALF_UP);
            vo.setKcalDeviation(dev);
            if (dev.doubleValue() > kcalTolerance) {
                ok = false;
            }
        }
        BigDecimal caP = vo.getCaPRatio();
        if (caP != null && (caP.doubleValue() < caPMin || caP.doubleValue() > caPMax)) {
            ok = false;
        }
        if (hasForbidden) {
            ok = false;
        }
        vo.setOk(ok);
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
            sb.append("钙磷比 ").append(vo.getCaPRatio());
        }
        return sb.toString();
    }

    private BigDecimal pct(double part, double total) {
        return BigDecimal.valueOf(part / total * 100).setScale(1, RoundingMode.HALF_UP);
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
