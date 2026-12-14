package com.mkp.chatbot.service.react;

/**
 * 本次请求的调用者身份。
 *
 * <p>由调用侧写入 Spring AI 的 ToolContext，模型看不到、也改不了；
 * 工具只读取，用来做数据隔离和权限判断。</p>
 *
 * @param userId         当前登录用户 ID，未登录为 null
 * @param conversationId 当前会话 ID
 * @param channel        调用渠道，缺省 web
 * @param role           用户角色
 */
public record CallerIdentity(Long userId, Long conversationId, String channel, String role) {

    public static final String DEFAULT_CHANNEL = "web";

    public CallerIdentity {
        if (channel == null || channel.isBlank()) {
            channel = DEFAULT_CHANNEL;
        }
    }
}
