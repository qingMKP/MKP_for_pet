package com.mkp.api.fallback;

import com.mkp.api.InternalTradeFeignClient;
import com.mkp.common.dto.TradeOrderVO;
import com.mkp.common.result.R;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class InternalTradeFeignClientFallback implements InternalTradeFeignClient {

    @Override
    public R<List<TradeOrderVO>> myOrders(Long userId, String internalToken) {
        return R.ok(List.of());
    }
}
