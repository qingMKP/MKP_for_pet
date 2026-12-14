package com.mkp.pet.controller;

import com.mkp.common.dto.TradeOrderVO;
import com.mkp.common.result.R;
import com.mkp.pet.service.TradeOrderService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 服务间内部接口。
 *
 * <p>网关只路由 /api/**，本路径不对外暴露，仅允许 Feign 内部调用。</p>
 */
@RestController
@RequestMapping("/internal/trade")
public class InternalTradeController {

    private final TradeOrderService tradeOrderService;

    @Value("${mkp.internal.token:}")
    private String internalToken;

    public InternalTradeController(TradeOrderService tradeOrderService) {
        this.tradeOrderService = tradeOrderService;
    }

    @GetMapping("/my")
    public R<List<TradeOrderVO>> myOrders(@RequestParam("userId") Long userId,
                                          @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (internalToken != null && !internalToken.isBlank() && !internalToken.equals(token)) {
            return R.fail(403, "非法调用");
        }
        return tradeOrderService.myOrders(userId);
    }
}
