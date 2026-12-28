package com.movie.mapper;

import com.movie.entity.ScheduleChange;
import com.movie.vo.ChangeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 改签流程与记录 Mapper（V2 schedule_change 表，零 DDL）
 */
@Mapper
public interface ChangeMapper {

    List<ChangeVO> pageChanges(@Param("keyword") String keyword,
                               @Param("userId") Long userId,
                               @Param("payStatus") Integer payStatus,
                               @Param("offset") Integer offset,
                               @Param("size") Integer size);

    Long countChanges(@Param("keyword") String keyword,
                      @Param("userId") Long userId,
                      @Param("payStatus") Integer payStatus);

    ChangeVO selectChangeById(@Param("id") Long id);

    int insertChange(ScheduleChange change);

    /** 释放原场次中该订单占用的座位 */
    int releaseSeats(@Param("orderId") Long orderId, @Param("scheduleId") Long scheduleId);

    /** CAS 占用新场次座位（仅更新 status=0 的空闲座位） */
    int occupySeat(@Param("id") Long id, @Param("orderId") Long orderId, @Param("scheduleId") Long scheduleId);

    /** 查询新场次可选座位（按排、列升序），返回 scheduleSeatId / seatId / seatCode */
    List<Map<String, Object>> selectAvailableSeats(@Param("scheduleId") Long scheduleId,
                                                   @Param("seatIds") List<Long> seatIds,
                                                   @Param("limit") Integer limit);

    /** 查询可改签场次（同电影、售票中、未开场、余座充足） */
    List<Map<String, Object>> selectChangeableSchedules(@Param("movieId") Long movieId,
                                                        @Param("oldScheduleId") Long oldScheduleId,
                                                        @Param("seatCount") Integer seatCount);

    int updateOrderSchedule(@Param("orderId") Long orderId,
                            @Param("newScheduleId") Long newScheduleId,
                            @Param("totalAmount") java.math.BigDecimal totalAmount);

    int updateOrderItem(@Param("id") Long id,
                        @Param("scheduleId") Long scheduleId,
                        @Param("seatId") Long seatId,
                        @Param("seatCode") String seatCode);

    int updateTicket(@Param("orderItemId") Long orderItemId,
                     @Param("scheduleId") Long scheduleId,
                     @Param("seatId") Long seatId,
                     @Param("seatCode") String seatCode);

    int settleOrderAmount(@Param("orderId") Long orderId,
                          @Param("payDelta") java.math.BigDecimal payDelta,
                          @Param("refundDelta") java.math.BigDecimal refundDelta);

    int updateChangePayStatus(@Param("id") Long id,
                              @Param("payStatus") Integer payStatus,
                              @Param("operatorId") Long operatorId,
                              @Param("remark") String remark);
}
