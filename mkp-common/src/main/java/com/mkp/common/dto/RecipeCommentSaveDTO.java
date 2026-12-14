package com.mkp.common.dto;

import lombok.Data;

@Data
public class RecipeCommentSaveDTO {
    private String content;
    private Long parentId;
}
