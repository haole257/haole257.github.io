package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.entity.OperationLog;
import com.movie.service.SystemOpsService;
import com.movie.utils.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 管理员操作日志接口
 */
@Tag(name = "管理员-操作日志")
@RestController
@RequestMapping("/api/admin/logs")
@RequiredArgsConstructor
public class AdminLogController {

    private final SystemOpsService systemOpsService;

    @Operation(summary = "操作日志统计")
    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats() {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.getLogStats());
    }

    @Operation(summary = "操作模块字典")
    @GetMapping("/modules")
    public Result<List<String>> getModules() {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.getLogModules());
    }

    @Operation(summary = "分页查询操作日志")
    @GetMapping
    public Result<PageResult<OperationLog>> pageLogs(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.pageLogs(keyword, module, status, startTime, endTime, pageNum, pageSize));
    }

    @Operation(summary = "操作日志详情")
    @GetMapping("/{id}")
    public Result<OperationLog> getDetail(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.getLogDetail(id));
    }
}
