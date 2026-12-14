package com.mkp.common.dto;

import lombok.Data;

import java.util.List;

@Data
public class RecipeSaveDTO {
    private String title;
    private String summary;
    private String species;
    private String purpose;
    private List<RecipeIngredientItem> ingredients;
    private String steps;
    private String coverImage;
    private List<String> images;
    private Integer portionG;
    private Integer mealsPerDay;
    /** 0=存草稿 1=直接发布，默认 1 */
    private Integer status;
    /** 可选：关联的宠物档案 id，仅用于算目标热量，不落库 */
    private Long profileId;
}
