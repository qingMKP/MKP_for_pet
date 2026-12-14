package com.mkp.post.controller;

import com.mkp.common.dto.ChatbotPostVO;
import com.mkp.common.result.R;
import com.mkp.post.service.PostService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 服务间内部接口。
 *
 * <p>网关只路由 /api/**，本路径不对外暴露，仅允许 Feign 内部调用。</p>
 */
@RestController
@RequestMapping("/internal/post")
public class InternalPostController {

    private final PostService postService;

    @Value("${mkp.internal.token:}")
    private String internalToken;

    public InternalPostController(PostService postService) {
        this.postService = postService;
    }

    @GetMapping("/my")
    public R<List<ChatbotPostVO>> myPosts(@RequestParam("userId") Long userId,
                                          @RequestParam(value = "limit", required = false) Integer limit,
                                          @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (internalToken != null && !internalToken.isBlank() && !internalToken.equals(token)) {
            return R.fail(403, "非法调用");
        }
        return postService.myPosts(userId, limit);
    }
}
