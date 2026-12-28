package com.movie.vo;

import com.movie.entity.SysPermission;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 权限视图（含指定角色是否已授权）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PermissionVO extends SysPermission implements Serializable {

    private Boolean granted = false;
}
