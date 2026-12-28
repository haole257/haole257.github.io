package com.movie.controller;

import com.movie.common.Result;
import com.movie.service.SystemOpsService;
import com.movie.utils.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 管理员统计与导出接口
 */
@Tag(name = "管理员-统计与导出")
@RestController
@RequestMapping("/api/admin/statistics")
@RequiredArgsConstructor
public class AdminStatisticsController {

    private final SystemOpsService systemOpsService;

    @Operation(summary = "多维统计（概览、日趋势、热门电影与影院）")
    @GetMapping
    public Result<Map<String, Object>> getStatistics(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.getStatistics(startDate, endDate));
    }

    @Operation(summary = "导出统计报表 CSV（orders/movies/cinemas）")
    @GetMapping("/export")
    public void exportCsv(@RequestParam(defaultValue = "orders") String type,
                          @RequestParam(required = false) String startDate,
                          @RequestParam(required = false) String endDate,
                          HttpServletResponse response) throws IOException {
        SecurityUtils.requireAdmin();
        String csv = systemOpsService.buildExportCsv(type, startDate, endDate);
        String filename = URLEncoder.encode("统计报表_" + type, StandardCharsets.UTF_8);
        response.setContentType(MediaType.parseMediaType("text/csv;charset=UTF-8").toString());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename + ".csv");
        response.getWriter().write(csv);
    }
}
