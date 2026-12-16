package com.mkp.pet.controller;

import com.mkp.common.dto.TradeOrderDetailVO;
import com.mkp.common.dto.TradeOrderVO;
import com.mkp.common.dto.TradeBadgeVO;
import com.mkp.common.result.R;
import com.mkp.pet.service.TradeBadgeService;
import com.mkp.pet.service.TradeOrderService;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * 交易订单（线下结算模式）。
 * 平台不代收资金，所以这里没有 pay / refund / 结算接口，只有履约动作：
 * arrive（送达）/ care-done（完成照顾）/ complete（接回）/ cancel（取消）/ reject（驳回）。
 */
@RestController
@RequestMapping("/api/trade")
public class TradeOrderController {

    private final TradeOrderService tradeOrderService;
    private final TradeBadgeService tradeBadgeService;

    public TradeOrderController(TradeOrderService tradeOrderService,
                                TradeBadgeService tradeBadgeService) {
        this.tradeOrderService = tradeOrderService;
        this.tradeBadgeService = tradeBadgeService;
    }

    private Long getUserId(HttpServletRequest request) {
        String header = request.getHeader("X-User-Id");
        return header != null ? Long.parseLong(header) : null;
    }

    @GetMapping("/my")
    public R<List<TradeOrderVO>> my(HttpServletRequest request) {
        return tradeOrderService.myOrders(getUserId(request));
    }

    /** 交易红点：待我处理的申请 + 待我动作的订单 */
    @GetMapping("/badge")
    public R<TradeBadgeVO> badge(HttpServletRequest request) {
        return R.ok(tradeBadgeService.badge(getUserId(request)));
    }

    @GetMapping("/{id}")
    public R<TradeOrderDetailVO> detail(@PathVariable Long id, HttpServletRequest request) {
        return tradeOrderService.detail(getUserId(request), id);
    }

    /** 雇主确认宠物已送达 */
    @PostMapping("/{id}/arrive")
    public R<TradeOrderVO> arrive(@PathVariable Long id, HttpServletRequest request) {
        return tradeOrderService.arrive(getUserId(request), id);
    }

    /** 照看者确认完成照顾 */
    @PostMapping("/{id}/care-done")
    public R<TradeOrderVO> careDone(@PathVariable Long id, HttpServletRequest request) {
        return tradeOrderService.careDone(getUserId(request), id);
    }

    /** 雇主确认已接回宠物 */
    @PostMapping("/{id}/complete")
    public R<TradeOrderVO> complete(@PathVariable Long id, HttpServletRequest request) {
        return tradeOrderService.complete(getUserId(request), id);
    }

    /** 送达前任一方取消 */
    @PostMapping("/{id}/cancel")
    public R<TradeOrderVO> cancel(@PathVariable Long id, HttpServletRequest request) {
        return tradeOrderService.cancel(getUserId(request), id);
    }

    /** 送达时发现环境与照片不符 → 雇主驳回（原因必填） */
    @PostMapping("/{id}/reject")
    public R<TradeOrderVO> reject(@PathVariable Long id,
                                  @RequestBody(required = false) Map<String, String> body,
                                  HttpServletRequest request) {
        String reason = body == null ? null : body.get("reason");
        return tradeOrderService.reject(getUserId(request), id, reason);
    }
}
