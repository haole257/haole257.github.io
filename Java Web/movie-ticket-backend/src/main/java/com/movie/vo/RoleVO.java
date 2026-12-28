package com.movie.vo;

import com.movie.entity.SysRole;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 角色视图（含用户数与已授权权限数）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class RoleVO extends SysRole implements Serializable {

    private Long userCount = 0L;

    private Long permissionCount = 0L;
}
