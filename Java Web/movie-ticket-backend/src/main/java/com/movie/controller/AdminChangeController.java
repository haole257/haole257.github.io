package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.service.ChangeService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.ChangeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 管理员改签记录接口
 */
@Tag(name = "管理员-改签记录")
@RestController
@RequestMapping("/api/admin/changes")
@RequiredArgsConstructor
public class AdminChangeController {

    private final ChangeService changeService;

    @Operation(summary = "改签统计（总数、待结算、已结算）")
    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats() {
        SecurityUtils.requireAdmin();
        return Result.success(changeService.getStats());
    }

    @Operation(summary = "分页查询改签记录")
    @GetMapping
    public Result<PageResult<ChangeVO>> pageChanges(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Integer payStatus,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        SecurityUtils.requireAdmin();
        return Result.success(changeService.pageAdminChanges(keyword, userId, payStatus, pageNum, pageSize));
    }

    @Operation(summary = "确认结算改签票价差额")
    @PatchMapping("/{id}/settle")
    public Result<ChangeVO> settleChange(@PathVariable Long id, @RequestParam(defaultValue = "true") Boolean approve) {
        SecurityUtils.requireAdmin();
        return Result.success(changeService.settleChange(id, approve));
    }
}
