package com.mkp.common.dto;

import lombok.Data;

import java.util.List;

/** AI 配餐请求：必须绑定一只宠物档案，目标决定能量系数 */
@Data
public class RecipeAiRequestDTO {
    private Long profileId;
    /** daily / loss / gain / digest / postop */
    private String purpose;
    /** 家里已有的食材，可选，作为「优先使用」提示给模型 */
    private List<String> existingIngredients;
    /** 用户补充要求，可选（如「不要鱼」「要软一点」） */
    private String notes;
}
