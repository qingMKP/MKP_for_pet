package com.mkp.recipe.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mkp.common.dto.RecipeAiRequestDTO;
import com.mkp.common.dto.RecipeAiResultVO;
import com.mkp.common.dto.RecipeIngredientDetailVO;
import com.mkp.common.dto.RecipeIngredientItem;
import com.mkp.common.dto.RecipeNutritionVO;
import lombok.Data;

import com.mkp.common.entity.Ingredient;
import com.mkp.common.entity.PetProfile;
import com.mkp.common.exception.BizException;
import com.mkp.common.result.R;
import com.mkp.recipe.mapper.IngredientMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 配餐生成。
 *
 * 分工是这条链路的核心：
 *   模型负责「创意」——组合哪些食材、各多少克、怎么做；
 *   系统负责「正确性」——禁忌食材剔除、营养值反算、热量/钙磷比达标判定、不合格带原因重写。
 * 模型报的热量数字一律不采信，全部用食材库重算。
 */
@Service
public class RecipeAiService {

    private static final Logger log = LoggerFactory.getLogger(RecipeAiService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String SYSTEM_PROMPT =
            "你是资深的宠物营养师。你的任务是根据宠物的身体数据和喂养目标，给出一天份的自制食谱。\n"
            + "硬性要求：\n"
            + "1. 只输出一个 JSON 对象，不要输出任何解释文字、不要用 Markdown 代码块包裹；\n"
            + "2. 只能使用我给你的「可用食材」清单里的食材，不要发明清单外的食材；\n"
            + "3. 严禁使用任何禁忌食材（清单里会标注）；\n"
            + "4. 不要自己计算热量，只给出每种食材的克数，营养由系统计算；\n"
            + "5. 步骤要具体可执行，一步一句话。";

    /**
     * 模型输出对应的结构。和 RecipeSaveDTO 分开是有意的：
     * 模型吐的是「步骤数组」，而表单里步骤是一段文本，硬塞进同一个类会互相打架。
     */
    @Data
    public static class AiDraft {
        private String title;
        private String summary;
        private List<RecipeIngredientItem> ingredients;
        private List<String> steps;
        private Integer portionG;
        private Integer mealsPerDay;
    }

    private final ChatClient chatClient;
    private final PetProfileService petProfileService;
    private final IngredientService ingredientService;
    private final IngredientMapper ingredientMapper;
    private final NutritionEngine nutritionEngine;

    @Value("${mkp.recipe.ai.enabled:true}")
    private boolean enabled;

    @Value("${mkp.recipe.ai.max-retry:1}")
    private int maxRetry;

    public RecipeAiService(ChatClient.Builder chatClientBuilder,
                           PetProfileService petProfileService,
                           IngredientService ingredientService,
                           IngredientMapper ingredientMapper,
                           NutritionEngine nutritionEngine) {
        this.chatClient = chatClientBuilder.build();
        this.petProfileService = petProfileService;
        this.ingredientService = ingredientService;
        this.ingredientMapper = ingredientMapper;
        this.nutritionEngine = nutritionEngine;
    }

    public R<RecipeAiResultVO> generate(Long userId, RecipeAiRequestDTO req) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        if (!enabled) {
            return R.fail("AI 配餐功能未开启，可以手动填写食谱");
        }
        if (req == null || req.getProfileId() == null) {
            return R.fail("请先选择一只宠物（AI 配餐需要体重与绝育信息）");
        }
        PetProfile profile = petProfileService.getOwned(userId, req.getProfileId());
        if (profile.getWeightKg() == null || profile.getWeightKg().signum() <= 0) {
            return R.fail("宠物档案缺少体重，无法计算每日热量");
        }

        String purpose = (req.getPurpose() == null || req.getPurpose().isBlank())
                ? NutritionEngine.PURPOSE_DAILY : req.getPurpose();
        BigDecimal target = nutritionEngine.targetKcal(profile, purpose);
        List<Ingredient> library = ingredientMapper.selectList(null);

        List<String> warnings = new ArrayList<>();
        String feedback = null;
        for (int attempt = 0; attempt <= Math.max(0, maxRetry); attempt++) {
            AiDraft draft;
            try {
                draft = callModel(profile, purpose, target, req, library, feedback);
            } catch (Exception e) {
                log.warn("AI 配餐调用失败，降级为规则生成：{}", e.getMessage());
                RecipeAiResultVO fallback = ruleFallback(profile, purpose, target, library);
                fallback.getWarnings().add(0, "AI 服务暂不可用，已按营养规则生成基础方案，建议自行调整食材");
                return R.ok(fallback);
            }
            if (draft == null || draft.getIngredients() == null || draft.getIngredients().isEmpty()) {
                feedback = "上一次输出无法解析为约定的 JSON 结构，请严格按 schema 输出";
                continue;
            }

            // 禁忌食材：从模型输出里直接剔除，绝不落库
            List<RecipeIngredientItem> safe = new ArrayList<>();
            List<String> attemptWarnings = new ArrayList<>();
            for (RecipeIngredientItem item : draft.getIngredients()) {
                Ingredient ing = findByName(library, item.getName());
                if (ing != null && ing.getForbidden() != null && ing.getForbidden() == 1) {
                    attemptWarnings.add("已剔除禁忌食材「" + ing.getName() + "」"
                            + (ing.getForbiddenReason() == null ? "" : "（" + ing.getForbiddenReason() + "）"));
                    continue;
                }
                safe.add(item);
            }
            if (safe.isEmpty()) {
                feedback = "输出的食材全部是禁忌食材，请重新从可用食材清单中选择";
                continue;
            }

            List<RecipeIngredientDetailVO> details = ingredientService.buildDetails(safe, attemptWarnings);
            RecipeNutritionVO nutrition = nutritionEngine.calc(details, target);

            if (!Boolean.TRUE.equals(nutrition.getOk()) && attempt < maxRetry) {
                feedback = buildFeedback(nutrition, attemptWarnings);
                warnings.addAll(attemptWarnings);
                continue;
            }

            warnings.addAll(attemptWarnings);
            if (nutrition.getKcalDeviation() != null
                    && nutrition.getKcalDeviation().doubleValue() > 0.2) {
                warnings.add("总热量与目标偏差较大，建议按提示调整克数");
            }
            if (Boolean.FALSE.equals(nutrition.getOk())) {
                warnings.add("该方案未完全达标，发布前请调整食材比例");
            }
            return R.ok(toResult(draft, details, nutrition, warnings, "ai"));
        }

        // 重写次数用尽：不假装成功，直接返回可编辑草案并说明原因
        RecipeAiResultVO fallback = ruleFallback(profile, purpose, target, library);
        fallback.getWarnings().addAll(warnings);
        fallback.getWarnings().add(0, "AI 多次输出未达标，已改为按营养规则生成的方案，请手动调整");
        return R.ok(fallback);
    }

    private AiDraft callModel(PetProfile profile, String purpose, BigDecimal target,
                                    RecipeAiRequestDTO req, List<Ingredient> library, String feedback) {
        String user = buildPrompt(profile, purpose, target, req, library, feedback);
        String raw = chatClient.prompt().system(SYSTEM_PROMPT).user(user).call().content();
        log.info("AI 配餐原始输出长度：{}", raw == null ? 0 : raw.length());
        return parseJson(raw);
    }

    private String buildPrompt(PetProfile profile, String purpose, BigDecimal target,
                               RecipeAiRequestDTO req, List<Ingredient> library, String feedback) {
        StringBuilder sb = new StringBuilder();
        sb.append("【宠物信息】\n");
        sb.append("- 昵称：").append(nvl(profile.getName())).append("\n");
        sb.append("- 物种：").append(nvl(profile.getSpecies())).append("\n");
        sb.append("- 品种：").append(nvl(profile.getBreed())).append("\n");
        sb.append("- 月龄：").append(profile.getAgeMonth() == null ? "未知" : profile.getAgeMonth()).append("\n");
        sb.append("- 体重：").append(profile.getWeightKg()).append(" kg\n");
        sb.append("- 绝育：").append(neuteredText(profile.getNeutered())).append("\n");
        sb.append("- 活动量：").append(activityText(profile.getActivity())).append("\n");
        if (notBlank(profile.getAllergies())) {
            sb.append("- 过敏：").append(profile.getAllergies()).append("\n");
        }
        if (notBlank(profile.getDiseases())) {
            sb.append("- 慢性病：").append(profile.getDiseases()).append("\n");
        }
        sb.append("\n【喂养目标】").append(purposeText(purpose)).append("\n");
        sb.append("【每日目标热量】").append(target).append(" kcal（系统计算，务必让所有食材的总克数大致落在这个热量附近）\n");

        sb.append("\n【可用食材清单】名称|每100g热量|分类");
        if (library != null) {
            List<String> lines = new ArrayList<>();
            for (Ingredient ing : library) {
                if (ing.getForbidden() != null && ing.getForbidden() == 1) {
                    continue;
                }
                if (!speciesAllowed(ing, profile.getSpecies())) {
                    continue;
                }
                lines.add(ing.getName() + "|" + (ing.getKcal() == null ? "-" : ing.getKcal()) + "|" + nvl(ing.getCategory()));
            }
            sb.append("（").append(lines.size()).append(" 种）\n");
            int i = 0;
            for (String line : lines) {
                if (i++ % 6 == 0) {
                    sb.append("- ");
                }
                sb.append(line).append("  ");
                if (i % 6 == 0) {
                    sb.append("\n");
                }
            }
            sb.append("\n");
        }

        if (req.getExistingIngredients() != null && !req.getExistingIngredients().isEmpty()) {
            sb.append("\n【家里已有的食材】")
                    .append(String.join("、", req.getExistingIngredients()))
                    .append("（能用到就优先用）\n");
        }
        if (notBlank(req.getNotes())) {
            sb.append("\n【补充要求】").append(req.getNotes()).append("\n");
        }
        if (notBlank(feedback)) {
            sb.append("\n【上一次的问题，必须修正】").append(feedback).append("\n");
        }

        sb.append("\n【输出格式】严格输出如下 JSON（不要代码块、不要注释）：\n");
        sb.append("{\"title\":\"食谱名\",\"summary\":\"一句话说明营养侧重\",")
                .append("\"ingredients\":[{\"name\":\"鸡胸肉\",\"amountG\":80}],")
                .append("\"steps\":[\"第一步\",\"第二步\"],\"portionG\":150,\"mealsPerDay\":2}");
        return sb.toString();
    }

    private String buildFeedback(RecipeNutritionVO nutrition, List<String> warnings) {
        StringBuilder sb = new StringBuilder();
        if (nutrition.getKcalDeviation() != null) {
            BigDecimal pct = nutrition.getKcalDeviation().multiply(BigDecimal.valueOf(100))
                    .setScale(0, RoundingMode.HALF_UP);
            sb.append("总热量").append(nutrition.getTotalKcal()).append(" kcal，目标")
                    .append(nutrition.getTargetKcal()).append(" kcal，偏离 ").append(pct).append("%；");
        }
        if (nutrition.getCaPRatio() != null) {
            sb.append("钙磷比 ").append(nutrition.getCaPRatio()).append(" 不在 1.0~2.0 区间；");
        }
        if (!warnings.isEmpty()) {
            sb.append(String.join("；", warnings));
        }
        return sb.toString();
    }

    /** 模型不可用时的兜底：按「蛋白源 60% / 蔬菜 25% / 主食 15%」的热量占比凑一餐 */
    private RecipeAiResultVO ruleFallback(PetProfile profile, String purpose, BigDecimal target,
                                          List<Ingredient> library) {
        List<String> warnings = new ArrayList<>();
        List<RecipeIngredientItem> items = new ArrayList<>();
        Ingredient meat = pick(library, profile.getSpecies(), "meat");
        Ingredient veg = pick(library, profile.getSpecies(), "veg");
        Ingredient grain = pick(library, profile.getSpecies(), "grain");
        addByShare(items, meat, target, 0.60, warnings);
        addByShare(items, veg, target, 0.25, warnings);
        addByShare(items, grain, target, 0.15, warnings);
        if (items.isEmpty()) {
            throw new BizException("食材库为空，无法生成基础方案");
        }
        List<RecipeIngredientDetailVO> details = ingredientService.buildDetails(items, warnings);
        RecipeNutritionVO nutrition = nutritionEngine.calc(details, target);

        AiDraft draft = new AiDraft();
        draft.setTitle(profile.getName() + "的" + purposeText(purpose) + "基础餐");
        draft.setSummary("按营养规则拼配的基础方案，可在此基础上调整");
        draft.setSteps(List.of("食材洗净切块，称重后混合", "少量清水煮熟，不要加盐与调味料", "放凉至常温后喂食"));
        draft.setPortionG(target == null ? null : target.intValue());
        draft.setMealsPerDay(2);
        RecipeAiResultVO vo = toResult(draft, details, nutrition, warnings, "rule");
        return vo;
    }

    private void addByShare(List<RecipeIngredientItem> items, Ingredient ing,
                            BigDecimal targetKcal, double share, List<String> warnings) {
        if (ing == null || ing.getKcal() == null || ing.getKcal().signum() <= 0 || targetKcal == null) {
            return;
        }
        BigDecimal kcal = targetKcal.multiply(BigDecimal.valueOf(share));
        BigDecimal gram = kcal.multiply(BigDecimal.valueOf(100))
                .divide(ing.getKcal(), 0, RoundingMode.HALF_UP);
        if (gram.signum() <= 0) {
            return;
        }
        items.add(new RecipeIngredientItem(ing.getName(), gram));
        warnings.add("基础方案按热量占比配比，共 " + gram.intValue() + "g " + ing.getName() + "，请按宠物食量微调");
    }

    private Ingredient pick(List<Ingredient> library, String species, String category) {
        if (library == null) {
            return null;
        }
        for (Ingredient ing : library) {
            if (category.equals(ing.getCategory())
                    && (ing.getForbidden() == null || ing.getForbidden() == 0)
                    && speciesAllowed(ing, species)) {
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

    private Ingredient findByName(List<Ingredient> library, String name) {
        if (library == null || name == null) {
            return null;
        }
        String key = name.trim();
        for (Ingredient ing : library) {
            if (ing.getName() != null && ing.getName().equals(key)) {
                return ing;
            }
        }
        for (Ingredient ing : library) {
            if (ing.getAlias() != null && ing.getAlias().contains(key)) {
                return ing;
            }
        }
        return null;
    }

    private AiDraft parseJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        text = text.substring(start, end + 1);
        try {
            return MAPPER.readValue(text, AiDraft.class);
        } catch (Exception e) {
            log.warn("AI 输出 JSON 解析失败：{}", e.getMessage());
            return null;
        }
    }

    private RecipeAiResultVO toResult(AiDraft draft, List<RecipeIngredientDetailVO> details,
                                      RecipeNutritionVO nutrition, List<String> warnings, String source) {
        RecipeAiResultVO vo = new RecipeAiResultVO();
        vo.setTitle(draft.getTitle());
        vo.setSummary(draft.getSummary());
        vo.setIngredients(details);
        vo.setSteps(draft.getSteps());
        vo.setPortionG(draft.getPortionG());
        vo.setMealsPerDay(draft.getMealsPerDay() == null ? 2 : draft.getMealsPerDay());
        vo.setNutrition(nutrition);
        vo.setWarnings(warnings);
        vo.setSource(source);
        return vo;
    }

    private String purposeText(String purpose) {
        if (purpose == null) {
            return "日常喂养";
        }
        switch (purpose) {
            case NutritionEngine.PURPOSE_LOSS: return "减重";
            case NutritionEngine.PURPOSE_GAIN: return "增肌";
            case NutritionEngine.PURPOSE_DIGEST: return "肠胃敏感";
            case NutritionEngine.PURPOSE_POSTOP: return "术后恢复";
            default: return "日常喂养";
        }
    }

    private String neuteredText(Integer v) {
        if (v == null || v == 2) {
            return "未知";
        }
        return v == 1 ? "已绝育" : "未绝育";
    }

    private String activityText(Integer v) {
        if (v == null) {
            return "中等";
        }
        return v <= 1 ? "低" : (v >= 3 ? "高" : "中等");
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private String nvl(String s) {
        return s == null || s.isBlank() ? "未知" : s;
    }
}
