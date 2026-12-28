package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.ScheduleSaveDTO;
import com.movie.dto.ScheduleStatusDTO;
import com.movie.query.PageQuery;
import com.movie.service.AdminScheduleService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.AdminScheduleVO;
import com.movie.vo.ScheduleOptionsVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 管理员排片场次管理接口
 */
@Tag(name = "管理员-排片管理")
@RestController
@RequestMapping("/api/admin/schedules")
@RequiredArgsConstructor
public class AdminScheduleController {

    private final AdminScheduleService adminScheduleService;

    @Operation(summary = "分页查询排片场次")
    @GetMapping
    public Result<PageResult<AdminScheduleVO>> pageSchedules(
            @Valid PageQuery query,
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) Long cinemaId,
            @RequestParam(required = false) Long hallId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Integer saleStatus) {
        SecurityUtils.requireAdmin();
        return Result.success(adminScheduleService.pageSchedules(
                query, movieId, cinemaId, hallId, dateFrom, dateTo, status, saleStatus));
    }

    @Operation(summary = "获取排片下拉选项（电影/影院/影厅）")
    @GetMapping("/options")
    public Result<ScheduleOptionsVO> getOptions() {
        SecurityUtils.requireAdmin();
        return Result.success(adminScheduleService.getOptions());
    }

    @Operation(summary = "查询场次详情与订单/座位影响评估")
    @GetMapping("/{id}/impact")
    public Result<AdminScheduleVO> getImpact(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        return Result.success(adminScheduleService.getImpact(id));
    }

    @Operation(summary = "查询场次详情")
    @GetMapping("/{id}")
    public Result<AdminScheduleVO> getDetail(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        return Result.success(adminScheduleService.getDetail(id));
    }

    @Operation(summary = "新增排片场次（自动初始化座位矩阵并检测时间冲突）")
    @PostMapping
    public Result<AdminScheduleVO> createSchedule(@Valid @RequestBody ScheduleSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminScheduleService.createSchedule(dto));
    }

    @Operation(summary = "编辑排片场次（核心字段受订单保护）")
    @PutMapping("/{id}")
    public Result<AdminScheduleVO> updateSchedule(@PathVariable Long id, @Valid @RequestBody ScheduleSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminScheduleService.updateSchedule(id, dto));
    }

    @Operation(summary = "停售/恢复售票或取消场次")
    @PatchMapping("/{id}/status")
    public Result<AdminScheduleVO> updateStatus(@PathVariable Long id, @Valid @RequestBody ScheduleStatusDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminScheduleService.updateStatus(id, dto));
    }

    @Operation(summary = "删除无订单无占用座位的场次")
    @DeleteMapping("/{id}")
    public Result<Object> deleteSchedule(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        adminScheduleService.deleteSchedule(id);
        return Result.success();
    }
}
