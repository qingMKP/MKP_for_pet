package com.mkp.common.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 「还缺什么」的补充建议：补哪种食材、补多少克、为什么补 */
@Data
public class IngredientSuggestionVO {
    private String name;
    /** 建议补充的克数；不需要具体量时为 null */
    private BigDecimal amountG;
    /** 分类：meat/fish/veg/grain/fruit/dairy/supplement */
    private String category;
    /** 补它的原因，如「蛋白还差 12g，可用它补上」 */
    private String reason;
}
