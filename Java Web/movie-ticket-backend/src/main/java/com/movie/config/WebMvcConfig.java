package com.movie.config;

import com.movie.interceptor.DocAccessInterceptor;
import com.movie.interceptor.JwtInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：CORS、JWT 拦截器、上传文件静态映射
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;
    private final DocAccessInterceptor docAccessInterceptor;

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 仅拦截 /api/**；登录白名单由 JwtInterceptor 内部判断
        registry.addInterceptor(jwtInterceptor).addPathPatterns("/api/**");
        // 接口文档位于根路径，不在 /api/** 内，单独加访问保护，避免匿名读取全部接口与 DTO 结构
        registry.addInterceptor(docAccessInterceptor)
                .addPathPatterns("/doc.html", "/swagger-ui.html", "/swagger-ui/**",
                        "/v3/api-docs", "/v3/api-docs/**", "/swagger-resources/**", "/webjars/**");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 生产环境推荐由 Nginx 反向代理 /api；此处保留后端 CORS 以便本地联调
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Authorization")
                .allowCredentials(false)
                .maxAge(3600);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/upload/**")
                .addResourceLocations("file:" + uploadDir + "/");
    }
}
