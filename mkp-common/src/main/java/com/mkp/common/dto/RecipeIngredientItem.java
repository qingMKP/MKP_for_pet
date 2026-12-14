package com.mkp.common.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 食材条目：名称 + 克数（这是食谱可复现的核心数据） */
@Data
public class RecipeIngredientItem {
    private String name;
    private BigDecimal amountG;

    public RecipeIngredientItem() {}

    public RecipeIngredientItem(String name, BigDecimal amountG) {
        this.name = name;
        this.amountG = amountG;
    }
}
