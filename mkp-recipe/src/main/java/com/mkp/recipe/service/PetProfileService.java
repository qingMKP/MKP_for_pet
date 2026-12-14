package com.mkp.recipe.service;

import com.mkp.common.dto.PetProfileSaveDTO;
import com.mkp.common.dto.PetProfileVO;
import com.mkp.common.entity.PetProfile;
import com.mkp.common.result.R;

import java.util.List;

public interface PetProfileService {

    R<List<PetProfileVO>> myProfiles(Long userId);

    R<PetProfileVO> detail(Long userId, Long id);

    R<PetProfileVO> save(Long userId, Long id, PetProfileSaveDTO dto);

    R<Void> remove(Long userId, Long id);

    /** 供食谱生成使用：校验归属后返回实体，不属于当前用户直接抛业务异常 */
    PetProfile getOwned(Long userId, Long id);
}
