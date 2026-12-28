package com.movie.utils;

import com.movie.common.UserContext;
import com.movie.common.UserPrincipal;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;

/**
 * 安全上下文工具：获取当前登录用户并校验管理员角色
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static UserPrincipal getPrincipal() {
        UserPrincipal principal = UserContext.get();
        if (principal == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return principal;
    }

    public static Long getUserId() {
        return getPrincipal().userId();
    }

    public static String getUsername() {
        return getPrincipal().username();
    }

    public static void requireAdmin() {
        if (!getPrincipal().isAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
