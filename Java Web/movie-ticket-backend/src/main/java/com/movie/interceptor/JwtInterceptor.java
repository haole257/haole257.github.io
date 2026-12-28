package com.movie.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.common.Result;
import com.movie.common.UserContext;
import com.movie.common.UserPrincipal;
import com.movie.config.JwtProperties;
import com.movie.enums.ResultCode;
import com.movie.utils.JwtUtils;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.List;

/**
 * JWT 鉴权拦截器：
 * 1. 白名单接口直接放行
 * 2. 其余接口校验 Authorization: Bearer <token>，失效返回 401
 * 3. /api/admin/** 必须拥有 ADMIN 角色，否则返回 403
 * 4. 将登录用户写入 UserContext，请求结束后清理
 */
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    /** 无需登录即可访问的公开接口（不限请求方法） */
    private static final List<String> WHITE_LIST = List.of(
            "/api/auth/login",
            "/api/auth/register",
            // 支付宝服务器异步通知，无登录态，由 RSA2 验签保证可信
            "/api/payments/alipay/notify"
    );

    /** 仅 GET 请求可匿名访问的公开查询接口 */
    private static final List<String> GET_WHITE_LIST = List.of(
            "/api/movies",
            "/api/movies/**",
            "/api/cinemas",
            "/api/cinemas/**",
            "/api/halls/**",
            "/api/schedules",
            "/api/schedules/**",
            "/api/notices/**",
            "/api/banners/**",
            // 已审核评价公开可见（/api/reviews/mine 与写操作仍需登录）
            "/api/reviews"
    );

    private final JwtUtils jwtUtils;
    private final JwtProperties jwtProperties;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }

        // 放行 CORS 预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        if (isWhiteListed(WHITE_LIST, path)
                || ("GET".equalsIgnoreCase(request.getMethod()) && isWhiteListed(GET_WHITE_LIST, path))) {
            return true;
        }

        String token = jwtUtils.resolveToken(request.getHeader(jwtProperties.getHeader()));
        if (token == null || !jwtUtils.isTokenValid(token)) {
            writeError(response, ResultCode.UNAUTHORIZED);
            return false;
        }

        Claims claims = jwtUtils.parseClaims(token);
        UserPrincipal principal = new UserPrincipal(
                jwtUtils.getUserId(claims),
                jwtUtils.getUsername(claims),
                jwtUtils.getRoles(claims)
        );

        if (path.startsWith("/api/admin/") && !principal.isAdmin()) {
            writeError(response, ResultCode.FORBIDDEN);
            return false;
        }

        UserContext.set(principal);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private boolean isWhiteListed(List<String> patterns, String path) {
        return patterns.stream().anyMatch(pattern -> PATH_MATCHER.match(pattern, path));
    }

    private void writeError(HttpServletResponse response, ResultCode resultCode) throws IOException {
        response.setStatus(resultCode.getCode());
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(resultCode)));
    }
}
