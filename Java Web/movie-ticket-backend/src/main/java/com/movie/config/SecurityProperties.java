package com.movie.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 安全加固配置：登录防爆破与接口文档访问保护。
 * 全部支持环境变量覆盖，本地开发与答辩演示保留可用入口，生产可一键收紧。
 */
@Data
@Component
@ConfigurationProperties(prefix = "security")
public class SecurityProperties {

    /** 登录防爆破 */
    private Login login = new Login();

    /** 接口文档访问保护 */
    private Doc doc = new Doc();

    @Data
    public static class Login {
        /** 是否启用失败次数限制；关闭后回到无限速模式（仅限受信任的内网环境） */
        private boolean enabled = true;
        /** 窗口内允许的最大失败次数，达到后触发锁定 */
        private int maxAttempts = 5;
        /** 首次锁定时长（秒），后续按 2 的幂指数退避 */
        private long lockSeconds = 60;
        /** 锁定时长上限（秒） */
        private long maxLockSeconds = 900;
        /** 失败计数窗口（秒），窗口内无新增失败则自动清零 */
        private long windowSeconds = 300;
    }

    @Data
    public static class Doc {
        /** 是否对文档站点鉴权；false 时完全关闭保护（不推荐） */
        private boolean enabled = true;
        /** HTTP Basic 用户名，生产通过 DOC_USER 覆盖 */
        private String username = "docadmin";
        /** HTTP Basic 口令，生产通过 DOC_PASSWORD 覆盖 */
        private String password = "movie2026";
    }
}
