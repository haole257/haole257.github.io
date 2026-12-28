package com.movie.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 系统配置保存请求参数
 */
@Data
public class ConfigSaveDTO implements Serializable {

    @NotBlank(message = "请填写配置键")
    @Size(max = 64, message = "配置键不能超过 64 个字符")
    private String configKey;

    @NotBlank(message = "请填写配置值")
    @Size(max = 255, message = "配置值不能超过 255 个字符")
    private String configValue;

    @Size(max = 255, message = "配置说明不能超过 255 个字符")
    private String configDesc;
}
