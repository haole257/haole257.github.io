package com.movie.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 管理端手工调整会员积分请求参数
 * changeValue 为带符号增量：正数表示发放，负数表示扣减。
 */
@Data
public class PointAdjustDTO implements Serializable {

    @NotNull(message = "请选择用户")
    private Long userId;

    @NotNull(message = "请填写积分变动值")
    private Integer changeValue;

    @NotBlank(message = "请填写调整原因")
    @Size(max = 200, message = "调整原因不能超过 200 个字符")
    private String remark;
}
