package com.mkp.common.dto;

import lombok.Data;

/**
 * 「我的交易」红点计数。
 * 分两块：待我处理的申请（别人申请我的单子）+ 待我动作的订单（付钱/开始/确认接回）。
 */
@Data
public class TradeBadgeVO {
    private Integer applyPending = 0;
    private Integer orderTodo = 0;
    private Integer total = 0;
}
