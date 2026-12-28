package com.movie.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 设置角色权限请求参数
 */
@Data
public class RolePermissionsDTO implements Serializable {

    private List<Long> permissionIds = new ArrayList<>();
}
