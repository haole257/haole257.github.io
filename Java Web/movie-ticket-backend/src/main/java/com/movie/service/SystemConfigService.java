package com.movie.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.movie.entity.SysConfig;
import com.movie.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 系统配置读取服务（锁座时长、退票规则、限购数量等）
 */
@Service
@RequiredArgsConstructor
public class SystemConfigService {

    private final SysConfigMapper sysConfigMapper;

    public int getInt(String key, int defaultValue) {
        SysConfig config = sysConfigMapper.selectOne(Wrappers.<SysConfig>lambdaQuery()
                .eq(SysConfig::getConfigKey, key)
                .last("LIMIT 1"));
        if (config == null || config.getConfigValue() == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(config.getConfigValue().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
