package com.mkp.api;

import com.mkp.api.fallback.InternalTradeFeignClientFallback;
import com.mkp.common.dto.TradeOrderVO;
import com.mkp.common.result.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "mkp-pet", contextId = "internalTradeFeignClient", path = "/internal/trade", fallback = InternalTradeFeignClientFallback.class)
public interface InternalTradeFeignClient {

    @GetMapping("/my")
    R<List<TradeOrderVO>> myOrders(@RequestParam("userId") Long userId,
                                   @RequestHeader(value = "X-Internal-Token", required = false) String internalToken);
}
