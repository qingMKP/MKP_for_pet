package com.mkp.recipe.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mkp.common.dto.IngredientSuggestionVO;
import com.mkp.common.dto.RecipeAiRequestDTO;
import com.mkp.common.dto.RecipeAiResultVO;
import com.mkp.common.dto.RecipeAiTempProfileDTO;
import com.mkp.common.dto.RecipeIngredientDetailVO;
import com.mkp.common.dto.RecipeIngredientItem;
import com.mkp.common.dto.RecipeNutritionVO;
import com.mkp.common.entity.Ingredient;
import com.mkp.common.entity.PetProfile;
import com.mkp.common.exception.BizException;
import com.mkp.common.result.R;
import com.mkp.recipe.mapper.IngredientMapper;
import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * AI 配餐生成。
 *
 * 分工是这条链路的核心：
 *   模型负责「创意」——组合哪些食材、各多少克、怎么做；
 *   系统负责「正确性」——禁忌剔除、营养值反算、达标判定、缺口分析。
 *
 * 关于「家里已有的食材」，有两种模式（由 onlyExisting 控制）：
 *   · 硬约束（true）：模型只能从已有食材里选。系统会二次过滤——模型一旦加了清单外食材，
 *     直接移除并提示。如果这些食材本身凑不出达标方案，不算失败：返回「能做成什么样」+
 *     「还差多少」+「建议补哪种食材、补多少克」，这才是用户真正需要的信息。
 *   · 允许补充（false）：模型可以加食材，但用到的自有食材与额外补充的食材会分开列。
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
            + "3. 严禁使用任何禁忌食材；\n"
            + "4. 不要自己计算热量，只给出每种食材的克数，营养由系统计算；\n"
            + "5. 步骤要具体可执行，一步一句话。";

    private static final String ONLY_EXISTING_RULE =
            "\n【本次是硬性约束】只能使用「家里已有食材」清单里的食材，绝对不要添加任何清单外的食材。\n"
            + "如果这些食材无法同时满足热量与蛋白/脂肪目标，就给出最接近的组合（不要为了凑数而虚报克数），"
            + "并在 summary 里用一句话说明「现有食材缺哪类，需要补充什么」。\n";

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
    private final IngredientAdvisor ingredientAdvisor;
    private final PortionRule portionRule;

    @Value("${mkp.recipe.ai.enabled:true}")
    private boolean enabled;

    @Value("${mkp.recipe.ai.max-retry:1}")
    private int maxRetry;

    public RecipeAiService(ChatClient.Builder chatClientBuilder,
                           PetProfileService petProfileService,
                           IngredientService ingredientService,
                           IngredientMapper ingredientMapper,
                           NutritionEngine nutritionEngine,
                           IngredientAdvisor ingredientAdvisor,
                           PortionRule portionRule) {
        this.chatClient = chatClientBuilder.build();
        this.petProfileService = petProfileService;
        this.ingredientService = ingredientService;
        this.ingredientMapper = ingredientMapper;
        this.nutritionEngine = nutritionEngine;
        this.ingredientAdvisor = ingredientAdvisor;
        this.portionRule = portionRule;
    }

    public R<RecipeAiResultVO> generate(Long userId, RecipeAiRequestDTO req) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        if (!enabled) {
            return R.fail("AI 配餐功能未开启，可以手动填写食谱");
        }
        if (req == null || (req.getProfileId() == null && req.getTempProfile() == null)) {
            return R.fail("请选择一只宠物档案，或填写临时宠物信息");
        }
        // 优先使用保存的档案；没有档案 id 时用临时信息，且绝不写库
        PetProfile profile = req.getProfileId() != null
                ? petProfileService.getOwned(userId, req.getProfileId())
                : fromTempProfile(req.getTempProfile());
        if (profile.getWeightKg() == null || profile.getWeightKg().signum() <= 0) {
            return R.fail("宠物档案缺少体重，无法计算每日热量");
        }

        String purpose = (req.getPurpose() == null || req.getPurpose().isBlank())
                ? NutritionEngine.PURPOSE_DAILY : req.getPurpose();
        BigDecimal target = nutritionEngine.targetKcal(profile, purpose);
        List<Ingredient> library = ingredientMapper.selectList(null);

        // 解析「家里已有的食材」：禁忌与未收录的会进 ignored
        boolean onlyExisting = Boolean.TRUE.equals(req.getOnlyExisting());
        List<String> ignored = new ArrayList<>();
        List<Ingredient> owned = ingredientService.matchExisting(req.getExistingIngredients(), ignored);
        if (onlyExisting && owned.isEmpty()) {
            return R.fail("家里已有的食材都不在营养库中（或被标记为禁忌），无法按「只用现有食材」配餐；"
                    + "可以关掉这个开关，让 AI 直接给方案");
        }
        // 硬约束模式下，模型只能看到自有食材；否则看到完整食材库
        List<Ingredient> promptLibrary = onlyExisting ? owned : library;
        Set<String> ownedNames = new LinkedHashSet<>();
        for (Ingredient ing : owned) {
            ownedNames.add(ing.getName());
        }

        List<String> warnings = new ArrayList<>();
        String feedback = null;
        int attempts = Math.max(0, maxRetry) + 1;

        for (int attempt = 0; attempt < attempts; attempt++) {
            AiDraft draft;
            try {
                draft = callModel(profile, purpose, target, req, promptLibrary, onlyExisting, feedback);
            } catch (Exception e) {
                log.warn("AI 配餐调用失败，降级为规则生成：{}", e.getMessage());
                RecipeAiResultVO fallback = ruleFallback(profile, purpose, target, promptLibrary, onlyExisting);
                fallback.getWarnings().add(0, "AI 服务暂不可用，已按营养规则生成基础方案，建议自行调整");
                fillExistingInfo(fallback, onlyExisting, owned, ignored, target, library, profile.getSpecies());
                return R.ok(fallback);
            }
            if (draft == null || draft.getIngredients() == null || draft.getIngredients().isEmpty()) {
                feedback = "上一次输出无法解析为约定的 JSON 结构，请严格按 schema 输出";
                continue;
            }

            List<RecipeIngredientItem> safe = new ArrayList<>();
            List<String> attemptWarnings = new ArrayList<>();
            for (RecipeIngredientItem item : draft.getIngredients()) {
                if (item == null || item.getName() == null || item.getName().isBlank()) {
                    continue;
                }
                Ingredient ing = ingredientService.findByName(item.getName());
                if (ing == null) {
                    // 未收录：留着但营养不计入，由 buildDetails 给提示
                    safe.add(item);
                    continue;
                }
                if (ing.getForbidden() != null && ing.getForbidden() == 1) {
                    attemptWarnings.add("已剔除禁忌食材「" + ing.getName() + "」"
                            + (ing.getForbiddenReason() == null ? "" : "（" + ing.getForbiddenReason() + "）"));
                    continue;
                }
                // 硬约束：清单外的食材一律移除，这是用户要求的「只能用我有的」
                if (onlyExisting && !ownedNames.contains(ing.getName())) {
                    attemptWarnings.add("模型给出了清单外食材「" + ing.getName() + "」，已移除（当前为「只用已有食材」模式）");
                    continue;
                }
                safe.add(item);
            }
            if (safe.isEmpty()) {
                feedback = onlyExisting
                        ? "你只用了清单外的食材，被系统全部移除。请严格只用「家里已有食材」清单"
                        : "输出的食材全部不可用，请重新从可用食材清单中选择";
                continue;
            }

            List<RecipeIngredientDetailVO> details = ingredientService.buildDetails(safe, attemptWarnings);
            RecipeNutritionVO nutrition = nutritionEngine.calc(details, target, profile.getSpecies());
            applyPortionRule(nutrition, details, profile.getWeightKg());

            if (!Boolean.TRUE.equals(nutrition.getOk()) && attempt < attempts - 1) {
                feedback = buildFeedback(nutrition, attemptWarnings);
                warnings.addAll(attemptWarnings);
                continue;
            }

            warnings.addAll(attemptWarnings);
            if (Boolean.FALSE.equals(nutrition.getOk()) && nutrition.getIssues() != null) {
                warnings.addAll(nutrition.getIssues());
            }
            RecipeAiResultVO vo = toResult(draft, details, nutrition, warnings, "ai");
            fillExistingInfo(vo, onlyExisting, owned, ignored, target, library, profile.getSpecies());
            return R.ok(vo);
        }

        // 重写次数用尽：不假装成功，返回规则方案 + 缺口说明
        RecipeAiResultVO fallback = ruleFallback(profile, purpose, target, promptLibrary, onlyExisting);
        fallback.getWarnings().addAll(warnings);
        fallback.getWarnings().add(0, onlyExisting
                ? "现有食材无法凑出达标方案，已给出最接近的组合，并按缺口给出补充建议"
                : "AI 多次输出未达标，已改为按营养规则生成的方案，请手动调整");
        fillExistingInfo(fallback, onlyExisting, owned, ignored, target, library, profile.getSpecies());
        return R.ok(fallback);
    }

    /** 把临时表单转成一个“不落库的宠物档案”，后面的营养计算和提示词不用区分来源 */
    private PetProfile fromTempProfile(RecipeAiTempProfileDTO temp) {
        if (temp == null) {
            throw new BizException("请填写临时宠物信息");
        }
        String species = temp.getSpecies() == null ? "" : temp.getSpecies().trim();
        if (species.isEmpty()) {
            throw new BizException("请选择宠物的物种");
        }
        if (temp.getWeightKg() == null || temp.getWeightKg().signum() <= 0) {
            throw new BizException("请填写正确体重（kg），营养计算必需");
        }
        if (temp.getWeightKg().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BizException("体重看起来不太对，请填写 100kg 以内的数值");
        }
        PetProfile profile = new PetProfile();
        String name = temp.getName() == null ? "" : temp.getName().trim();
        profile.setName(name.isEmpty() ? "临时宠物" : name);
        profile.setSpecies(species);
        profile.setBreed(temp.getBreed());
        profile.setAgeMonth(temp.getAgeMonth() == null ? 0 : Math.max(0, temp.getAgeMonth()));
        profile.setWeightKg(temp.getWeightKg());
        profile.setNeutered(temp.getNeutered() == null ? 2 : temp.getNeutered());
        profile.setActivity(temp.getActivity() == null ? 2 : temp.getActivity());
        profile.setAllergies(temp.getAllergies());
        profile.setDiseases(temp.getDiseases());
        return profile;
    }

    /** 把「份量不合理」并入营养结论：它同样会让方案不可执行，因此直接判不达标 */
    private void applyPortionRule(RecipeNutritionVO nutrition, List<RecipeIngredientDetailVO> details,
                                  BigDecimal weightKg) {
        List<String> portionIssues = portionRule.check(details, weightKg);
        if (portionIssues.isEmpty()) {
            return;
        }
        if (nutrition.getIssues() == null) {
            nutrition.setIssues(new ArrayList<>());
        }
        nutrition.getIssues().addAll(portionIssues);
        nutrition.setOk(false);
    }

    /**
     * 填充「自有食材 / 被忽略 / 是否够用 / 缺口 / 建议补充」这组信息。
     * 这是用户最关心的部分：不是"AI 给了什么"，而是"我现有的够不够、不够该买什么"。
     */
    private void fillExistingInfo(RecipeAiResultVO vo, boolean onlyExisting, List<Ingredient> owned,
                                  List<String> ignored, BigDecimal target,
                                  List<Ingredient> library, String species) {
        vo.setOnlyExisting(onlyExisting);
        vo.setIgnoredExisting(ignored == null ? new ArrayList<>() : ignored);

        List<String> usedExisting = new ArrayList<>();
        if (vo.getIngredients() != null) {
            for (RecipeIngredientDetailVO d : vo.getIngredients()) {
                for (Ingredient o : owned) {
                    if (o.getName().equals(d.getName())) {
                        usedExisting.add(d.getName());
                        break;
                    }
                }
            }
        }
        vo.setUsedExisting(usedExisting);

        RecipeNutritionVO nutrition = vo.getNutrition();
        boolean enough = nutrition != null && Boolean.TRUE.equals(nutrition.getOk());
        vo.setEnough(enough);

        List<String> hints = new ArrayList<>();
        if (nutrition != null && target != null) {
            double t = target.doubleValue();
            double kcal = nutrition.getTotalKcal() == null ? 0 : nutrition.getTotalKcal().doubleValue();
            double protein = nutrition.getProteinG() == null ? 0 : nutrition.getProteinG().doubleValue();
            NutritionStandard std = NutritionStandard.of(species);
            double needProtein = t * std.getProteinMin() / 100 / 4;
            if (kcal < t * 0.8) {
                hints.add("热量还差约 " + Math.round(t - kcal) + " kcal");
            }
            if (protein < needProtein - 1) {
                hints.add("蛋白还差约 " + Math.round(needProtein - protein) + "g");
            }
            if (nutrition.getCaPRatio() != null
                    && nutrition.getCaPRatio().doubleValue() < std.getCaPMin()) {
                hints.add("钙磷比偏低（" + nutrition.getCaPRatio() + "），需要补钙源");
            }
        }
        if (!enough && (hints.isEmpty())) {
            hints.add("现有食材的营养结构未达标，可参考下面的补充建议");
        }
        vo.setShortageHints(hints);

        if (!enough) {
            vo.setSuggestions(ingredientAdvisor.suggest(nutrition, target,
                    NutritionStandard.of(species), library, species));
        } else {
            vo.setSuggestions(new ArrayList<>());
        }
    }

    private String buildFeedback(RecipeNutritionVO nutrition, List<String> warnings) {
        StringBuilder sb = new StringBuilder();
        if (nutrition.getIssues() != null && !nutrition.getIssues().isEmpty()) {
            sb.append(String.join("；", nutrition.getIssues())).append("；");
        }
        if (!warnings.isEmpty()) {
            sb.append(String.join("；", warnings));
        }
        return sb.toString();
    }

    private AiDraft callModel(PetProfile profile, String purpose, BigDecimal target,
                              RecipeAiRequestDTO req, List<Ingredient> promptLibrary,
                              boolean onlyExisting, String feedback) {
        String user = buildPrompt(profile, purpose, target, req, promptLibrary, onlyExisting, feedback);
        String raw = chatClient.prompt().system(SYSTEM_PROMPT).user(user).call().content();
        log.info("AI 配餐原始输出长度：{}（onlyExisting={}）", raw == null ? 0 : raw.length(), onlyExisting);
        return parseJson(raw);
    }

    private String buildPrompt(PetProfile profile, String purpose, BigDecimal target,
                               RecipeAiRequestDTO req, List<Ingredient> promptLibrary,
                               boolean onlyExisting, String feedback) {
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
            sb.append("- 过敏：").append(profile.getAllergies()).append("（必须排除）\n");
        }
        if (notBlank(profile.getDiseases())) {
            sb.append("- 慢性病：").append(profile.getDiseases()).append("（必须考虑）\n");
        }
        sb.append("\n【喂养目标】").append(purposeText(purpose)).append("\n");
        sb.append("【每日目标热量】").append(target).append(" kcal（系统计算，务必让总克数大致落在这个热量附近）\n");
        BigDecimal maxGram = portionRule.maxDailyGram(profile.getWeightKg());
        if (maxGram != null) {
            sb.append("【份量硬约束】\n")
                    .append("- 一天所有食材总克数不得超过 ").append(maxGram).append("g（体重的 8%）；\n")
                    .append("- 单一食材的克数不得超过总克数的 50%，不要用一种食材把热量堆满。\n");
        }

        sb.append("\n【可用食材清单】名称|每100g热量|分类");
        if (promptLibrary != null) {
            List<String> lines = new ArrayList<>();
            for (Ingredient ing : promptLibrary) {
                if (ing.getForbidden() != null && ing.getForbidden() == 1) {
                    continue;
                }
                if (!speciesAllowed(ing, profile.getSpecies())) {
                    continue;
                }
                lines.add(ing.getName() + "|" + (ing.getKcal() == null ? "-" : ing.getKcal()) + "|" + nvl(ing.getCategory()));
            }
            sb.append("（").append(lines.size()).append(" 种）\n");
            for (String line : lines) {
                sb.append("- ").append(line).append("\n");
            }
        }

        if (req.getExistingIngredients() != null && !req.getExistingIngredients().isEmpty()) {
            sb.append("\n【家里已有食材】").append(String.join("、", req.getExistingIngredients()))
                    .append("（优先用完，不要浪费）\n");
        }
        if (notBlank(req.getNotes())) {
            sb.append("\n【补充要求】").append(req.getNotes()).append("\n");
        }
        if (onlyExisting) {
            sb.append(ONLY_EXISTING_RULE);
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

    /** 模型不可用时的兜底：按「蛋白源 60% / 蔬菜 25% / 主食 15%」的热量占比凑一餐 */
    private RecipeAiResultVO ruleFallback(PetProfile profile, String purpose, BigDecimal target,
                                          List<Ingredient> library, boolean onlyExisting) {
        List<String> warnings = new ArrayList<>();
        List<RecipeIngredientItem> items = new ArrayList<>();
        Ingredient meat = pick(library, profile.getSpecies(), "meat");
        Ingredient veg = pick(library, profile.getSpecies(), "veg");
        Ingredient grain = pick(library, profile.getSpecies(), "grain");
        // 比例本身要满足「单食材 ≤ 50%」，否则兜底方案会被自己的份量规则判为不达标
        addByShare(items, meat, target, 0.45, warnings);
        addByShare(items, veg, target, 0.30, warnings);
        addByShare(items, grain, target, 0.25, warnings);
        if (items.isEmpty()) {
            throw new BizException("食材库为空，无法生成基础方案");
        }
        List<RecipeIngredientDetailVO> details = ingredientService.buildDetails(items, warnings);
        RecipeNutritionVO nutrition = nutritionEngine.calc(details, target, profile.getSpecies());

        AiDraft draft = new AiDraft();
        draft.setTitle(profile.getName() + "的" + purposeText(purpose) + "基础餐");
        draft.setSummary("按营养规则拼配的基础方案，可在此基础上调整");
        draft.setSteps(List.of("食材洗净切块，称重后混合", "少量清水煮熟，不要加盐与调味料", "放凉至常温后喂食"));
        draft.setPortionG(target == null ? null : target.intValue());
        draft.setMealsPerDay(2);
        RecipeAiResultVO vo = toResult(draft, details, nutrition, warnings, "rule");
        vo.setOnlyExisting(onlyExisting);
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
        warnings.add("基础方案按热量占比配比，约 " + gram.intValue() + "g " + ing.getName() + "，请按宠物食量微调");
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
