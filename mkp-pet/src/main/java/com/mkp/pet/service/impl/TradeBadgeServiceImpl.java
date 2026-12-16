package com.mkp.pet.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mkp.common.constant.TradeConstants;
import com.mkp.common.dto.TradeBadgeVO;
import com.mkp.common.entity.Apply;
import com.mkp.common.entity.Posting;
import com.mkp.common.entity.TradeOrder;
import com.mkp.pet.mapper.ApplyMapper;
import com.mkp.pet.mapper.PostingMapper;
import com.mkp.pet.mapper.TradeOrderMapper;
import com.mkp.pet.service.TradeBadgeService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class TradeBadgeServiceImpl implements TradeBadgeService {

    private final ApplyMapper applyMapper;
    private final PostingMapper postingMapper;
    private final TradeOrderMapper orderMapper;

    public TradeBadgeServiceImpl(ApplyMapper applyMapper, PostingMapper postingMapper,
                                 TradeOrderMapper orderMapper) {
        this.applyMapper = applyMapper;
        this.postingMapper = postingMapper;
        this.orderMapper = orderMapper;
    }

    @Override
    public TradeBadgeVO badge(Long userId) {
        TradeBadgeVO vo = new TradeBadgeVO();
        if (userId == null) {
            return vo;
        }

        // 1) 待我确认的申请：只看我自己发布的单子
        List<Posting> mine = postingMapper.selectList(new LambdaQueryWrapper<Posting>()
                .select(Posting::getId)
                .eq(Posting::getUserId, userId));
        long applyPending = 0;
        if (!mine.isEmpty()) {
            List<Long> postingIds = new ArrayList<>();
            for (Posting p : mine) {
                postingIds.add(p.getId());
            }
            Long c = applyMapper.selectCount(new LambdaQueryWrapper<Apply>()
                    .in(Apply::getPostingId, postingIds)
                    .eq(Apply::getStatus, TradeConstants.APPLY_PENDING));
            applyPending = c == null ? 0 : c;
        }

        // 2) 待我动作的订单：三种「球在我这边」的状态
        //    · 雇主待送达（0） · 照看者待完成照顾（1 履约中） · 雇主待确认接回（2 待确认接回）
        Long todo = orderMapper.selectCount(new LambdaQueryWrapper<TradeOrder>()
                .and(w -> w
                        .and(a -> a.eq(TradeOrder::getPayerId, userId)
                                .eq(TradeOrder::getStatus, TradeConstants.ORDER_PENDING))
                        .or(b -> b.eq(TradeOrder::getPayeeId, userId)
                                .eq(TradeOrder::getStatus, TradeConstants.ORDER_SERVING))
                        .or(c -> c.eq(TradeOrder::getPayerId, userId)
                                .eq(TradeOrder::getStatus, TradeConstants.ORDER_SETTLING))));
        long orderTodo = todo == null ? 0 : todo;

        vo.setApplyPending((int) applyPending);
        vo.setOrderTodo((int) orderTodo);
        vo.setTotal((int) (applyPending + orderTodo));
        return vo;
    }
}
