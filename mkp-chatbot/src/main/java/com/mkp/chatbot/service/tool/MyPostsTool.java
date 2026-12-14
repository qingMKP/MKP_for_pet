package com.mkp.chatbot.service.tool;

import com.mkp.api.InternalPostFeignClient;
import com.mkp.chatbot.service.react.CallerIdentity;
import com.mkp.chatbot.service.react.ReActContext;
import com.mkp.chatbot.service.react.Tool;
import com.mkp.common.dto.ChatbotPostVO;
import com.mkp.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人帖子查询工具。
 *
 * <p>用户身份只从 CallerIdentity 取，不接受模型生成的 userId 参数。</p>
 */
@Component
@Slf4j
public class MyPostsTool implements Tool {

    private static final int FETCH_LIMIT = 20;

    @Autowired
    private InternalPostFeignClient internalPostFeignClient;

    @Value("${mkp.internal.token:}")
    private String internalToken;

    @Override
    public String getName() {
        return "search_my_posts";
    }

    @Override
    public String getDescription() {
        return "查询当前登录用户自己发布的社区帖子。用户提到“我的帖子”“我发过什么”时使用。";
    }

    @Override
    public Map<String, String> getParametersSchema() {
        Map<String, String> schema = new HashMap<>();
        schema.put("keyword", "可选，按帖子内容关键词过滤");
        return schema;
    }

    @Override
    public String execute(Map<String, Object> parameters, ReActContext context, CallerIdentity caller) {
        if (caller == null || caller.userId() == null) {
            return "未识别到登录用户，无法查询个人帖子。";
        }

        String keyword = parameters.get("keyword") != null
                ? parameters.get("keyword").toString().trim() : "";

        try {
            R<List<ChatbotPostVO>> result = internalPostFeignClient.myPosts(
                    caller.userId(), FETCH_LIMIT, internalToken);
            if (result == null || result.getCode() != 200
                    || result.getData() == null || result.getData().isEmpty()) {
                return "你还没有发布过帖子。";
            }

            List<ChatbotPostVO> posts = new ArrayList<>();
            for (ChatbotPostVO post : result.getData()) {
                if (keyword.isBlank()
                        || (post.getContent() != null && post.getContent().contains(keyword))) {
                    posts.add(post);
                }
            }

            // 模型可能把“我的帖子”整句当关键词传进来，过滤空时退回全部，避免误报没有内容
            if (posts.isEmpty() && !keyword.isBlank()) {
                posts.addAll(result.getData());
            }

            context.addRelatedPosts(posts);

            StringBuilder sb = new StringBuilder("找到你发布的 ")
                    .append(posts.size()).append(" 篇帖子：\n\n");
            for (int i = 0; i < posts.size(); i++) {
                ChatbotPostVO post = posts.get(i);
                sb.append(i + 1).append(". ").append(post.getContent()).append("\n");
                sb.append("   点赞: ").append(post.getLikeCount()).append("\n\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("个人帖子查询失败", e);
            return "个人帖子查询失败：" + e.getMessage();
        }
    }
}
