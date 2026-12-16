package com.mkp.pet.service;

import com.mkp.common.dto.TradeOrderVO;
import com.mkp.common.dto.TradeOrderDetailVO;
import com.mkp.common.entity.Apply;
import com.mkp.common.entity.Posting;
import com.mkp.common.result.R;

import java.util.List;

/**
 * 交易订单（线下结算模式）。
 *
 * 平台只做信息撮合与履约记录，不代收、不托管、不担保。
 * 费用由雇主与照看者在送达或接回时当面支付，订单只记录履约动作：
 *   0 待送达 → 1 履约中（已送达）→ 2 待确认接回（照顾完成）→ 3 已完成（已接回）
 *   0 → 4 已取消 / 0 → 5 已驳回
 */
public interface TradeOrderService {

    TradeOrderVO createFromApply(Posting posting, Apply apply);

    /** 雇主确认宠物已送达（0 → 1），此后宠物进入照看者家中 */
    R<TradeOrderVO> arrive(Long userId, Long orderId);

    /** 照看者确认已完成照顾（1 → 2），等雇主来接回 */
    R<TradeOrderVO> careDone(Long userId, Long orderId);

    /** 雇主确认已接回宠物（2 → 3），订单完成 */
    R<TradeOrderVO> complete(Long userId, Long orderId);

    /** 送达前任一方取消（0 → 4） */
    R<TradeOrderVO> cancel(Long userId, Long orderId);

    /**
     * 送达时发现寄养环境与申请照片不符 → 雇主驳回（0 → 5）。
     * 原因必填并留痕；发布单回到开放状态，宠物可以另找照看者。
     */
    R<TradeOrderVO> reject(Long userId, Long orderId, String reason);

    R<List<TradeOrderVO>> myOrders(Long userId);

    /** 订单详情：订单 + 履约进度事件（仅订单参与方可看） */
    R<TradeOrderDetailVO> detail(Long userId, Long orderId);

    /** 超时未送达 → 系统关闭订单并释放发布单（定时任务调用，单笔独立事务） */
    boolean cancelExpired(Long orderId);
}
