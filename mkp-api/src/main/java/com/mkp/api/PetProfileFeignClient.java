package com.mkp.api;

import com.mkp.api.fallback.PetProfileFeignClientFallback;
import com.mkp.common.dto.PetProfileVO;
import com.mkp.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 读取 mkp-recipe 里的宠物档案。
 *
 * 走 /internal/** 内部接口：不经网关、用内部令牌做最小防护，
 * 与 mkp-pet → mkp-chat 发私信是同一套做法。
 */
@FeignClient(name = "mkp-recipe", contextId = "petProfileFeignClient",
        path = "/internal/pet-profile", fallback = PetProfileFeignClientFallback.class)
public interface PetProfileFeignClient {

    @GetMapping("/{id}")
    R<PetProfileVO> get(@PathVariable("id") Long id, @RequestParam("userId") Long userId);
}
