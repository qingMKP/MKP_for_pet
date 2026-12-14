package com.mkp.common.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 食谱的点赞与收藏。
 * 用 kind 区分：1=点赞 2=收藏，配合唯一键 (recipe_id, user_id, kind) 天然防重复。
 */
@Data
@TableName("mkp_recipe_like")
public class RecipeLike {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long recipeId;
    private Long userId;
    private Integer kind;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
