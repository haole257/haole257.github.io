package com.movie.security;

import com.movie.config.SecurityProperties;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 登录防爆破：基于「账号 + 客户端 IP」双维度的失败计数与指数退避锁定。
 *
 * <p>单机内存实现，无 Redis 依赖，适合毕业设计/单机部署；重启后计数清零。
 * 达到阈值前正常放行，达到阈值后返回 429 并给出剩余等待秒数；
 * 登录成功立即清空该账号与 IP 的计数。计数值仅存服务端，不回显给调用方。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginGuard {

    private final SecurityProperties properties;
    private final ConcurrentMap<String, Attempt> store = new ConcurrentHashMap<>();

    /** 登录前置校验：任一维度处于锁定期即拒绝，避免无限速枚举口令 */
    public void checkAllowed(String username, String clientIp) {
        SecurityProperties.Login cfg = properties.getLogin();
        if (!cfg.isEnabled()) return;
        long now = System.currentTimeMillis();
        checkKey(accountKey(username), now, cfg);
        checkKey(ipKey(clientIp), now, cfg);
    }

    /** 口令错误时累加失败次数（账号与 IP 两个维度） */
    public void recordFailure(String username, String clientIp) {
        SecurityProperties.Login cfg = properties.getLogin();
        if (!cfg.isEnabled()) return;
        long now = System.currentTimeMillis();
        bump(accountKey(username), now, cfg);
        bump(ipKey(clientIp), now, cfg);
    }

    /** 登录成功后清空计数 */
    public void clear(String username, String clientIp) {
        store.remove(accountKey(username));
        store.remove(ipKey(clientIp));
    }

    private void checkKey(String key, long now, SecurityProperties.Login cfg) {
        Attempt a = store.get(key);
        if (a == null) return;
        if (a.lockedUntil > now) {
            long seconds = Math.max(1, (a.lockedUntil - now + 999) / 1000);
            throw new BusinessException(ResultCode.TOO_MANY_REQUESTS,
                    "登录失败次数过多，请在 " + seconds + " 秒后重试");
        }
        if (a.firstFailureAt > 0 && now - a.firstFailureAt > cfg.getWindowSeconds() * 1000) {
            store.remove(key);
        }
    }

    private void bump(String key, long now, SecurityProperties.Login cfg) {
        store.compute(key, (k, old) -> {
            Attempt a = old == null ? new Attempt() : old;
            long window = cfg.getWindowSeconds() * 1000;
            // 窗口过期、或上一轮锁定已结束，重新开始计数（保留退避等级）
            if (a.firstFailureAt == 0 || now - a.firstFailureAt > window
                    || (a.lockedUntil > 0 && now >= a.lockedUntil && a.failures == 0)) {
                a.firstFailureAt = now;
                a.failures = 0;
                a.lockedUntil = 0;
            }
            a.failures++;
            // IP 维度阈值放宽：避免本机/同一 NAT 下多个用户互相误伤账号锁定
            int threshold = key.startsWith("i:") ? cfg.getMaxAttempts() * 6 : cfg.getMaxAttempts();
            if (a.failures >= threshold) {
                long multiplier = 1L << Math.min(a.lockLevel, 10);
                long lock = Math.min(cfg.getLockSeconds() * multiplier, cfg.getMaxLockSeconds());
                a.lockedUntil = now + lock * 1000;
                a.lockLevel++;
                a.failures = 0;
                log.warn("登录失败次数过多，锁定 {} 秒: key={}", lock, key);
            }
            return a;
        });
    }

    private String accountKey(String username) {
        return "u:" + (username == null ? "" : username.toLowerCase(Locale.ROOT));
    }

    private String ipKey(String clientIp) {
        return "i:" + (clientIp == null || clientIp.isBlank() ? "unknown" : clientIp);
    }

    /** 仅存服务端内存的计数状态 */
    private static class Attempt {
        private int failures;
        private long firstFailureAt;
        private long lockedUntil;
        private int lockLevel;
    }
}
