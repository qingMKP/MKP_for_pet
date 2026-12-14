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
    /**
     * 是否「只用家里已有的食材」。
     * true  = 硬约束：模型只能从这些食材里选，缺的由系统算出来告诉用户该补什么；
     * false = 允许模型补充，但补充的食材会单独列出，不算进「已有食材」。
     */
    private Boolean onlyExisting;
    /** 用户补充要求，可选（如「不要鱼」「要软一点」） */
    private String notes;
}
