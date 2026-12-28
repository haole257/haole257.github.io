package com.movie.mapper;

import com.movie.entity.OperationLog;
import com.movie.entity.SysConfig;
import com.movie.entity.SysRole;
import com.movie.vo.PermissionVO;
import com.movie.vo.RoleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 系统运维聚合 Mapper：操作日志、统计报表与权限配置（零 DDL）
 */
@Mapper
public interface SystemOpsMapper {

    // ---------------- 操作日志 ----------------
    List<OperationLog> pageLogs(@Param("keyword") String keyword,
                                @Param("module") String module,
                                @Param("status") Integer status,
                                @Param("startTime") LocalDateTime startTime,
                                @Param("endTime") LocalDateTime endTime,
                                @Param("offset") Integer offset,
                                @Param("size") Integer size);

    Long countLogs(@Param("keyword") String keyword,
                   @Param("module") String module,
                   @Param("status") Integer status,
                   @Param("startTime") LocalDateTime startTime,
                   @Param("endTime") LocalDateTime endTime);

    List<String> selectLogModules();

    Map<String, Object> logStats();

    OperationLog selectLogById(@Param("id") Long id);

    // ---------------- 统计与导出 ----------------
    Map<String, Object> overviewStats(@Param("startDate") String startDate,
                                      @Param("endDate") String endDate);

    List<Map<String, Object>> dailyTrend(@Param("startDate") String startDate,
                                         @Param("endDate") String endDate);

    List<Map<String, Object>> topMovies(@Param("startDate") String startDate,
                                        @Param("endDate") String endDate,
                                        @Param("limit") Integer limit);

    List<Map<String, Object>> topCinemas(@Param("startDate") String startDate,
                                         @Param("endDate") String endDate,
                                         @Param("limit") Integer limit);

    List<Map<String, Object>> exportRows(@Param("type") String type,
                                         @Param("startDate") String startDate,
                                         @Param("endDate") String endDate);

    // ---------------- 角色、权限与配置 ----------------
    List<RoleVO> selectRoles();

    RoleVO selectRoleById(@Param("id") Long id);

    List<PermissionVO> selectPermissions(@Param("roleId") Long roleId);

    int deleteRolePermissions(@Param("roleId") Long roleId);

    int insertRolePermission(@Param("roleId") Long roleId, @Param("permissionId") Long permissionId);

    int updateRoleStatus(@Param("id") Long id, @Param("status") Integer status);

    List<SysConfig> selectConfigs();

    SysConfig selectConfigByKey(@Param("configKey") String configKey);

    int insertConfig(SysConfig config);

    int updateConfig(SysConfig config);

    int deleteConfig(@Param("id") Long id);
}
