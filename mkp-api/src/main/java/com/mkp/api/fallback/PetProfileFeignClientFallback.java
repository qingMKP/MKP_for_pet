package com.mkp.api.fallback;

import com.mkp.api.PetProfileFeignClient;
import com.mkp.common.dto.PetProfileVO;
import com.mkp.common.result.R;
import org.springframework.stereotype.Component;

/**
 * 食谱服务不可用时的降级：返回失败码，让调用方回退到「用表单手填的数据」，
 * 而不是拿着假档案去算营养。
 */
@Component
public class PetProfileFeignClientFallback implements PetProfileFeignClient {

    @Override
    public R<PetProfileVO> get(Long id, Long userId) {
        return R.fail("宠物档案服务不可用，请改为手动填写宠物信息");
    }
}
