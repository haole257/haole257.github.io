package com.movie.controller;

import com.movie.common.Result;
import com.movie.dto.ConfigSaveDTO;
import com.movie.dto.RolePermissionsDTO;
import com.movie.entity.SysConfig;
import com.movie.service.SystemOpsService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.PermissionVO;
import com.movie.vo.RoleVO;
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

import java.util.List;
import java.util.Map;

/**
 * 管理员权限与系统配置接口
 */
@Tag(name = "管理员-权限与配置")
@RestController
@RequestMapping("/api/admin/settings")
@RequiredArgsConstructor
public class AdminSystemController {

    private final SystemOpsService systemOpsService;

    @Operation(summary = "角色列表（含用户数与权限数）")
    @GetMapping("/roles")
    public Result<List<RoleVO>> listRoles() {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.listRoles());
    }

    @Operation(summary = "权限列表（含指定角色授权状态）")
    @GetMapping("/permissions")
    public Result<List<PermissionVO>> listPermissions(@RequestParam(required = false) Long roleId) {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.listPermissions(roleId));
    }

    @Operation(summary = "保存角色权限分配")
    @PutMapping("/roles/{roleId}/permissions")
    public Result<Map<String, Object>> setRolePermissions(@PathVariable Long roleId,
                                                          @Valid @RequestBody RolePermissionsDTO dto) {
        SecurityUtils.requireAdmin();
        int count = systemOpsService.setRolePermissions(roleId, dto.getPermissionIds());
        return Result.success(Map.of("count", count));
    }

    @Operation(summary = "切换角色启用状态")
    @PatchMapping("/roles/{roleId}/status")
    public Result<Object> updateRoleStatus(@PathVariable Long roleId, @RequestParam Integer status) {
        SecurityUtils.requireAdmin();
        systemOpsService.updateRoleStatus(roleId, status);
        return Result.success();
    }

    @Operation(summary = "系统配置列表")
    @GetMapping("/configs")
    public Result<List<SysConfig>> listConfigs() {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.listConfigs());
    }

    @Operation(summary = "新增系统配置")
    @PostMapping("/configs")
    public Result<SysConfig> createConfig(@Valid @RequestBody ConfigSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.createConfig(dto));
    }

    @Operation(summary = "修改系统配置值")
    @PutMapping("/configs/{configKey}")
    public Result<SysConfig> updateConfig(@PathVariable String configKey, @Valid @RequestBody ConfigSaveDTO dto) {
        SecurityUtils.requireAdmin();
        return Result.success(systemOpsService.updateConfig(configKey, dto));
    }

    @Operation(summary = "删除系统配置")
    @DeleteMapping("/configs/{id}")
    public Result<Object> deleteConfig(@PathVariable Long id) {
        SecurityUtils.requireAdmin();
        systemOpsService.deleteConfig(id);
        return Result.success();
    }
}
