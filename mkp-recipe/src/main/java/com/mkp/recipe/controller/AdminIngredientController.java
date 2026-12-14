package com.mkp.recipe.controller;

import com.mkp.common.dto.PageResult;
import com.mkp.common.entity.Ingredient;
import com.mkp.common.result.R;
import com.mkp.recipe.service.IngredientService;
import org.springframework.web.bind.annotation.*;

/**
 * 食材营养库维护（后台）。
 * 改这里等于改营养引擎的数据源：热量、钙磷比、禁忌判定全部随之变化，
 * 所以名称唯一、数值必填这两条校验放在服务层（不放在 Controller）。
 */
@RestController
@RequestMapping("/api/admin/ingredient")
public class AdminIngredientController {

    private final IngredientService ingredientService;

    public AdminIngredientController(IngredientService ingredientService) {
        this.ingredientService = ingredientService;
    }

    @GetMapping("/list")
    public R<PageResult<Ingredient>> list(@RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) String category,
                                          @RequestParam(defaultValue = "1") Integer page,
                                          @RequestParam(defaultValue = "15") Integer size) {
        return ingredientService.adminList(keyword, category, page, size);
    }

    @PostMapping
    public R<Ingredient> create(@RequestBody Ingredient body) {
        return ingredientService.save(null, body);
    }

    @PutMapping("/{id}")
    public R<Ingredient> update(@PathVariable Long id, @RequestBody Ingredient body) {
        return ingredientService.save(id, body);
    }

    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        return ingredientService.remove(id);
    }
}
