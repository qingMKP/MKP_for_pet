package com.mkp.api.fallback;

import com.mkp.api.InternalPostFeignClient;
import com.mkp.common.dto.ChatbotPostVO;
import com.mkp.common.result.R;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class InternalPostFeignClientFallback implements InternalPostFeignClient {

    @Override
    public R<List<ChatbotPostVO>> myPosts(Long userId, Integer limit, String internalToken) {
        return R.ok(List.of());
    }
}
