package com.mkp.pet.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mkp.common.constant.TradeConstants;
import com.mkp.common.dto.TradeOrderDetailVO;
import com.mkp.common.dto.TradeOrderVO;
import com.mkp.common.entity.Apply;
import com.mkp.common.entity.Posting;
import com.mkp.common.entity.TradeEvent;
import com.mkp.common.entity.TradeOrder;
import com.mkp.common.result.R;
import com.mkp.pet.config.TradeSettings;
import com.mkp.pet.mapper.PostingMapper;
import com.mkp.pet.mapper.TradeEventMapper;
import com.mkp.pet.mapper.TradeOrderMapper;
import com.mkp.pet.service.PostingService;
import com.mkp.pet.service.TradeNotifier;
import com.mkp.pet.service.TradeOrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 交易订单（线下结算模式）。
 *
 * 平台只做「信息撮合 + 履约记录」：不代收、不托管、不担保，费用由双方当面支付。
 * 因此订单里没有任何资金动作，只有四个履约动作，全部走 CAS 条件更新：
 *   0 待送达 → 1 履约中（雇主确认送达）→ 2 待确认接回（照看者完成照顾）→ 3 已完成（雇主接回）
 *   0 → 4 已取消（任一方取消 / 超时未送达）   0 → 5 已驳回（送达发现不符）
 * 每次流转都会写一条审计事件，留下「谁、在什么时候、做了什么」。
 */
@Service
public class TradeOrderServiceImpl implements TradeOrderService {

    private static final Logger log = LoggerFactory.getLogger(TradeOrderServiceImpl.class);
    private static final DateTimeFormatter ORDER_NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final TradeOrderMapper orderMapper;
    private final PostingMapper postingMapper;
    private final PostingService postingService;
    private final TradeEventMapper tradeEventMapper;
    private final TradeSettings tradeSettings;
    private final TradeNotifier tradeNotifier;

    public TradeOrderServiceImpl(TradeOrderMapper orderMapper, PostingMapper postingMapper,
                                 PostingService postingService,
                                 TradeEventMapper tradeEventMapper, TradeSettings tradeSettings,
                                 TradeNotifier tradeNotifier) {
        this.orderMapper = orderMapper;
        this.postingMapper = postingMapper;
        this.postingService = postingService;
        this.tradeEventMapper = tradeEventMapper;
        this.tradeSettings = tradeSettings;
        this.tradeNotifier = tradeNotifier;
    }

    // ==================== 下单 ====================

    @Override
    public TradeOrderVO createFromApply(Posting posting, Apply apply) {
        TradeOrder order = new TradeOrder();
        order.setPostingId(posting.getId());
        order.setApplyId(apply.getId());
        order.setCategory(posting.getCategory());

        // 资金方向仍由分类推导（用于页面文案：谁该付钱给谁），但平台不经手资金：
        //   寄养 2 => 发布者(宠物主人)付费，申请人(照看者)收款
        //   出售 3 => 申请人(买家)付费，发布者(卖家)收款
        if (TradeConstants.deriveDirection(posting.getCategory()) == TradeConstants.DIRECTION_DEMAND) {
            order.setPayerId(posting.getUserId());
            order.setPayeeId(apply.getApplicantId());
        } else {
            order.setPayerId(apply.getApplicantId());
            order.setPayeeId(posting.getUserId());
        }

        order.setAmount(calcAmount(posting));
        order.setStatus(TradeConstants.ORDER_PENDING);
        // 超过这个时间还没确认送达，定时任务会把订单关掉并释放发布单
        order.setExpireTime(LocalDateTime.now().plusMinutes(tradeSettings.getArriveTimeoutMinutes()));
        insertWithRetry(order);
        recordEvent(order.getId(), null, TradeConstants.ORDER_PENDING, posting.getUserId(),
                "下单：等待雇主确认送达（费用当面结算）");
        return toVO(order, posting, posting.getUserId());
    }

    private BigDecimal calcAmount(Posting posting) {
        BigDecimal price = posting.getPrice();
        if (price == null) {
            throw new RuntimeException("该发布单未设置价格，无法生成订单");
        }
        if (posting.getCategory() == TradeConstants.CATEGORY_FOSTER
                && posting.getPriceUnit() != null
                && posting.getDurationMinutes() != null) {
            int minutes = posting.getDurationMinutes();
            switch (posting.getPriceUnit()) {
                case TradeConstants.PRICE_UNIT_DAY:
                    return price.multiply(BigDecimal.valueOf(minutes))
                            .divide(BigDecimal.valueOf(1440), 2, RoundingMode.HALF_UP);
                case TradeConstants.PRICE_UNIT_HOUR:
                    return price.multiply(BigDecimal.valueOf(minutes))
                            .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
                case TradeConstants.PRICE_UNIT_MINUTE:
                    return price.multiply(BigDecimal.valueOf(minutes));
                default:
                    return price;
            }
        }
        return price;
    }

    // ==================== 履约动作 ====================

    /** 雇主确认送达：0 → 1 */
    @Override
    @Transactional
    public R<TradeOrderVO> arrive(Long userId, Long orderId) {
        TradeOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            return R.fail(R.NOT_FOUND, "订单不存在");
        }
        if (!order.getPayerId().equals(userId)) {
            return R.fail(R.FORBIDDEN, "只有雇主才能确认宠物已送达");
        }
        int rows = orderMapper.markArrived(orderId);
        if (rows == 0) {
            return casMiss(orderId, userId, TradeConstants.ORDER_SERVING, "无法确认送达");
        }
        order.setStatus(TradeConstants.ORDER_SERVING);
        order.setArriveTime(LocalDateTime.now());
        recordEvent(order.getId(), TradeConstants.ORDER_PENDING, TradeConstants.ORDER_SERVING,
                userId, "雇主确认宠物已送达，进入照看阶段");
        tradeNotifier.notify(order.getPayeeId(), "雇主已确认宠物送达，请开始照顾");
        return R.ok(toVO(order, null, userId));
    }

    /** 照看者确认完成照顾：1 → 2 */
    @Override
    @Transactional
    public R<TradeOrderVO> careDone(Long userId, Long orderId) {
        TradeOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            return R.fail(R.NOT_FOUND, "订单不存在");
        }
        if (!order.getPayeeId().equals(userId)) {
            return R.fail(R.FORBIDDEN, "只有照看者才能确认完成照顾");
        }
        int rows = orderMapper.markCareDone(orderId);
        if (rows == 0) {
            return casMiss(orderId, userId, TradeConstants.ORDER_SETTLING, "无法确认完成照顾");
        }
        order.setStatus(TradeConstants.ORDER_SETTLING);
        order.setCareDoneTime(LocalDateTime.now());
        recordEvent(order.getId(), TradeConstants.ORDER_SERVING, TradeConstants.ORDER_SETTLING,
                userId, "照看者确认已完成照顾，等待雇主接回");
        tradeNotifier.notify(order.getPayerId(), "照看者已完成照顾，可以来接回宠物了");
        return R.ok(toVO(order, null, userId));
    }

    /** 雇主确认接回：2 → 3 */
    @Override
    @Transactional
    public R<TradeOrderVO> complete(Long userId, Long orderId) {
        TradeOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            return R.fail(R.NOT_FOUND, "订单不存在");
        }
        if (!order.getPayerId().equals(userId)) {
            return R.fail(R.FORBIDDEN, "只有雇主才能确认接回");
        }
        int rows = orderMapper.markCompleted(orderId);
        if (rows == 0) {
            return casMiss(orderId, userId, TradeConstants.ORDER_COMPLETED, "无法确认接回");
        }
        order.setStatus(TradeConstants.ORDER_COMPLETED);
        order.setCompleteTime(LocalDateTime.now());
        closePosting(order.getPostingId());
        recordEvent(order.getId(), TradeConstants.ORDER_SETTLING, TradeConstants.ORDER_COMPLETED,
                userId, "雇主确认接回宠物，订单完成");
        tradeNotifier.notify(order.getPayeeId(), "雇主已接回宠物，订单完成，欢迎互相评价");
        postingService.broadcastAfterCommit();
        return R.ok(toVO(order, null, userId));
    }

    /** 送达前任一方取消：0 → 4 */
    @Override
    @Transactional
    public R<TradeOrderVO> cancel(Long userId, Long orderId) {
        TradeOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            return R.fail(R.NOT_FOUND, "订单不存在");
        }
        if (!order.getPayerId().equals(userId) && !order.getPayeeId().equals(userId)) {
            return R.fail(R.FORBIDDEN, "只有订单参与方才能取消");
        }
        int rows = orderMapper.markCancelled(orderId);
        if (rows == 0) {
            return casMiss(orderId, userId, TradeConstants.ORDER_CANCELLED, "无法取消");
        }
        order.setStatus(TradeConstants.ORDER_CANCELLED);
        releasePosting(order.getPostingId());
        recordEvent(order.getId(), TradeConstants.ORDER_PENDING, TradeConstants.ORDER_CANCELLED,
                userId, "送达前取消订单，发布单重新开放");
        Long other = order.getPayerId().equals(userId) ? order.getPayeeId() : order.getPayerId();
        tradeNotifier.notify(other, "对方已取消这笔订单");
        postingService.broadcastAfterCommit();
        return R.ok(toVO(order, null, userId));
    }

    /**
     * 送达时驳回（0 → 5）。
     * 雇主到场发现实际环境与申请照片不符时可驳回：原因必填、写入订单与审计事件、
     * 发布单回到开放，宠物可以改约其他照看者。平台不经手资金，所以也没有退款动作。
     */
    @Override
    @Transactional
    public R<TradeOrderVO> reject(Long userId, Long orderId, String reason) {
        TradeOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            return R.fail(R.NOT_FOUND, "订单不存在");
        }
        if (!order.getPayerId().equals(userId)) {
            return R.fail(R.FORBIDDEN, "只有雇主才能驳回");
        }
        if (reason == null || reason.isBlank()) {
            return R.fail("请填写驳回原因，方便对方知道问题出在哪");
        }
        if (reason.length() > 300) {
            return R.fail("驳回原因不能超过 300 字");
        }
        int rows = orderMapper.markRejected(orderId);
        if (rows == 0) {
            return casMiss(orderId, userId, TradeConstants.ORDER_REJECTED, "无法驳回");
        }
        String trimmed = reason.trim();
        order.setStatus(TradeConstants.ORDER_REJECTED);
        order.setRejectReason(trimmed);
        TradeOrder patch = new TradeOrder();
        patch.setId(orderId);
        patch.setRejectReason(trimmed);
        orderMapper.updateById(patch);

        releasePosting(order.getPostingId());
        recordEvent(order.getId(), TradeConstants.ORDER_PENDING, TradeConstants.ORDER_REJECTED,
                userId, "送达后发现与照片不符，驳回：" + trimmed);
        tradeNotifier.notify(order.getPayeeId(), "雇主反映寄养环境与照片不符，已驳回该订单：" + trimmed);
        postingService.broadcastAfterCommit();
        return R.ok(toVO(order, null, userId));
    }

    /**
     * 超时未送达 → 系统关闭订单并释放发布单。
     * 到期时间由 markExpired 里的条件兜住，并发/重复调用都安全（第二次返回 0 行）。
     */
    @Override
    @Transactional
    public boolean cancelExpired(Long orderId) {
        if (orderMapper.markExpired(orderId) == 0) {
            return false;
        }
        TradeOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            return false;
        }
        order.setStatus(TradeConstants.ORDER_CANCELLED);
        releasePosting(order.getPostingId());
        recordEvent(order.getId(), TradeConstants.ORDER_PENDING, TradeConstants.ORDER_CANCELLED,
                TradeConstants.OPERATOR_SYSTEM, "超时未确认送达，系统自动取消并释放发布单");
        tradeNotifier.notify(order.getPayerId(), "订单因超时未确认送达已自动取消，发布单已重新开放");
        postingService.broadcastAfterCommit();
        return true;
    }

    // ==================== 查询 ====================

    @Override
    public R<TradeOrderDetailVO> detail(Long userId, Long orderId) {
        TradeOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            return R.fail(R.NOT_FOUND, "订单不存在");
        }
        if (userId == null || (!order.getPayerId().equals(userId) && !order.getPayeeId().equals(userId))) {
            return R.fail(R.FORBIDDEN, "无权查看该订单");
        }
        TradeOrderDetailVO vo = new TradeOrderDetailVO();
        vo.setOrder(toVO(order, postingMapper.selectById(order.getPostingId()), userId));
        vo.setEvents(tradeEventMapper.selectList(new LambdaQueryWrapper<TradeEvent>()
                .eq(TradeEvent::getOrderId, orderId).orderByAsc(TradeEvent::getId)));
        return R.ok(vo);
    }

    @Override
    public R<List<TradeOrderVO>> myOrders(Long userId) {
        List<TradeOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .and(w -> w.eq(TradeOrder::getPayerId, userId).or().eq(TradeOrder::getPayeeId, userId))
                .orderByDesc(TradeOrder::getCreateTime));
        Map<Long, Posting> postingMap = new HashMap<>();
        if (!orders.isEmpty()) {
            List<Long> postingIds = new ArrayList<>();
            for (TradeOrder o : orders) {
                if (o.getPostingId() != null) {
                    postingIds.add(o.getPostingId());
                }
            }
            if (!postingIds.isEmpty()) {
                for (Posting p : postingMapper.selectBatchIds(postingIds)) {
                    postingMap.put(p.getId(), p);
                }
            }
        }
        List<TradeOrderVO> vos = new ArrayList<>();
        for (TradeOrder o : orders) {
            vos.add(toVO(o, postingMap.get(o.getPostingId()), userId));
        }
        return R.ok(vos);
    }

    // ==================== 内部方法 ====================

    private void closePosting(Long postingId) {
        int rows = postingMapper.casStatus(postingId, TradeConstants.POSTING_MATCHED, TradeConstants.POSTING_CLOSED);
        if (rows == 0) {
            log.warn("订单已完成但发布单未从「已匹配」关闭：postingId={}（可能已被下架/改状态），需人工核对", postingId);
        }
    }

    private void releasePosting(Long postingId) {
        int rows = postingMapper.casStatus(postingId, TradeConstants.POSTING_MATCHED, TradeConstants.POSTING_OPEN);
        if (rows == 0) {
            log.warn("订单已取消/驳回但发布单未回到「开放中」：postingId={}（可能已被下架/改状态），需人工核对", postingId);
        }
    }

    private R<TradeOrderVO> casMiss(Long orderId, Long viewUserId, int target, String action) {
        TradeOrder latest = orderMapper.selectById(orderId);
        if (latest == null) {
            return R.fail(R.NOT_FOUND, "订单不存在");
        }
        if (reached(latest.getStatus(), target)) {
            return R.ok(toVO(latest, null, viewUserId));
        }
        return R.fail(action + "（当前状态：" + statusName(latest.getStatus()) + "）");
    }

    private boolean reached(int current, int target) {
        switch (target) {
            case TradeConstants.ORDER_SERVING:
                return current >= TradeConstants.ORDER_SERVING && current <= TradeConstants.ORDER_COMPLETED;
            case TradeConstants.ORDER_SETTLING:
                return current == TradeConstants.ORDER_SETTLING || current == TradeConstants.ORDER_COMPLETED;
            case TradeConstants.ORDER_COMPLETED:
                return current == TradeConstants.ORDER_COMPLETED;
            case TradeConstants.ORDER_CANCELLED:
                return current == TradeConstants.ORDER_CANCELLED;
            case TradeConstants.ORDER_REJECTED:
                return current == TradeConstants.ORDER_REJECTED;
            default:
                return current == target;
        }
    }

    private String statusName(int status) {
        switch (status) {
            case TradeConstants.ORDER_PENDING:   return "待送达";
            case TradeConstants.ORDER_SERVING:   return "履约中";
            case TradeConstants.ORDER_SETTLING:  return "待确认接回";
            case TradeConstants.ORDER_COMPLETED: return "已完成";
            case TradeConstants.ORDER_CANCELLED: return "已取消";
            case TradeConstants.ORDER_REJECTED:  return "已驳回";
            default: return "未知(" + status + ")";
        }
    }

    private void recordEvent(Long orderId, Integer fromStatus, int toStatus, long operatorId, String remark) {
        TradeEvent event = new TradeEvent();
        event.setOrderId(orderId);
        event.setFromStatus(fromStatus);
        event.setToStatus(toStatus);
        event.setOperatorId(operatorId);
        event.setRemark(remark);
        tradeEventMapper.insert(event);
    }

    private void insertWithRetry(TradeOrder order) {
        for (int attempt = 1; ; attempt++) {
            order.setOrderNo("MKP" + LocalDateTime.now().format(ORDER_NO_FMT)
                    + String.format("%06d", ThreadLocalRandom.current().nextInt(1000000)));
            try {
                orderMapper.insert(order);
                return;
            } catch (DuplicateKeyException e) {
                if (attempt >= 3) {
                    throw new RuntimeException("订单号生成冲突，请重试");
                }
                log.warn("订单号冲突，重试第 {} 次：orderNo={}", attempt, order.getOrderNo());
            }
        }
    }

    private TradeOrderVO toVO(TradeOrder order, Posting posting, Long currentUserId) {
        TradeOrderVO vo = new TradeOrderVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setPostingId(order.getPostingId());
        vo.setApplyId(order.getApplyId());
        vo.setCategory(order.getCategory());
        vo.setPayerId(order.getPayerId());
        vo.setPayeeId(order.getPayeeId());
        vo.setAmount(order.getAmount());
        vo.setStatus(order.getStatus());
        vo.setArriveTime(order.getArriveTime());
        vo.setCareDoneTime(order.getCareDoneTime());
        vo.setCompleteTime(order.getCompleteTime());
        vo.setRejectReason(order.getRejectReason());
        vo.setExpireTime(order.getExpireTime());
        vo.setCreateTime(order.getCreateTime());
        if (currentUserId != null) {
            vo.setCounterPartyId(order.getPayerId().equals(currentUserId)
                    ? order.getPayeeId() : order.getPayerId());
        }
        if (posting != null) {
            vo.setPostingPetName(posting.getPetName());
            String images = posting.getImages();
            vo.setPostingImage(images != null && !images.isEmpty() ? images.split(",")[0] : null);
        }
        return vo;
    }
}
