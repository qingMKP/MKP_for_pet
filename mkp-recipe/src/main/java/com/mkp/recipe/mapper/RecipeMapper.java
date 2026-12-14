package com.mkp.recipe.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.Recipe;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 计数一律走条件 UPDATE，不做「先查再改」——
 * 读后写在并发下会双双通过，只有原子自增才能保证计数不丢。
 * delta 为负数时附带 >= 0 保护，避免取消点赞把计数打成负数。
 */
@Mapper
public interface RecipeMapper extends BaseMapper<Recipe> {

    @Update("UPDATE mkp_recipe SET like_count = like_count + #{delta} "
            + "WHERE id = #{id} AND like_count + #{delta} >= 0 AND deleted = 0")
    int incrLike(@Param("id") Long id, @Param("delta") int delta);

    @Update("UPDATE mkp_recipe SET favorite_count = favorite_count + #{delta} "
            + "WHERE id = #{id} AND favorite_count + #{delta} >= 0 AND deleted = 0")
    int incrFavorite(@Param("id") Long id, @Param("delta") int delta);

    @Update("UPDATE mkp_recipe SET comment_count = comment_count + #{delta} "
            + "WHERE id = #{id} AND comment_count + #{delta} >= 0 AND deleted = 0")
    int incrComment(@Param("id") Long id, @Param("delta") int delta);

    @Update("UPDATE mkp_recipe SET view_count = view_count + 1 WHERE id = #{id} AND deleted = 0")
    int incrView(@Param("id") Long id);
}
