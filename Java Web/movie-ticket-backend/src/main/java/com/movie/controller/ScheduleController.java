package com.movie.controller;

import com.movie.common.Result;
import com.movie.dto.SeatLockDTO;
import com.movie.service.ShowtimeService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.ScheduleVO;
import com.movie.vo.SeatMapVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 排片场次与选座锁座接口
 */
@Tag(name = "排片与选座")
@RestController
@RequestMapping("/api/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ShowtimeService showtimeService;

    @Operation(summary = "按日期、影院、电影、影厅查询场次")
    @GetMapping
    public Result<List<ScheduleVO>> listSchedules(
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) Long cinemaId,
            @RequestParam(required = false) Long hallId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Integer status) {
        return Result.success(showtimeService.listSchedules(movieId, cinemaId, hallId, date, status));
    }

    @Operation(summary = "查询场次座位矩阵（自动释放超时锁座）")
    @GetMapping("/{id}/seats")
    public Result<SeatMapVO> getSeatMap(@PathVariable Long id) {
        return Result.success(showtimeService.getSeatMap(id));
    }

    @Operation(summary = "临时锁定座位（需登录，默认 10 分钟）")
    @PostMapping("/{id}/seats/lock")
    public Result<Object> lockSeats(@PathVariable Long id, @Valid @RequestBody SeatLockDTO dto) {
        showtimeService.lockSeats(SecurityUtils.getUserId(), id, dto.getSeatIds());
        return Result.success();
    }
}
