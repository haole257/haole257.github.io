package com.movie.enums;

import lombok.Getter;

/**
 * 系统角色编码枚举
 */
@Getter
public enum RoleEnum {

    ADMIN("ADMIN", "系统管理员"),
    USER("USER", "普通用户");

    private final String code;
    private final String desc;

    RoleEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
