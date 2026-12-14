package com.mkp.recipe.controller;

import com.mkp.common.dto.PageResult;
import com.mkp.common.dto.RecipeVO;
import com.mkp.common.result.R;
import com.mkp.recipe.service.RecipeService;
import org.springframework.web.bind.annotation.*;

/**
 * 食谱审核（后台）。
 * 路径落在 /api/admin/ 下，网关的 AuthGlobalFilter 已经对此前缀做 ADMIN 校验，
 * 与项目其它 admin 接口保持一致，这里不重复写权限判断。
 */
@RestController
@RequestMapping("/api/admin/recipe")
public class AdminRecipeController {

    private final RecipeService recipeService;

    public AdminRecipeController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    @GetMapping("/list")
    public R<PageResult<RecipeVO>> list(@RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) Integer status,
                                        @RequestParam(defaultValue = "1") Integer page,
                                        @RequestParam(defaultValue = "10") Integer size) {
        return recipeService.adminList(keyword, status, page, size);
    }

    @PutMapping("/{id}/status")
    public R<Void> setStatus(@PathVariable Long id, @RequestParam Integer status) {
        return recipeService.adminSetStatus(id, status);
    }

    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        return recipeService.adminDelete(id);
    }
}
