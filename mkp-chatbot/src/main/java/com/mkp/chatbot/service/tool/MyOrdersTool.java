package com.mkp.chatbot.service.tool;

import com.mkp.api.InternalTradeFeignClient;
import com.mkp.chatbot.service.react.CallerIdentity;
import com.mkp.chatbot.service.react.ReActContext;
import com.mkp.chatbot.service.react.Tool;
import com.mkp.common.constant.TradeConstants;
import com.mkp.common.dto.TradeOrderVO;
import com.mkp.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人订单查询工具。
 *
 * <p>用户身份只从 CallerIdentity 取，不接受模型生成的 userId 参数。</p>
 */
@Component
@Slf4j
public class MyOrdersTool implements Tool {

    @Autowired
    private InternalTradeFeignClient internalTradeFeignClient;

    @Value("${mkp.internal.token:}")
    private String internalToken;

    @Override
    public String getName() {
        return "search_my_orders";
    }

    @Override
    public String getDescription() {
        return "查询当前登录用户自己的交易订单。用户提到“我的订单”“我买的”“我卖的”时使用。";
    }

    @Override
    public Map<String, String> getParametersSchema() {
        return new HashMap<>();
    }

    @Override
    public String execute(Map<String, Object> parameters, ReActContext context, CallerIdentity caller) {
        if (caller == null || caller.userId() == null) {
            return "未识别到登录用户，无法查询个人订单。";
        }

        try {
            R<List<TradeOrderVO>> result = internalTradeFeignClient.myOrders(caller.userId(), internalToken);
            if (result == null || result.getCode() != 200
                    || result.getData() == null || result.getData().isEmpty()) {
                return "你目前还没有交易订单。";
            }

            List<TradeOrderVO> orders = result.getData();
            StringBuilder sb = new StringBuilder("你共有 ")
                    .append(orders.size()).append(" 笔订单：\n\n");
            int index = 1;
            for (TradeOrderVO order : orders) {
                sb.append(index++).append(". 订单号：").append(nvl(order.getOrderNo()))
                        .append("，宠物：").append(nvl(order.getPostingPetName()))
                        .append("，类型：").append(categoryName(order.getCategory()))
                        .append("，金额：").append(order.getAmount() == null ? "-" : order.getAmount())
                        .append("，状态：").append(statusName(order.getStatus()))
                        .append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("个人订单查询失败", e);
            return "个人订单查询失败：" + e.getMessage();
        }
    }

    private String categoryName(Integer category) {
        if (category == null) {
            return "未知";
        }
        return category == TradeConstants.CATEGORY_SALE ? "购买" : "寄养";
    }

    private String statusName(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case TradeConstants.ORDER_PENDING -> "待支付";
            case TradeConstants.ORDER_ESCROW -> "托管中";
            case TradeConstants.ORDER_SERVING -> "履约中";
            case TradeConstants.ORDER_SETTLING -> "待结算";
            case TradeConstants.ORDER_COMPLETED -> "已完成";
            case TradeConstants.ORDER_CANCELLED -> "已取消";
            case TradeConstants.ORDER_REFUNDED -> "已退款";
            default -> "状态" + status;
        };
    }

    private String nvl(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}
