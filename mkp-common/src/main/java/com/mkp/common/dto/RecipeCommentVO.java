package com.mkp.common.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RecipeCommentVO {
    private Long id;
    private Long recipeId;
    private Long userId;
    private String nickname;
    private String avatar;
    private String content;
    private Long parentId;
    private LocalDateTime createTime;
}
