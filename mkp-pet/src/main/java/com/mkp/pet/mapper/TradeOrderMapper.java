package com.mkp.pet.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mkp.common.entity.TradeOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 订单状态流转（线下结算模式）。
 *
 * 平台只做撮合与履约记录，不代收、不托管，所以这里没有「支付/退款/结算」，
 * 只有四个履约动作的条件更新：
 *   0 待送达 → 1 履约中（雇主确认送达）
 *   1 履约中 → 2 待确认接回（照看者确认完成照顾）
 *   2 待确认接回 → 3 已完成（雇主确认接回）
 *   0 → 4 已取消（任一方取消 / 超时未送达）
 *   0 → 5 已驳回（送达时发现环境与照片不符）
 *
 * 状态一律 CAS：WHERE status = 期望值，影响行数为 0 即并发冲突，绝不静默成功。
 */
@Mapper
public interface TradeOrderMapper extends BaseMapper<TradeOrder> {

    /** 雇主确认已送达：0 → 1 */
    @Update("UPDATE mkp_trade_order SET status = 1, arrive_time = NOW() "
            + "WHERE id = #{id} AND status = 0 AND deleted = 0")
    int markArrived(@Param("id") Long id);

    /** 照看者确认完成照顾：1 → 2 */
    @Update("UPDATE mkp_trade_order SET status = 2, care_done_time = NOW() "
            + "WHERE id = #{id} AND status = 1 AND deleted = 0")
    int markCareDone(@Param("id") Long id);

    /** 雇主确认接回：2 → 3 */
    @Update("UPDATE mkp_trade_order SET status = 3, complete_time = NOW() "
            + "WHERE id = #{id} AND status = 2 AND deleted = 0")
    int markCompleted(@Param("id") Long id);

    /** 送达前取消：0 → 4 */
    @Update("UPDATE mkp_trade_order SET status = 4 WHERE id = #{id} AND status = 0 AND deleted = 0")
    int markCancelled(@Param("id") Long id);

    /** 送达时驳回：0 → 5 */
    @Update("UPDATE mkp_trade_order SET status = 5 WHERE id = #{id} AND status = 0 AND deleted = 0")
    int markRejected(@Param("id") Long id);

    /** 超时未送达：只有「仍待送达且已到期」的订单才会被关闭（到期时间是硬条件） */
    @Update("UPDATE mkp_trade_order SET status = 4 WHERE id = #{id} AND status = 0 "
            + "AND expire_time IS NOT NULL AND expire_time < NOW() AND deleted = 0")
    int markExpired(@Param("id") Long id);

    /** 待送达且已超时的订单 ID（关单任务扫描用，分页限速） */
    @Select("SELECT id FROM mkp_trade_order WHERE status = 0 AND expire_time IS NOT NULL AND expire_time < NOW() "
            + "AND deleted = 0 ORDER BY id LIMIT #{limit}")
    List<Long> findExpiredIds(@Param("limit") int limit);
}
