package com.mkp.recipe.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.RecipeComment;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RecipeCommentMapper extends BaseMapper<RecipeComment> {
}
