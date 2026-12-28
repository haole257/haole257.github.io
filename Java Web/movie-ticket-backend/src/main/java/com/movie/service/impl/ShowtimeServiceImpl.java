package com.movie.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.movie.entity.Cinema;
import com.movie.entity.Hall;
import com.movie.entity.Movie;
import com.movie.entity.Schedule;
import com.movie.entity.ScheduleSeat;
import com.movie.enums.ResultCode;
import com.movie.enums.ScheduleStatusEnum;
import com.movie.enums.SeatStatusEnum;
import com.movie.exception.BusinessException;
import com.movie.mapper.CinemaMapper;
import com.movie.mapper.HallMapper;
import com.movie.mapper.MovieMapper;
import com.movie.mapper.OrderItemMapper;
import com.movie.mapper.ScheduleMapper;
import com.movie.mapper.ScheduleSeatMapper;
import com.movie.service.ShowtimeService;
import com.movie.service.SystemConfigService;
import com.movie.vo.ScheduleVO;
import com.movie.vo.SeatMapVO;
import com.movie.vo.SeatVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 影院、排片与选座锁座服务实现
 * 并发控制：Redis 不可用时采用数据库乐观锁（version CAS）+ 唯一约束，防止超卖
 */
@Service
@RequiredArgsConstructor
public class ShowtimeServiceImpl implements ShowtimeService {

    private final CinemaMapper cinemaMapper;
    private final HallMapper hallMapper;
    private final MovieMapper movieMapper;
    private final ScheduleMapper scheduleMapper;
    private final ScheduleSeatMapper scheduleSeatMapper;
    private final OrderItemMapper orderItemMapper;
    private final SystemConfigService systemConfigService;

    @Override
    public List<Cinema> listCinemas() {
        return cinemaMapper.selectList(Wrappers.<Cinema>lambdaQuery()
                .eq(Cinema::getStatus, 1)
                .orderByAsc(Cinema::getId));
    }

    @Override
    public List<ScheduleVO> listSchedules(Long movieId, Long cinemaId, Long hallId,
                                          LocalDate date, Integer status) {
        return scheduleMapper.selectScheduleVOs(movieId, cinemaId, hallId, date, status);
    }

    @Override
    public SeatMapVO getSeatMap(Long scheduleId) {
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "场次不存在");
        }
        // 查询座位图前先释放已超时锁座，保证展示状态实时准确
        releaseExpiredLocks(scheduleId);

        Hall hall = hallMapper.selectById(schedule.getHallId());
        Cinema cinema = cinemaMapper.selectById(schedule.getCinemaId());
        Movie movie = movieMapper.selectById(schedule.getMovieId());

        SeatMapVO vo = new SeatMapVO();
        vo.setScheduleId(scheduleId);
        vo.setHallId(schedule.getHallId());
        vo.setHallName(hall == null ? null : hall.getName());
        vo.setCinemaName(cinema == null ? null : cinema.getName());
        vo.setMovieName(movie == null ? null : movie.getName());
        vo.setRowCount(hall == null ? null : hall.getRowCount());
        vo.setColumnCount(hall == null ? null : hall.getColumnCount());
        vo.setPrice(schedule.getPrice());
        vo.setSeats(scheduleSeatMapper.selectSeatVOs(scheduleId));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void releaseExpiredLocks(Long scheduleId) {
        scheduleSeatMapper.releaseExpiredLocksForSchedule(scheduleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void lockSeats(Long userId, Long scheduleId, List<Long> seatIds) {
        Schedule schedule = getSellableSchedule(scheduleId);
        releaseExpiredLocks(scheduleId);

        List<Long> uniqueSeatIds = normalizeSeatIds(seatIds);
        int maxTickets = systemConfigService.getInt("order.max.tickets", 6);
        if (uniqueSeatIds.size() > maxTickets) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "单笔订单最多购买 " + maxTickets + " 张票");
        }
        checkDuplicateSeats(userId, scheduleId, uniqueSeatIds);

        Map<Long, ScheduleSeat> seatMap = scheduleSeatMapper.selectList(
                        Wrappers.<ScheduleSeat>lambdaQuery()
                                .eq(ScheduleSeat::getScheduleId, scheduleId)
                                .in(ScheduleSeat::getSeatId, uniqueSeatIds))
                .stream().collect(Collectors.toMap(ScheduleSeat::getSeatId, Function.identity()));
        if (seatMap.size() != uniqueSeatIds.size()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "部分座位不属于当前场次");
        }

        LocalDateTime expireTime = LocalDateTime.now()
                .plusMinutes(systemConfigService.getInt("seat.lock.minutes", 10));
        for (Long seatId : uniqueSeatIds) {
            ScheduleSeat row = seatMap.get(seatId);
            int fromStatus = row.getStatus();
            if (fromStatus == SeatStatusEnum.AVAILABLE.getCode()
                    || fromStatus == SeatStatusEnum.REFUNDED.getCode()) {
                // 可选或已退票座位 -> 锁定
            } else if (fromStatus == SeatStatusEnum.LOCKED.getCode()
                    && userId.equals(row.getLockUserId())
                    && row.getLockExpireTime() != null
                    && row.getLockExpireTime().isAfter(LocalDateTime.now())) {
                // 同一用户对自己未过期的锁座续期
            } else {
                throw new BusinessException(ResultCode.SEAT_NOT_AVAILABLE,
                        "座位 " + row.getSeatCode() + " 不可选或已被他人锁定");
            }
            int affected = scheduleSeatMapper.casUpdate(
                    scheduleId, seatId, fromStatus, SeatStatusEnum.LOCKED.getCode(),
                    userId, expireTime, null, row.getVersion());
            if (affected != 1) {
                throw new BusinessException(ResultCode.SEAT_NOT_AVAILABLE,
                        "座位 " + row.getSeatCode() + " 刚刚被其他用户占用，请重新选座");
            }
        }
    }

    @Override
    public Schedule getSellableSchedule(Long scheduleId) {
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "场次不存在");
        }
        // 管理端停售（sale_status=2）同样阻止新锁座/下单；存量数据均为 1，无回归
        if (!Integer.valueOf(ScheduleStatusEnum.SELLING.getCode()).equals(schedule.getStatus())
                || Integer.valueOf(2).equals(schedule.getSaleStatus())
                || !schedule.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.SCHEDULE_NOT_SELLABLE);
        }
        return schedule;
    }

    private List<Long> normalizeSeatIds(List<Long> seatIds) {
        if (seatIds == null || seatIds.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请至少选择一个座位");
        }
        return new LinkedHashSet<>(seatIds).stream().toList();
    }

    private void checkDuplicateSeats(Long userId, Long scheduleId, List<Long> seatIds) {
        Long count = orderItemMapper.countDuplicateSeats(userId, scheduleId, seatIds);
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "同一用户、同一场次不能重复提交相同座位");
        }
    }
}
