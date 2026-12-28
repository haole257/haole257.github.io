package com.movie.controller;

import com.movie.common.PageResult;
import com.movie.common.Result;
import com.movie.dto.CinemaSaveDTO;
import com.movie.dto.HallSaveDTO;
import com.movie.query.CinemaQuery;
import com.movie.query.HallQuery;
import com.movie.service.AdminCinemaService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.AdminCinemaVO;
import com.movie.vo.AdminHallVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

import java.util.Map;

/**
 * 管理员影院与影厅管理接口
 * /halls 为子资源，精确路径优先于 /{id}，不会被变量路径误匹配。
 */
@Tag(name = "管理员-影院影厅管理")
@RestController
@RequestMapping("/api/admin/cinemas")
@RequiredArgsConstructor
public class AdminCinemaController {

    private final AdminCinemaService adminCinemaService;

    // ---------------- 影厅子资源（放在变量路径之前定义，避免歧义） ----------------

    @Operation(summary = "分页查询影厅（含影院名、座位数与结构锁定标记）")
    @GetMapping("/halls")
    public Result<PageResult<AdminHallVO>> pageHalls(@Valid HallQuery query) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.pageHalls(query));
    }

    @Operation(summary = "查询影厅详情（含座位矩阵只读预览）")
    @GetMapping("/halls/{id}")
    public Result<AdminHallVO> getHallDetail(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.getHallDetail(id));
    }

    @Operation(summary = "新增影厅并同事务生成座位矩阵")
    @PostMapping("/halls")
    public Result<AdminHallVO> createHall(@Valid @RequestBody HallSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.createHall(dto));
    }

    @Operation(summary = "编辑影厅（结构字段受锁定保护）")
    @PutMapping("/halls/{id}")
    public Result<AdminHallVO> updateHall(@PathVariable Long id, @Valid @RequestBody HallSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.updateHall(id, dto));
    }

    @Operation(summary = "切换影厅启用状态（0-停用，1-启用）")
    @PatchMapping("/halls/{id}/status")
    public Result<AdminHallVO> updateHallStatus(@PathVariable Long id, @RequestParam Integer status) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.updateHallStatus(id, status));
    }

    @Operation(summary = "删除零引用影厅（物理删除并清理从属座位）")
    @DeleteMapping("/halls/{id}")
    public Result<Object> deleteHall(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        adminCinemaService.deleteHall(id);
        return Result.success();
    }

    // ---------------- 影院资源 ----------------

    @Operation(summary = "分页查询影院（含影厅数与删除评估）")
    @GetMapping
    public Result<PageResult<AdminCinemaVO>> pageCinemas(@Valid CinemaQuery query) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.pageCinemas(query));
    }

    @Operation(summary = "获取影院下拉与影厅类型字典")
    @GetMapping("/options")
    public Result<Map<String, Object>> getOptions() {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.getOptions());
    }

    @Operation(summary = "查询影院详情与删除影响评估")
    @GetMapping("/{id}")
    public Result<AdminCinemaVO> getCinemaDetail(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.getCinemaDetail(id));
    }

    @Operation(summary = "新增影院")
    @PostMapping
    public Result<AdminCinemaVO> createCinema(@Valid @RequestBody CinemaSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.createCinema(dto));
    }

    @Operation(summary = "编辑影院")
    @PutMapping("/{id}")
    public Result<AdminCinemaVO> updateCinema(@PathVariable Long id, @Valid @RequestBody CinemaSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.updateCinema(id, dto));
    }

    @Operation(summary = "切换影院营业状态（0-停业，1-营业）")
    @PatchMapping("/{id}/status")
    public Result<AdminCinemaVO> updateCinemaStatus(@PathVariable Long id, @RequestParam Integer status) {
        SecurityUtils.requireAdmin();
        return Result.success(adminCinemaService.updateCinemaStatus(id, status));
    }

    @Operation(summary = "删除无影厅与排片关联的影院（逻辑删除）")
    @DeleteMapping("/{id}")
    public Result<Object> deleteCinema(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        adminCinemaService.deleteCinema(id);
        return Result.success();
    }
}
