package com.mkp.pet.service;

import com.mkp.common.dto.TradeBadgeVO;

public interface TradeBadgeService {

    /**
     * 当前用户在交易模块里需要关注的事：
     *   1. 我发布的单子上还有几个待确认的申请；
     *   2. 有几个订单轮到我了（雇主待支付 / 照看者待开始 / 雇主待确认接回）。
     */
    TradeBadgeVO badge(Long userId);
}
