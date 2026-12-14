package com.mkp.recipe.controller;

import com.mkp.common.entity.Ingredient;
import com.mkp.common.result.R;
import com.mkp.recipe.service.IngredientService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 食材营养库：只读查询，前端发布表单用来做食材联想与禁忌提示 */
@RestController
@RequestMapping("/api/ingredient")
public class IngredientController {

    private final IngredientService ingredientService;

    public IngredientController(IngredientService ingredientService) {
        this.ingredientService = ingredientService;
    }

    @GetMapping("/list")
    public R<List<Ingredient>> list(@RequestParam(required = false) String category,
                                    @RequestParam(required = false) String keyword) {
        return ingredientService.list(category, keyword);
    }
}
