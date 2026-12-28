package com.movie.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.Schedule;
import com.movie.vo.AdminScheduleVO;
import com.movie.vo.ScheduleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 排片场次表 Mapper
 */
@Mapper
public interface ScheduleMapper extends BaseMapper<Schedule> {

    /**
     * 统计同一影厅在 [startTime, endTime) 区间内与待排场次重叠的有效场次数
     */
    Long countOverlap(@Param("hallId") Long hallId,
                      @Param("startTime") LocalDateTime startTime,
                      @Param("endTime") LocalDateTime endTime,
                      @Param("excludeId") Long excludeId);

    /**
     * 按日期、影院、电影、影厅查询场次并附带影片/影厅信息与余票数
     */
    List<ScheduleVO> selectScheduleVOs(@Param("movieId") Long movieId,
                                       @Param("cinemaId") Long cinemaId,
                                       @Param("hallId") Long hallId,
                                       @Param("date") LocalDate date,
                                       @Param("status") Integer status);

    /**
     * 已结束场次自动置为 3
     */
    int finishEndedSchedules();

    /**
     * 已到开场时间但未结束的场次置为 2
     */
    int markStartedSchedules();

    /**
     * 管理端分页查询场次（含影片/影院/影厅名称、余票、订单数、占用座位数）
     */
    List<AdminScheduleVO> pageAdminSchedules(IPage<AdminScheduleVO> page,
                                             @Param("movieId") Long movieId,
                                             @Param("cinemaId") Long cinemaId,
                                             @Param("hallId") Long hallId,
                                             @Param("dateFrom") LocalDate dateFrom,
                                             @Param("dateTo") LocalDate dateTo,
                                             @Param("status") Integer status,
                                             @Param("saleStatus") Integer saleStatus);

    /**
     * 管理端按 ID 查询单个场次详情（含订单数与占用座位统计）
     */
    AdminScheduleVO selectAdminScheduleById(@Param("scheduleId") Long scheduleId);

    /**
     * 统计引用该场次的未取消订单数
     */
    Long countRelevantOrders(@Param("scheduleId") Long scheduleId);

    /**
     * 统计该场次已锁定/已售出/已退票的座位数
     */
    Long countOccupiedSeats(@Param("scheduleId") Long scheduleId);
}
