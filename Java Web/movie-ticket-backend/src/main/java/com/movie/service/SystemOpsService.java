package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.ConfigSaveDTO;
import com.movie.entity.OperationLog;
import com.movie.entity.SysConfig;
import com.movie.vo.PermissionVO;
import com.movie.vo.RoleVO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 系统运维服务：操作日志、统计与导出、权限与配置
 */
public interface SystemOpsService {

    // 操作日志
    PageResult<OperationLog> pageLogs(String keyword, String module, Integer status,
                                      LocalDateTime startTime, LocalDateTime endTime,
                                      Integer pageNum, Integer pageSize);

    Map<String, Object> getLogStats();

    List<String> getLogModules();

    OperationLog getLogDetail(Long id);

    // 统计与导出
    Map<String, Object> getStatistics(String startDate, String endDate);

    String buildExportCsv(String type, String startDate, String endDate);

    // 权限与配置
    List<RoleVO> listRoles();

    List<PermissionVO> listPermissions(Long roleId);

    int setRolePermissions(Long roleId, List<Long> permissionIds);

    void updateRoleStatus(Long roleId, Integer status);

    List<SysConfig> listConfigs();

    SysConfig createConfig(ConfigSaveDTO dto);

    SysConfig updateConfig(String configKey, ConfigSaveDTO dto);

    void deleteConfig(Long id);
}
