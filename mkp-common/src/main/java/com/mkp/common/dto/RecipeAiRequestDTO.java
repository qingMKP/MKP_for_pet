package com.mkp.common.dto;

import lombok.Data;

import java.util.List;

/** AI 配餐请求：可绑定宠物档案，也可带一份临时宠物信息（不保存） */
@Data
public class RecipeAiRequestDTO {
    /** 已保存的宠物档案 id；与 tempProfile 二选一 */
    private Long profileId;
    /** 临时宠物信息：profileId 为空时使用，只在本次计算中生效，不落库 */
    private RecipeAiTempProfileDTO tempProfile;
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
