package com.mkp.recipe.service;

/**
 * 物种营养标准（按「供能比」判定）。
 *
 * 为什么不能只看总热量：一份 360 kcal 的配方可以全是鸡胸肉，热量达标但营养结构完全失衡。
 * 所以判定要三条同时成立——总热量落在区间、蛋白/脂肪供能比落在区间、钙磷比合理。
 *
 * 数值取常见的宠物营养参考区间（供能比口径），用于工程校验，不作为临床或处方依据。
 */
public final class NutritionStandard {

    /** 蛋白供能比下限（%） */
    private final double proteinMin;
    private final double proteinMax;
    private final double fatMin;
    private final double fatMax;
    private final double caPMin;
    private final double caPMax;

    private NutritionStandard(double proteinMin, double proteinMax,
                             double fatMin, double fatMax,
                             double caPMin, double caPMax) {
        this.proteinMin = proteinMin;
        this.proteinMax = proteinMax;
        this.fatMin = fatMin;
        this.fatMax = fatMax;
        this.caPMin = caPMin;
        this.caPMax = caPMax;
    }

    /** 猫：肉食动物，蛋白需求更高，钙磷比更严（1.0~1.5） */
    private static final NutritionStandard CAT =
            new NutritionStandard(35, 55, 18, 35, 1.0, 1.5);

    /** 犬：杂食偏肉，蛋白区间更宽，钙磷比 1.0~2.0 */
    private static final NutritionStandard DOG =
            new NutritionStandard(22, 40, 12, 30, 1.0, 2.0);

    /** 通用 / 其他物种：取两者并集 */
    private static final NutritionStandard GENERAL =
            new NutritionStandard(25, 50, 15, 30, 1.0, 2.0);

    public static NutritionStandard of(String species) {
        if (species == null) {
            return GENERAL;
        }
        String s = species.trim();
        if (s.contains("猫")) {
            return CAT;
        }
        if (s.contains("狗") || s.contains("犬")) {
            return DOG;
        }
        return GENERAL;
    }

    public double getProteinMin() { return proteinMin; }
    public double getProteinMax() { return proteinMax; }
    public double getFatMin() { return fatMin; }
    public double getFatMax() { return fatMax; }
    public double getCaPMin() { return caPMin; }
    public double getCaPMax() { return caPMax; }
}
