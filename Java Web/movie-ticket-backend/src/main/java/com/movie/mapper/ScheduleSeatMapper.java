package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.ScheduleSeat;
import com.movie.vo.SeatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 场次座位状态表 Mapper（乐观锁防超卖）
 */
@Mapper
public interface ScheduleSeatMapper extends BaseMapper<ScheduleSeat> {

    /**
     * 查询指定场次的座位矩阵明细（关联 seat 取排号、列号、座位类型）
     */
    List<SeatVO> selectSeatVOs(@Param("scheduleId") Long scheduleId);

    /**
     * 释放所有已超时的临时锁座（order_id IS NULL）
     */
    int releaseExpiredLocks();

    /**
     * 释放指定场次已超时的临时锁座
     */
    int releaseExpiredLocksForSchedule(@Param("scheduleId") Long scheduleId);

    /**
     * 订单取消/超时后释放其占用的锁定座位
     */
    int releaseOrderLocks(@Param("orderId") Long orderId);

    /**
     * 支付成功后将订单占用的锁定座位标记为已售出
     */
    int markSoldByOrder(@Param("orderId") Long orderId, @Param("userId") Long userId);

    /**
     * 退票审核通过后将座位标记为已退票（重新开放销售）
     */
    int markRefundedByOrder(@Param("orderId") Long orderId);

    /**
     * 基于 version 的乐观锁 CAS 更新，返回受影响行数（0 表示并发冲突）
     */
    int casUpdate(@Param("scheduleId") Long scheduleId,
                  @Param("seatId") Long seatId,
                  @Param("fromStatus") Integer fromStatus,
                  @Param("toStatus") Integer toStatus,
                  @Param("userId") Long userId,
                  @Param("expireTime") LocalDateTime expireTime,
                  @Param("orderId") Long orderId,
                  @Param("version") Integer version);

    /**
     * 按影厅座位表初始化指定场次的座位矩阵（与 sp_init_schedule_seats 口径一致）
     */
    int initSeatsForSchedule(@Param("scheduleId") Long scheduleId, @Param("hallId") Long hallId);

    /**
     * 物理删除指定场次的座位状态行（仅在无订单、无占用座位时调用，避免唯一键阻碍重建）
     */
    int deleteByScheduleId(@Param("scheduleId") Long scheduleId);
}
