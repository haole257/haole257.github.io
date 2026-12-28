package com.movie.common;

import java.util.List;

/**
 * 当前登录用户身份信息（由 JWT 解析后写入 UserContext）
 */
public record UserPrincipal(Long userId, String username, List<String> roles) {

    public boolean isAdmin() {
        return roles != null && roles.contains("ADMIN");
    }
}
