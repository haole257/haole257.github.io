package com.movie.service.impl;

import com.movie.common.PageResult;
import com.movie.dto.ConfigSaveDTO;
import com.movie.entity.OperationLog;
import com.movie.entity.SysConfig;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.SystemOpsMapper;
import com.movie.service.SystemOpsService;
import com.movie.vo.PermissionVO;
import com.movie.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 系统运维服务实现：操作日志、统计导出与权限配置
 */
@Service
@RequiredArgsConstructor
public class SystemOpsServiceImpl implements SystemOpsService {

    /** 数值型系统配置键，防止误填非数字导致下单/锁座异常 */
    private static final Set<String> NUMERIC_CONFIG_KEYS = Set.of(
            "order.max.tickets", "order.lock.minutes", "order.timeout.minutes",
            "order.change.hours.before", "point.per.yuan", "coupon.max.use"
    );

    private final SystemOpsMapper systemOpsMapper;

    @Override
    public PageResult<OperationLog> pageLogs(String keyword, String module, Integer status,
                                             LocalDateTime startTime, LocalDateTime endTime,
                                             Integer pageNum, Integer pageSize) {
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(100, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        String mod = module == null || module.isBlank() ? null : module.trim();
        List<OperationLog> rows = systemOpsMapper.pageLogs(kw, mod, status, startTime, endTime, offset, size);
        long total = nvl(systemOpsMapper.countLogs(kw, mod, status, startTime, endTime));
        return PageResult.of(rows, total, page, size);
    }

    @Override
    public Map<String, Object> getLogStats() {
        Map<String, Object> stats = systemOpsMapper.logStats();
        return stats == null ? new LinkedHashMap<>() : stats;
    }

    @Override
    public List<String> getLogModules() {
        return systemOpsMapper.selectLogModules();
    }

    @Override
    public OperationLog getLogDetail(Long id) {
        OperationLog log = systemOpsMapper.selectLogById(id);
        if (log == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "操作日志不存在");
        }
        return log;
    }

    @Override
    public Map<String, Object> getStatistics(String startDate, String endDate) {
        validateDateRange(startDate, endDate);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("overview", systemOpsMapper.overviewStats(startDate, endDate));
        result.put("dailyTrend", systemOpsMapper.dailyTrend(startDate, endDate));
        result.put("topMovies", systemOpsMapper.topMovies(startDate, endDate, 10));
        result.put("topCinemas", systemOpsMapper.topCinemas(startDate, endDate, 10));
        return result;
    }

    @Override
    public String buildExportCsv(String type, String startDate, String endDate) {
        validateDateRange(startDate, endDate);
        String exportType = type == null ? "orders" : type.toLowerCase();
        if (!Set.of("orders", "movies", "cinemas").contains(exportType)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "导出类型不合法（orders/movies/cinemas）");
        }
        List<Map<String, Object>> rows = systemOpsMapper.exportRows(exportType, startDate, endDate);
        List<String> headers = rows.isEmpty() ? List.of() : new ArrayList<>(rows.get(0).keySet());
        StringBuilder sb = new StringBuilder("\ufeff");
        if (!headers.isEmpty()) {
            sb.append(String.join(",", headers.stream().map(this::escapeCsv).toList())).append("\r\n");
        }
        for (Map<String, Object> row : rows) {
            List<String> cells = new ArrayList<>(headers.size());
            for (String h : headers) {
                cells.add(escapeCsv(row.get(h)));
            }
            sb.append(String.join(",", cells)).append("\r\n");
        }
        return sb.toString();
    }

    @Override
    public List<RoleVO> listRoles() {
        return systemOpsMapper.selectRoles();
    }

    @Override
    public List<PermissionVO> listPermissions(Long roleId) {
        Long target = roleId;
        if (target == null) {
            RoleVO admin = systemOpsMapper.selectRoles().stream()
                    .filter(r -> "ADMIN".equals(r.getCode())).findFirst().orElse(null);
            target = admin == null ? 0L : admin.getId();
        }
        return systemOpsMapper.selectPermissions(target);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int setRolePermissions(Long roleId, List<Long> permissionIds) {
        RoleVO role = requireRole(roleId);
        List<Long> ids = permissionIds == null ? List.of() : permissionIds.stream().distinct().toList();
        if ("ADMIN".equals(role.getCode())) {
            // 保护超级管理员始终拥有数据看板权限，避免误操作锁死后台
            List<PermissionVO> all = systemOpsMapper.selectPermissions(roleId);
            boolean hasDashboard = all.stream()
                    .filter(p -> "statistic:view".equals(p.getCode()) || "dashboard:view".equals(p.getCode()))
                    .anyMatch(p -> ids.contains(p.getId()));
            if (!hasDashboard) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "ADMIN 角色必须保留「数据统计」权限");
            }
        }
        systemOpsMapper.deleteRolePermissions(roleId);
        for (Long pid : ids) {
            systemOpsMapper.insertRolePermission(roleId, pid);
        }
        return ids.size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoleStatus(Long roleId, Integer status) {
        RoleVO role = requireRole(roleId);
        if (!Integer.valueOf(0).equals(status) && !Integer.valueOf(1).equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "角色状态不合法");
        }
        if ("ADMIN".equals(role.getCode()) && Integer.valueOf(0).equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "ADMIN 角色不可禁用");
        }
        systemOpsMapper.updateRoleStatus(roleId, status);
    }

    @Override
    public List<SysConfig> listConfigs() {
        return systemOpsMapper.selectConfigs();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysConfig createConfig(ConfigSaveDTO dto) {
        String key = dto.getConfigKey().trim();
        if (systemOpsMapper.selectConfigByKey(key) != null) {
            throw new BusinessException(ResultCode.CONFLICT, "配置键已存在");
        }
        validateConfigValue(key, dto.getConfigValue());
        SysConfig config = new SysConfig();
        config.setConfigKey(key);
        config.setConfigValue(dto.getConfigValue().trim());
        config.setConfigDesc(dto.getConfigDesc());
        systemOpsMapper.insertConfig(config);
        return systemOpsMapper.selectConfigByKey(key);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysConfig updateConfig(String configKey, ConfigSaveDTO dto) {
        SysConfig existing = systemOpsMapper.selectConfigByKey(configKey);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "配置项不存在");
        }
        if (!existing.getConfigKey().equals(dto.getConfigKey().trim())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "配置键不可修改");
        }
        validateConfigValue(configKey, dto.getConfigValue());
        SysConfig update = new SysConfig();
        update.setId(existing.getId());
        update.setConfigValue(dto.getConfigValue().trim());
        update.setConfigDesc(dto.getConfigDesc());
        int rows = systemOpsMapper.updateConfig(update);
        if (rows <= 0) {
            throw new BusinessException(ResultCode.NOT_FOUND, "配置项不存在");
        }
        return systemOpsMapper.selectConfigByKey(configKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(Long id) {
        List<SysConfig> configs = systemOpsMapper.selectConfigs();
        SysConfig target = configs.stream().filter(c -> id.equals(c.getId())).findFirst().orElse(null);
        if (target == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "配置项不存在");
        }
        systemOpsMapper.deleteConfig(id);
    }

    // ------------------------------------------------------------------ 私有方法

    private void validateConfigValue(String key, String value) {
        if (NUMERIC_CONFIG_KEYS.contains(key)) {
            try {
                int parsed = Integer.parseInt(value.trim());
                if (parsed < 0) throw new NumberFormatException("negative");
            } catch (NumberFormatException e) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "该配置项必须为非负整数");
            }
        }
    }

    private void validateDateRange(String startDate, String endDate) {
        if (startDate != null && endDate != null && startDate.compareTo(endDate) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
    }

    private RoleVO requireRole(Long id) {
        RoleVO role = systemOpsMapper.selectRoleById(id);
        if (role == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "角色不存在");
        }
        return role;
    }

    private String escapeCsv(Object value) {
        if (value == null) return "";
        String s = String.valueOf(value).replace("T", " ");
        return s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")
                ? "\"" + s.replace("\"", "\"\"") + "\""
                : s;
    }

    private long nvl(Long v) {
        return v == null ? 0 : v;
    }
}
