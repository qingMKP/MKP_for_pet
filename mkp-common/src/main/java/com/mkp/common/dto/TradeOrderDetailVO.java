package com.mkp.common.dto;

import com.mkp.common.entity.TradeEvent;

import java.util.List;

/** 订单详情：订单 + 状态流转审计（线下结算模式，没有支付/退款单） */
public class TradeOrderDetailVO {
    private TradeOrderVO order;
    private List<TradeEvent> events;

    public TradeOrderVO getOrder() { return order; }
    public void setOrder(TradeOrderVO order) { this.order = order; }
    public List<TradeEvent> getEvents() { return events; }
    public void setEvents(List<TradeEvent> events) { this.events = events; }
}
