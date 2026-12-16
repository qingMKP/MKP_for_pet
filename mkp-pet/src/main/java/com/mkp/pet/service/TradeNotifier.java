package com.mkp.pet.service;

import com.mkp.pet.client.ChatNotifyClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 交易站内通知。
 *
 * 一律「尽力而为」：通知失败只记日志，绝不让它把交易主流程拖回滚——
 * 用户能不能收到消息，不该决定一笔钱能不能结算。
 */
@Component
public class TradeNotifier {

    private static final Logger log = LoggerFactory.getLogger(TradeNotifier.class);

    private final ChatNotifyClient chatNotifyClient;

    public TradeNotifier(ChatNotifyClient chatNotifyClient) {
        this.chatNotifyClient = chatNotifyClient;
    }

    public void notify(Long toUserId, String content) {
        if (toUserId == null || toUserId <= 0 || content == null || content.isBlank()) {
            return;
        }
        try {
            chatNotifyClient.sendSystemMessage(toUserId, "【MKP 交易】" + content);
        } catch (Exception e) {
            log.warn("交易通知发送失败 toUserId={}：{}", toUserId, e.getMessage());
        }
    }
}
