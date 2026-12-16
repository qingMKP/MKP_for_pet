package com.mkp.pet.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 交易可调参数（改配置即可，不动代码）。
 *
 * arriveTimeoutMinutes 待送达订单多久没确认送达 → 定时任务自动关闭并释放发布单
 * scanLimit            每轮扫描最多处理多少笔（分页限速，避免一次锁大量行）
 * minStartLeadMinutes  发布寄养时，开始时间至少要距现在多少分钟（否则发布即不可见）
 *
 * 线下结算模式下已经没有任何「支付 / 自动结算」相关的参数了。
 */
@Component
public class TradeSettings {

    @Value("${mkp.trade.arrive-timeout-minutes:1440}")
    private int arriveTimeoutMinutes;

    @Value("${mkp.trade.scan-limit:200}")
    private int scanLimit;

    @Value("${mkp.trade.min-start-lead-minutes:5}")
    private int minStartLeadMinutes;

    public int getArriveTimeoutMinutes() { return arriveTimeoutMinutes; }
    public int getScanLimit() { return scanLimit; }
    public int getMinStartLeadMinutes() { return minStartLeadMinutes; }
}
