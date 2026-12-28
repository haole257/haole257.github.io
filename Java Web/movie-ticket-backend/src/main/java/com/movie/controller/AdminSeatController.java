package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.SeatBatchDTO;
import com.movie.dto.SeatStatusDTO;
import com.movie.query.HallQuery;
import com.movie.service.AdminSeatService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.SeatHallVO;
import com.movie.vo.SeatMatrixVO;
import com.movie.vo.SeatStatsVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理员座位管理接口（A3）
 * 全部方法要求 ADMIN 角色，操作日志由 OperationLogAspect 自动记录。
 */
@Tag(name = "管理员-座位管理")
@RestController
@RequestMapping("/api/admin/seats")
@RequiredArgsConstructor
public class AdminSeatController {

    private final AdminSeatService adminSeatService;

    @Operation(summary = "获取影院、影厅下拉与座位状态/类型字典")
    @GetMapping("/options")
    public Result<Map<String, Object>> getOptions() {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.getOptions());
    }

    @Operation(summary = "分页查询影厅座位概览（含维修座位数与矩阵完整度）")
    @GetMapping("/halls")
    public Result<PageResult<SeatHallVO>> pageSeatHalls(@Valid HallQuery query) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.pageSeatHalls(query));
    }

    @Operation(summary = "查询影厅座位统计与受影响场次数")
    @GetMapping("/halls/{hallId}/summary")
    public Result<SeatStatsVO> getSummary(@PathVariable Long hallId) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.getSummary(hallId));
    }

    @Operation(summary = "查询按排分组的座位矩阵")
    @GetMapping("/halls/{hallId}/matrix")
    public Result<SeatMatrixVO> getMatrix(@PathVariable Long hallId) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.getMatrix(hallId));
    }

    @Operation(summary = "同步影响预览（将触及的场次数与座位数）")
    @GetMapping("/halls/{hallId}/sync-preview")
    public Result<Map<String, Object>> getSyncPreview(@PathVariable Long hallId,
                                                      @RequestParam(required = false) List<Long> seatIds) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.getSyncPreview(hallId, seatIds));
    }

    @Operation(summary = "空矩阵影厅补生成座位矩阵")
    @PostMapping("/halls/{hallId}/matrix/generate")
    public Result<SeatMatrixVO> generateMatrix(@PathVariable Long hallId) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.generateMatrix(hallId));
    }

    @Operation(summary = "零引用影厅重置座位矩阵（物理删除后重建）")
    @PostMapping("/halls/{hallId}/matrix/reset")
    public Result<SeatMatrixVO> resetMatrix(@PathVariable Long hallId) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.resetMatrix(hallId));
    }

    @Operation(summary = "单座模板状态切换（0-可选 / 4-维修不可售）")
    @PatchMapping("/seats/{seatId}/status")
    public Result<Map<String, Object>> patchSeatStatus(@PathVariable Long seatId,
                                                       @Valid @RequestBody SeatStatusDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.patchSeatStatus(seatId, dto));
    }

    @Operation(summary = "批量模板状态切换（按 seatIds / rowNo / typeScope）")
    @PatchMapping("/seats/status")
    public Result<Map<String, Object>> patchSeatsStatusBatch(@Valid @RequestBody SeatBatchDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.patchSeatsStatusBatch(dto));
    }

    @Operation(summary = "单座座位类型修改（0-普通 / 1-情侣 / 2-VIP）")
    @PatchMapping("/seats/{seatId}/type")
    public Result<Map<String, Object>> patchSeatType(@PathVariable Long seatId,
                                                     @RequestParam Integer seatType) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.patchSeatType(seatId, seatType));
    }

    @Operation(summary = "批量座位类型修改（按 seatIds / rowNo / typeScope）")
    @PatchMapping("/seats/type")
    public Result<Map<String, Object>> patchSeatsTypeBatch(@Valid @RequestBody SeatBatchDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminSeatService.patchSeatsTypeBatch(dto));
    }
}
