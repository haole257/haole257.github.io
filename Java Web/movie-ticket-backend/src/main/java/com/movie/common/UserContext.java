package com.movie.common;

/**
 * 基于 ThreadLocal 的当前登录用户上下文，请求结束后必须调用 clear() 防止内存泄漏
 */
public final class UserContext {

    private static final ThreadLocal<UserPrincipal> CONTEXT = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(UserPrincipal principal) {
        CONTEXT.set(principal);
    }

    public static UserPrincipal get() {
        return CONTEXT.get();
    }

    public static boolean isLogin() {
        return CONTEXT.get() != null;
    }

    public static void clear() {
        CONTEXT.remove();
    }
}
