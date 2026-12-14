package com.mkp.recipe.service;

import com.mkp.common.dto.PageResult;
import com.mkp.common.dto.RecipeCommentSaveDTO;
import com.mkp.common.dto.RecipeCommentVO;
import com.mkp.common.dto.RecipeDetailVO;
import com.mkp.common.dto.RecipeSaveDTO;
import com.mkp.common.dto.RecipeVO;
import com.mkp.common.result.R;

import java.util.List;
import java.util.Map;

public interface RecipeService {

    R<PageResult<RecipeVO>> list(Long currentUserId, String species, String purpose,
                                 String keyword, String sort, Boolean mine,
                                 Integer page, Integer size);

    R<RecipeDetailVO> detail(Long currentUserId, Long id);

    R<RecipeVO> create(Long userId, RecipeSaveDTO dto);

    R<RecipeVO> update(Long userId, Long id, RecipeSaveDTO dto);

    R<Void> remove(Long userId, Long id);

    /** 点赞开关，返回 {liked, likeCount} */
    R<Map<String, Object>> toggleLike(Long userId, Long id);

    /** 收藏开关，返回 {favorited, favoriteCount} */
    R<Map<String, Object>> toggleFavorite(Long userId, Long id);

    R<List<RecipeCommentVO>> comments(Long currentUserId, Long id);

    R<RecipeCommentVO> addComment(Long userId, Long id, RecipeCommentSaveDTO dto);

    /* ==================== 后台管理 ==================== */

    /** 全量列表（含草稿与已下架），供后台审核 */
    R<PageResult<RecipeVO>> adminList(String keyword, Integer status, Integer page, Integer size);

    /** 上/下架与恢复草稿：0=草稿 1=发布 2=下架 */
    R<Void> adminSetStatus(Long id, Integer status);

    R<Void> adminDelete(Long id);
}
