package com.mkp.pet.task;

import com.mkp.pet.config.TradeSettings;
import com.mkp.pet.mapper.TradeOrderMapper;
import com.mkp.pet.service.TradeOrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 交易超时任务（线下结算模式）。
 *
 * 平台不经手资金，所以只剩一件事：待送达的订单长时间没确认送达，
 * 就自动关单并释放发布单，避免发布单一直被「已匹配」占住。
 * 已经履约中的订单不会自动关闭——宠物正在对方家里，状态必须由双方确认。
 *
 * 每笔走 Service 的独立事务：一笔失败不影响其他笔。
 */
@Component
public class TradeTimeoutTask {

    private static final Logger log = LoggerFactory.getLogger(TradeTimeoutTask.class);

    private final TradeOrderMapper orderMapper;
    private final TradeOrderService tradeOrderService;
    private final TradeSettings tradeSettings;

    public TradeTimeoutTask(TradeOrderMapper orderMapper, TradeOrderService tradeOrderService,
                            TradeSettings tradeSettings) {
        this.orderMapper = orderMapper;
        this.tradeOrderService = tradeOrderService;
        this.tradeSettings = tradeSettings;
    }

    @Scheduled(fixedDelayString = "${mkp.trade.scan-delay-ms:60000}")
    public void scan() {
        cancelExpiredOrders();
    }

    private void cancelExpiredOrders() {
        int limit = tradeSettings.getScanLimit();
        List<Long> ids = orderMapper.findExpiredIds(limit);
        int closed = 0;
        for (Long id : ids) {
            try {
                if (tradeOrderService.cancelExpired(id)) {
                    closed++;
                }
            } catch (Exception e) {
                log.error("超时关单失败：orderId={}", id, e);
            }
        }
        if (closed > 0) {
            log.info("交易超时任务：自动关单 {} 笔（超过 {} 分钟未确认送达）",
                    closed, tradeSettings.getArriveTimeoutMinutes());
        }
    }
}
