package com.movie.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.common.Result;
import com.movie.config.SecurityProperties;
import com.movie.enums.ResultCode;
import com.movie.utils.JwtUtils;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;

/**
 * 接口文档访问保护：/doc.html、/swagger-ui.html、/v3/api-docs 等路径不再匿名可读。
 *
 * <p>两种放行方式：① 携带 ADMIN 角色的有效 JWT（便于脚本与已登录管理端）；
 * ② HTTP Basic 凭证（security.doc.username/password，生产用 DOC_USER / DOC_PASSWORD 覆盖）。
 * 浏览器直接打开文档页会弹出 Basic 认证框，同源的 Knife4j 资源请求会自动携带凭证，
 * 因此答辩演示仍可正常使用，只是不再对匿名访问暴露全部接口与 DTO 结构。</p>
 */
@Component
@RequiredArgsConstructor
public class DocAccessInterceptor implements HandlerInterceptor {

    private final SecurityProperties properties;
    private final JwtUtils jwtUtils;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        SecurityProperties.Doc doc = properties.getDoc();
        if (!doc.isEnabled() || "OPTIONS".equalsIgnoreCase(request.getMethod())) return true;

        String auth = request.getHeader("Authorization");
        if (allowAdminJwt(auth) || allowBasic(auth, doc)) return true;

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader("WWW-Authenticate", "Basic realm=\"API Docs\", charset=\"UTF-8\"");
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(
                Result.error(ResultCode.UNAUTHORIZED, "接口文档需要授权访问")));
        return false;
    }

    private boolean allowAdminJwt(String auth) {
        if (auth == null || !auth.startsWith("Bearer ")) return false;
        try {
            String token = auth.substring(7).trim();
            if (!jwtUtils.isTokenValid(token)) return false;
            Claims claims = jwtUtils.parseClaims(token);
            List<String> roles = jwtUtils.getRoles(claims);
            return roles != null && roles.contains("ADMIN");
        } catch (Exception e) {
            return false;
        }
    }

    private boolean allowBasic(String auth, SecurityProperties.Doc doc) {
        if (auth == null || !auth.startsWith("Basic ") || doc.getPassword() == null
                || doc.getPassword().isBlank()) return false;
        try {
            String decoded = new String(Base64.getDecoder().decode(auth.substring(6).trim()),
                    StandardCharsets.UTF_8);
            int colon = decoded.indexOf(':');
            if (colon < 0) return false;
            return constantEquals(decoded.substring(0, colon), doc.getUsername())
                    && constantEquals(decoded.substring(colon + 1), doc.getPassword());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private boolean constantEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
