package com.movie.service;

import com.movie.entity.Cinema;
import com.movie.entity.Schedule;
import com.movie.vo.ScheduleVO;
import com.movie.vo.SeatMapVO;

import java.time.LocalDate;
import java.util.List;

/**
 * 影院、排片与选座锁座服务
 */
public interface ShowtimeService {

    List<Cinema> listCinemas();

    List<ScheduleVO> listSchedules(Long movieId, Long cinemaId, Long hallId, LocalDate date, Integer status);

    SeatMapVO getSeatMap(Long scheduleId);

    void releaseExpiredLocks(Long scheduleId);

    void lockSeats(Long userId, Long scheduleId, List<Long> seatIds);

    Schedule getSellableSchedule(Long scheduleId);
}
