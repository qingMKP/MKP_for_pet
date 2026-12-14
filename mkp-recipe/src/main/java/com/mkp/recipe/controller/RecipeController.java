package com.mkp.recipe.controller;

import com.mkp.common.dto.PageResult;
import com.mkp.common.dto.RecipeAiRequestDTO;
import com.mkp.common.dto.RecipeAiResultVO;
import com.mkp.common.dto.RecipeCommentSaveDTO;
import com.mkp.common.dto.RecipeCommentVO;
import com.mkp.common.dto.RecipeDetailVO;
import com.mkp.common.dto.RecipeSaveDTO;
import com.mkp.common.dto.RecipeVO;
import com.mkp.common.result.R;
import com.mkp.recipe.service.OssService;
import com.mkp.recipe.service.RecipeAiService;
import com.mkp.recipe.service.RecipeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 智能食谱：分享 + AI 配餐。
 * 身份来自网关注入的 X-User-Id；下游不重复校验 JWT。
 */
@RestController
@RequestMapping("/api/recipe")
public class RecipeController {

    private final RecipeService recipeService;
    private final RecipeAiService recipeAiService;
    private final OssService ossService;

    public RecipeController(RecipeService recipeService, RecipeAiService recipeAiService,
                            OssService ossService) {
        this.recipeService = recipeService;
        this.recipeAiService = recipeAiService;
        this.ossService = ossService;
    }

    private Long getUserId(HttpServletRequest request) {
        String header = request.getHeader("X-User-Id");
        if (header == null || header.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(header);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @GetMapping("/list")
    public R<PageResult<RecipeVO>> list(@RequestParam(required = false) String species,
                                        @RequestParam(required = false) String purpose,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(defaultValue = "latest") String sort,
                                        @RequestParam(defaultValue = "false") Boolean mine,
                                        @RequestParam(defaultValue = "1") Integer page,
                                        @RequestParam(defaultValue = "12") Integer size,
                                        HttpServletRequest request) {
        return recipeService.list(getUserId(request), species, purpose, keyword, sort, mine, page, size);
    }

    @GetMapping("/{id}")
    public R<RecipeDetailVO> detail(@PathVariable Long id, HttpServletRequest request) {
        return recipeService.detail(getUserId(request), id);
    }

    @PostMapping
    public R<RecipeVO> create(@RequestBody RecipeSaveDTO dto, HttpServletRequest request) {
        return recipeService.create(getUserId(request), dto);
    }

    @PutMapping("/{id}")
    public R<RecipeVO> update(@PathVariable Long id, @RequestBody RecipeSaveDTO dto,
                              HttpServletRequest request) {
        return recipeService.update(getUserId(request), id, dto);
    }

    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id, HttpServletRequest request) {
        return recipeService.remove(getUserId(request), id);
    }

    @PostMapping("/{id}/like")
    public R<Map<String, Object>> like(@PathVariable Long id, HttpServletRequest request) {
        return recipeService.toggleLike(getUserId(request), id);
    }

    @PostMapping("/{id}/favorite")
    public R<Map<String, Object>> favorite(@PathVariable Long id, HttpServletRequest request) {
        return recipeService.toggleFavorite(getUserId(request), id);
    }

    @GetMapping("/{id}/comments")
    public R<List<RecipeCommentVO>> comments(@PathVariable Long id, HttpServletRequest request) {
        return recipeService.comments(getUserId(request), id);
    }

    @PostMapping("/{id}/comments")
    public R<RecipeCommentVO> addComment(@PathVariable Long id,
                                         @RequestBody RecipeCommentSaveDTO dto,
                                         HttpServletRequest request) {
        return recipeService.addComment(getUserId(request), id, dto);
    }

    @PostMapping("/image/upload")
    public R<List<String>> upload(@RequestParam("files") MultipartFile[] files,
                                  HttpServletRequest request) {
        return R.ok(ossService.uploadImages(files, getUserId(request)));
    }

    /** AI 配餐：模型出创意，营养引擎算与校验 */
    @PostMapping("/ai/generate")
    public R<RecipeAiResultVO> generate(@RequestBody RecipeAiRequestDTO dto, HttpServletRequest request) {
        return recipeAiService.generate(getUserId(request), dto);
    }
}
