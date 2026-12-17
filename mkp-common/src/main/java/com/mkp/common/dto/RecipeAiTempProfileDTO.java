package com.mkp.common.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * AI 配餐的临时宠物信息：只在本次请求里参与营养计算，不落库、不生成宠物档案。
 * 字段只保留配餐需要的信息；长期复用请走宠物档案。
 */
@Data
public class RecipeAiTempProfileDTO {
    private String name;
    private String species;
    private String breed;
    private Integer ageMonth;
    private BigDecimal weightKg;
    private Integer neutered;
    private Integer activity;
    private String allergies;
    private String diseases;
}
