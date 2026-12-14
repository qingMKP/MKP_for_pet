package com.mkp.recipe.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mkp.api.UserFeignClient;
import com.mkp.common.dto.PageResult;
import com.mkp.common.dto.RecipeCommentSaveDTO;
import com.mkp.common.dto.RecipeCommentVO;
import com.mkp.common.dto.RecipeDetailVO;
import com.mkp.common.dto.RecipeIngredientDetailVO;
import com.mkp.common.dto.RecipeIngredientItem;
import com.mkp.common.dto.RecipeNutritionVO;
import com.mkp.common.dto.RecipeSaveDTO;
import com.mkp.common.dto.RecipeVO;
import com.mkp.common.dto.UserVO;
import com.mkp.common.entity.PetProfile;
import com.mkp.common.entity.Recipe;
import com.mkp.common.entity.RecipeComment;
import com.mkp.common.entity.RecipeLike;
import com.mkp.common.exception.BizException;
import com.mkp.common.result.R;
import com.mkp.recipe.mapper.RecipeCommentMapper;
import com.mkp.recipe.mapper.RecipeLikeMapper;
import com.mkp.recipe.mapper.RecipeMapper;
import com.mkp.recipe.service.IngredientService;
import com.mkp.recipe.service.NutritionEngine;
import com.mkp.recipe.service.PetProfileService;
import com.mkp.recipe.service.PortionRule;
import com.mkp.recipe.service.RecipeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RecipeServiceImpl implements RecipeService {

    private static final Logger log = LoggerFactory.getLogger(RecipeServiceImpl.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int KIND_LIKE = 1;
    private static final int KIND_FAVORITE = 2;

    private final RecipeMapper recipeMapper;
    private final RecipeLikeMapper likeMapper;
    private final RecipeCommentMapper commentMapper;
    private final IngredientService ingredientService;
    private final NutritionEngine nutritionEngine;
    private final PetProfileService petProfileService;
    private final UserFeignClient userFeignClient;
    private final PortionRule portionRule;

    public RecipeServiceImpl(RecipeMapper recipeMapper,
                             RecipeLikeMapper likeMapper,
                             RecipeCommentMapper commentMapper,
                             IngredientService ingredientService,
                             NutritionEngine nutritionEngine,
                             PetProfileService petProfileService,
                             UserFeignClient userFeignClient,
                             PortionRule portionRule) {
        this.recipeMapper = recipeMapper;
        this.likeMapper = likeMapper;
        this.commentMapper = commentMapper;
        this.ingredientService = ingredientService;
        this.nutritionEngine = nutritionEngine;
        this.petProfileService = petProfileService;
        this.userFeignClient = userFeignClient;
        this.portionRule = portionRule;
    }

    // ==================== 列表 ====================

    @Override
    public R<PageResult<RecipeVO>> list(Long currentUserId, String species, String purpose,
                                        String keyword, String sort, Boolean mine,
                                        Integer page, Integer size) {
        int pageNo = (page == null || page < 1) ? 1 : page;
        int pageSize = (size == null || size < 1) ? 12 : Math.min(size, 50);

        LambdaQueryWrapper<Recipe> wrapper = new LambdaQueryWrapper<>();
        if (Boolean.TRUE.equals(mine)) {
            if (currentUserId == null) {
                return R.fail(R.UNAUTHORIZED, "未登录");
            }
            // 「我的食谱」包含草稿，方便用户先在本地攒着
            wrapper.eq(Recipe::getUserId, currentUserId).in(Recipe::getStatus, 0, 1);
        } else {
            wrapper.eq(Recipe::getStatus, 1);
        }
        if (species != null && !species.isBlank()) {
            wrapper.eq(Recipe::getSpecies, species);
        }
        if (purpose != null && !purpose.isBlank()) {
            wrapper.eq(Recipe::getPurpose, purpose);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(Recipe::getTitle, keyword)
                    .or().like(Recipe::getSummary, keyword));
        }
        if ("hot".equalsIgnoreCase(sort)) {
            wrapper.orderByDesc(Recipe::getLikeCount).orderByDesc(Recipe::getId);
        } else if ("kcal".equalsIgnoreCase(sort)) {
            wrapper.orderByAsc(Recipe::getTotalKcal).orderByDesc(Recipe::getId);
        } else {
            wrapper.orderByDesc(Recipe::getId);
        }

        Page<Recipe> pg = recipeMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<RecipeVO> vos = toVOs(pg.getRecords(), currentUserId);
        return R.ok(new PageResult<>(vos, pg.getTotal(), pageNo, pageSize));
    }

    // ==================== 详情 ====================

    @Override
    public R<RecipeDetailVO> detail(Long currentUserId, Long id) {
        Recipe recipe = recipeMapper.selectById(id);
        if (recipe == null) {
            return R.fail(R.NOT_FOUND, "食谱不存在");
        }
        boolean mine = currentUserId != null && currentUserId.equals(recipe.getUserId());
        if (recipe.getStatus() == null || recipe.getStatus() != 1) {
            if (!mine) {
                return R.fail(R.FORBIDDEN, "该食谱未公开");
            }
        }
        recipeMapper.incrView(id);

        RecipeDetailVO vo = new RecipeDetailVO();
        fillBase(vo, recipe);
        vo.setImages(splitImages(recipe.getImages()));
        vo.setSteps(recipe.getSteps());
        vo.setNutritionNote(recipe.getNutritionNote());
        vo.setCaPRatio(recipe.getCaPRatio());

        List<String> warnings = new ArrayList<>();
        List<RecipeIngredientDetailVO> details =
                ingredientService.buildDetails(parseIngredients(recipe.getIngredientsJson()), warnings);
        vo.setIngredients(details);
        // 详情页只展示营养构成与钙磷比结论（目标热量需要宠物档案，列表页不携带）
        vo.setNutrition(nutritionEngine.calc(details, null, recipe.getSpecies()));

        Map<Long, UserVO> authors = fetchUsers(List.of(recipe.getUserId()));
        fillAuthor(vo, authors.get(recipe.getUserId()));
        fillInteraction(vo, currentUserId, id);
        vo.setIngredientNames(names(details));
        return R.ok(vo);
    }

    // ==================== 发布 / 编辑 / 删除 ====================

    @Override
    @Transactional
    public R<RecipeVO> create(Long userId, RecipeSaveDTO dto) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        R<RecipeVO> invalid = validate(dto);
        if (invalid != null) {
            return invalid;
        }

        RecipeNutritionVO nutrition = calcNutrition(userId, dto);
        Recipe recipe = new Recipe();
        recipe.setUserId(userId);
        applyDto(recipe, dto, nutrition);
        recipeMapper.insert(recipe);
        return R.ok(toVO(recipe, userId));
    }

    @Override
    @Transactional
    public R<RecipeVO> update(Long userId, Long id, RecipeSaveDTO dto) {
        Recipe recipe = recipeMapper.selectById(id);
        if (recipe == null) {
            return R.fail(R.NOT_FOUND, "食谱不存在");
        }
        if (!recipe.getUserId().equals(userId)) {
            return R.fail(R.FORBIDDEN, "只能编辑自己发布的食谱");
        }
        R<RecipeVO> invalid = validate(dto);
        if (invalid != null) {
            return invalid;
        }
        RecipeNutritionVO nutrition = calcNutrition(userId, dto);
        applyDto(recipe, dto, nutrition);
        recipeMapper.updateById(recipe);
        return R.ok(toVO(recipe, userId));
    }

    @Override
    public R<Void> remove(Long userId, Long id) {
        Recipe recipe = recipeMapper.selectById(id);
        if (recipe == null) {
            return R.fail(R.NOT_FOUND, "食谱不存在");
        }
        if (!recipe.getUserId().equals(userId)) {
            return R.fail(R.FORBIDDEN, "只能删除自己发布的食谱");
        }
        recipeMapper.deleteById(id);
        return R.ok();
    }

    // ==================== 点赞 / 收藏 ====================

    @Override
    @Transactional
    public R<Map<String, Object>> toggleLike(Long userId, Long id) {
        return toggle(id, userId, KIND_LIKE);
    }

    @Override
    @Transactional
    public R<Map<String, Object>> toggleFavorite(Long userId, Long id) {
        return toggle(id, userId, KIND_FAVORITE);
    }

    /**
     * 点赞/收藏共用一套逻辑：
     * 靠唯一键 (recipe_id, user_id, kind) 防重复，计数走条件 UPDATE 自增/自减，
     * 并发双击时后到的 insert 会撞唯一键，这里吞掉并当成"已点赞"返回，不会被计成两次。
     */
    private R<Map<String, Object>> toggle(Long recipeId, Long userId, int kind) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        Recipe recipe = recipeMapper.selectById(recipeId);
        if (recipe == null) {
            return R.fail(R.NOT_FOUND, "食谱不存在");
        }
        RecipeLike existing = likeMapper.selectOne(new LambdaQueryWrapper<RecipeLike>()
                .eq(RecipeLike::getRecipeId, recipeId)
                .eq(RecipeLike::getUserId, userId)
                .eq(RecipeLike::getKind, kind));

        boolean active;
        if (existing != null) {
            likeMapper.deleteById(existing.getId());
            if (kind == KIND_LIKE) {
                recipeMapper.incrLike(recipeId, -1);
            } else {
                recipeMapper.incrFavorite(recipeId, -1);
            }
            active = false;
        } else {
            RecipeLike like = new RecipeLike();
            like.setRecipeId(recipeId);
            like.setUserId(userId);
            like.setKind(kind);
            try {
                likeMapper.insert(like);
                if (kind == KIND_LIKE) {
                    recipeMapper.incrLike(recipeId, 1);
                } else {
                    recipeMapper.incrFavorite(recipeId, 1);
                }
                active = true;
            } catch (DuplicateKeyException e) {
                // 并发重复提交：已经点过了，按当前状态返回，不重复计数
                active = true;
            }
        }
        Recipe latest = recipeMapper.selectById(recipeId);
        Map<String, Object> data = new HashMap<>();
        if (kind == KIND_LIKE) {
            data.put("liked", active);
            data.put("likeCount", latest == null ? 0 : latest.getLikeCount());
        } else {
            data.put("favorited", active);
            data.put("favoriteCount", latest == null ? 0 : latest.getFavoriteCount());
        }
        return R.ok(data);
    }

    // ==================== 评论 ====================

    @Override
    public R<List<RecipeCommentVO>> comments(Long currentUserId, Long id) {
        List<RecipeComment> list = commentMapper.selectList(new LambdaQueryWrapper<RecipeComment>()
                .eq(RecipeComment::getRecipeId, id)
                .orderByDesc(RecipeComment::getId));
        Set<Long> userIds = new LinkedHashSet<>();
        for (RecipeComment c : list) {
            userIds.add(c.getUserId());
        }
        Map<Long, UserVO> users = fetchUsers(new ArrayList<>(userIds));
        List<RecipeCommentVO> vos = new ArrayList<>();
        for (RecipeComment c : list) {
            RecipeCommentVO vo = new RecipeCommentVO();
            vo.setId(c.getId());
            vo.setRecipeId(c.getRecipeId());
            vo.setUserId(c.getUserId());
            vo.setContent(c.getContent());
            vo.setParentId(c.getParentId());
            vo.setCreateTime(c.getCreateTime());
            UserVO u = users.get(c.getUserId());
            if (u != null) {
                vo.setNickname(u.getNickname());
                vo.setAvatar(u.getAvatar());
            }
            vos.add(vo);
        }
        return R.ok(vos);
    }

    @Override
    @Transactional
    public R<RecipeCommentVO> addComment(Long userId, Long id, RecipeCommentSaveDTO dto) {
        if (userId == null) {
            return R.fail(R.UNAUTHORIZED, "未登录");
        }
        if (dto.getContent() == null || dto.getContent().isBlank()) {
            return R.fail("评论内容不能为空");
        }
        Recipe recipe = recipeMapper.selectById(id);
        if (recipe == null) {
            return R.fail(R.NOT_FOUND, "食谱不存在");
        }
        RecipeComment c = new RecipeComment();
        c.setRecipeId(id);
        c.setUserId(userId);
        c.setContent(dto.getContent().trim());
        c.setParentId(dto.getParentId());
        commentMapper.insert(c);
        recipeMapper.incrComment(id, 1);

        RecipeCommentVO vo = new RecipeCommentVO();
        vo.setId(c.getId());
        vo.setRecipeId(id);
        vo.setUserId(userId);
        vo.setContent(c.getContent());
        vo.setParentId(c.getParentId());
        vo.setCreateTime(c.getCreateTime());
        UserVO u = fetchUsers(List.of(userId)).get(userId);
        if (u != null) {
            vo.setNickname(u.getNickname());
            vo.setAvatar(u.getAvatar());
        }
        return R.ok(vo);
    }

    // ==================== 内部方法 ====================

    // ==================== 后台管理 ====================

    @Override
    public R<PageResult<RecipeVO>> adminList(String keyword, Integer status, Integer page, Integer size) {
        int pageNo = (page == null || page < 1) ? 1 : page;
        int pageSize = (size == null || size < 1) ? 10 : Math.min(size, 100);
        LambdaQueryWrapper<Recipe> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(Recipe::getStatus, status);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(Recipe::getTitle, keyword)
                    .or().like(Recipe::getSummary, keyword));
        }
        wrapper.orderByDesc(Recipe::getId);
        Page<Recipe> pg = recipeMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return R.ok(new PageResult<>(toVOs(pg.getRecords(), null), pg.getTotal(), pageNo, pageSize));
    }

    @Override
    public R<Void> adminSetStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1 && status != 2)) {
            return R.fail("状态只能是 0（草稿）/ 1（发布）/ 2（下架）");
        }
        Recipe recipe = recipeMapper.selectById(id);
        if (recipe == null) {
            return R.fail(R.NOT_FOUND, "食谱不存在");
        }
        recipe.setStatus(status);
        recipeMapper.updateById(recipe);
        return R.ok();
    }

    @Override
    public R<Void> adminDelete(Long id) {
        if (recipeMapper.selectById(id) == null) {
            return R.fail(R.NOT_FOUND, "食谱不存在");
        }
        recipeMapper.deleteById(id);
        return R.ok();
    }

    private R<RecipeVO> validate(RecipeSaveDTO dto) {
        if (dto == null) {
            return R.fail("参数不能为空");
        }
        if (dto.getTitle() == null || dto.getTitle().isBlank()) {
            return R.fail("请填写食谱标题");
        }
        if (dto.getTitle().length() > 80) {
            return R.fail("标题不能超过 80 个字");
        }
        if (dto.getSpecies() == null || dto.getSpecies().isBlank()) {
            return R.fail("请选择适用物种");
        }
        if (dto.getIngredients() == null || dto.getIngredients().isEmpty()) {
            return R.fail("请至少填写一种食材");
        }
        if (dto.getIngredients().size() > 20) {
            return R.fail("食材最多 20 种");
        }
        for (RecipeIngredientItem item : dto.getIngredients()) {
            if (item == null || item.getName() == null || item.getName().isBlank()) {
                return R.fail("食材名称不能为空");
            }
            if (item.getAmountG() == null || item.getAmountG().signum() <= 0) {
                return R.fail("食材「" + item.getName() + "」的克数必须大于 0");
            }
        }
        return null;
    }

    /** 营养值一律由系统按食材库计算；profileId 有值时才有目标热量可对照 */
    private RecipeNutritionVO calcNutrition(Long userId, RecipeSaveDTO dto) {
        List<String> warnings = new ArrayList<>();
        List<RecipeIngredientDetailVO> details =
                ingredientService.buildDetails(dto.getIngredients(), warnings);
        BigDecimal target = null;
        PetProfile profile = null;
        if (dto.getProfileId() != null) {
            profile = petProfileService.getOwned(userId, dto.getProfileId());
            target = nutritionEngine.targetKcal(profile, dto.getPurpose());
        }
        RecipeNutritionVO nutrition = nutritionEngine.calc(details, target, dto.getSpecies());
        if (nutrition.getTotalKcal() == null || nutrition.getTotalKcal().signum() <= 0) {
            throw new BizException("食材都没匹配到营养库，无法计算营养，请检查食材名称");
        }
        // 手工填写的食谱同样要做份量校验：绑定了宠物档案才有体重可比
        if (profile != null) {
            List<String> portionIssues = portionRule.check(details, profile.getWeightKg());
            if (!portionIssues.isEmpty()) {
                if (nutrition.getIssues() == null) {
                    nutrition.setIssues(new ArrayList<>());
                }
                nutrition.getIssues().addAll(portionIssues);
                nutrition.setOk(false);
            }
        }
        return nutrition;
    }

    private void applyDto(Recipe recipe, RecipeSaveDTO dto, RecipeNutritionVO nutrition) {
        recipe.setTitle(dto.getTitle().trim());
        recipe.setSummary(dto.getSummary() == null ? "" : dto.getSummary().trim());
        recipe.setSpecies(dto.getSpecies());
        recipe.setPurpose(dto.getPurpose() == null || dto.getPurpose().isBlank()
                ? NutritionEngine.PURPOSE_DAILY : dto.getPurpose());
        recipe.setIngredientsJson(toJson(dto.getIngredients()));
        recipe.setSteps(dto.getSteps() == null ? "" : dto.getSteps());
        recipe.setCoverImage(dto.getCoverImage());
        recipe.setImages(dto.getImages() == null ? "" : String.join(",", dto.getImages()));
        recipe.setPortionG(dto.getPortionG());
        recipe.setMealsPerDay(dto.getMealsPerDay() == null ? 2 : dto.getMealsPerDay());
        recipe.setTotalKcal(nutrition.getTotalKcal());
        recipe.setProteinG(nutrition.getProteinG());
        recipe.setFatG(nutrition.getFatG());
        recipe.setCarbG(nutrition.getCarbG());
        recipe.setCaPRatio(nutrition.getCaPRatio());
        recipe.setNutritionNote(buildNote(nutrition));
        if (recipe.getSource() == null) {
            recipe.setSource("ugc");
        }
        int status = dto.getStatus() == null ? 1 : dto.getStatus();
        recipe.setStatus(status == 0 ? 0 : 1);
        if (recipe.getLikeCount() == null) {
            recipe.setLikeCount(0);
            recipe.setFavoriteCount(0);
            recipe.setCommentCount(0);
            recipe.setViewCount(0);
        }
    }

    private String buildNote(RecipeNutritionVO nutrition) {
        String summary = nutritionEngine.summarize(nutrition);
        String verdict = Boolean.TRUE.equals(nutrition.getOk())
                ? "营养达标" : "营养尚未达标（检查热量区间 / 钙磷比 / 禁忌食材）";
        return summary == null || summary.isBlank() ? verdict : summary + "；" + verdict;
    }

    private List<RecipeVO> toVOs(List<Recipe> records, Long currentUserId) {
        List<RecipeVO> vos = new ArrayList<>();
        if (records == null || records.isEmpty()) {
            return vos;
        }
        Set<Long> authorIds = new LinkedHashSet<>();
        for (Recipe r : records) {
            authorIds.add(r.getUserId());
        }
        Map<Long, UserVO> authors = fetchUsers(new ArrayList<>(authorIds));
        Map<Long, Integer> likedMap = interactionMap(records, currentUserId, KIND_LIKE);
        Map<Long, Integer> favMap = interactionMap(records, currentUserId, KIND_FAVORITE);

        for (Recipe r : records) {
            RecipeVO vo = new RecipeVO();
            fillBase(vo, r);
            fillAuthor(vo, authors.get(r.getUserId()));
            vo.setLiked(likedMap.containsKey(r.getId()));
            vo.setFavorited(favMap.containsKey(r.getId()));
            vo.setMine(currentUserId != null && currentUserId.equals(r.getUserId()));
            List<String> names = new ArrayList<>();
            for (RecipeIngredientItem item : parseIngredients(r.getIngredientsJson())) {
                names.add(item.getName());
            }
            vo.setIngredientNames(names);
            vos.add(vo);
        }
        return vos;
    }

    private void fillBase(RecipeVO vo, Recipe r) {
        vo.setId(r.getId());
        vo.setUserId(r.getUserId());
        vo.setTitle(r.getTitle());
        vo.setSummary(r.getSummary());
        vo.setSpecies(r.getSpecies());
        vo.setPurpose(r.getPurpose());
        vo.setCoverImage(r.getCoverImage());
        vo.setPortionG(r.getPortionG());
        vo.setMealsPerDay(r.getMealsPerDay());
        vo.setTotalKcal(r.getTotalKcal());
        vo.setProteinG(r.getProteinG());
        vo.setFatG(r.getFatG());
        vo.setCarbG(r.getCarbG());
        vo.setSource(r.getSource());
        vo.setStatus(r.getStatus());
        vo.setLikeCount(r.getLikeCount());
        vo.setFavoriteCount(r.getFavoriteCount());
        vo.setCommentCount(r.getCommentCount());
        vo.setViewCount(r.getViewCount());
        vo.setCreateTime(r.getCreateTime());
    }

    private void fillAuthor(RecipeVO vo, UserVO user) {
        if (user != null) {
            vo.setAuthorName(user.getNickname());
            vo.setAuthorAvatar(user.getAvatar());
        }
    }

    private void fillInteraction(RecipeVO vo, Long currentUserId, Long recipeId) {
        if (currentUserId == null) {
            vo.setLiked(false);
            vo.setFavorited(false);
            return;
        }
        List<RecipeLike> likes = likeMapper.selectList(new LambdaQueryWrapper<RecipeLike>()
                .eq(RecipeLike::getRecipeId, recipeId)
                .eq(RecipeLike::getUserId, currentUserId));
        for (RecipeLike like : likes) {
            if (like.getKind() != null && like.getKind() == KIND_LIKE) {
                vo.setLiked(true);
            }
            if (like.getKind() != null && like.getKind() == KIND_FAVORITE) {
                vo.setFavorited(true);
            }
        }
        if (vo.getLiked() == null) {
            vo.setLiked(false);
        }
        if (vo.getFavorited() == null) {
            vo.setFavorited(false);
        }
        vo.setMine(currentUserId.equals(vo.getUserId()));
    }

    /** 批量取「当前用户对这批食谱有没有点过赞/收藏」，避免循环里逐条查库 */
    private Map<Long, Integer> interactionMap(List<Recipe> records, Long currentUserId, int kind) {
        Map<Long, Integer> map = new HashMap<>();
        if (currentUserId == null || records == null || records.isEmpty()) {
            return map;
        }
        List<Long> ids = new ArrayList<>();
        for (Recipe r : records) {
            ids.add(r.getId());
        }
        List<RecipeLike> likes = likeMapper.selectList(new LambdaQueryWrapper<RecipeLike>()
                .eq(RecipeLike::getUserId, currentUserId)
                .eq(RecipeLike::getKind, kind)
                .in(RecipeLike::getRecipeId, ids));
        for (RecipeLike like : likes) {
            map.put(like.getRecipeId(), like.getKind());
        }
        return map;
    }

    private RecipeVO toVO(Recipe r, Long currentUserId) {
        RecipeVO vo = new RecipeVO();
        fillBase(vo, r);
        fillInteraction(vo, currentUserId, r.getId());
        return vo;
    }

    private List<String> names(List<RecipeIngredientDetailVO> details) {
        List<String> list = new ArrayList<>();
        for (RecipeIngredientDetailVO d : details) {
            list.add(d.getName());
        }
        return list;
    }

    private List<String> splitImages(String images) {
        List<String> list = new ArrayList<>();
        if (images == null || images.isBlank()) {
            return list;
        }
        for (String s : images.split(",")) {
            if (!s.isBlank()) {
                list.add(s.trim());
            }
        }
        return list;
    }

    private String toJson(List<RecipeIngredientItem> items) {
        try {
            return MAPPER.writeValueAsString(items);
        } catch (Exception e) {
            throw new BizException("食材数据序列化失败");
        }
    }

    private List<RecipeIngredientItem> parseIngredients(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<List<RecipeIngredientItem>>() {});
        } catch (Exception e) {
            log.warn("食谱食材 JSON 解析失败：{}", json);
            return new ArrayList<>();
        }
    }

    /** 用户信息通过 Feign 批量取；用户服务不可用时降级为不显示昵称，不影响食谱本身展示 */
    private Map<Long, UserVO> fetchUsers(List<Long> userIds) {
        Map<Long, UserVO> map = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return map;
        }
        try {
            R<Map<Long, UserVO>> r = userFeignClient.getByIds(userIds);
            if (r != null && r.getCode() == R.SUCCESS && r.getData() != null) {
                map.putAll(r.getData());
            }
        } catch (Exception e) {
            log.warn("获取用户信息失败（已降级为不显示昵称）：{}", e.getMessage());
        }
        return map;
    }
}
