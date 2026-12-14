package com.mkp.api;

import com.mkp.api.fallback.InternalPostFeignClientFallback;
import com.mkp.common.dto.ChatbotPostVO;
import com.mkp.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "mkp-post", contextId = "internalPostFeignClient", path = "/internal/post", fallback = InternalPostFeignClientFallback.class)
public interface InternalPostFeignClient {

    @GetMapping("/my")
    R<List<ChatbotPostVO>> myPosts(@RequestParam("userId") Long userId,
                                   @RequestParam(value = "limit", required = false) Integer limit,
                                   @RequestHeader(value = "X-Internal-Token", required = false) String internalToken);
}
