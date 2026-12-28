package com.movie.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 管理端优惠券状态变更请求参数
 */
@Data
public class CouponStatusDTO implements Serializable {

    /** 券状态：1-发放中，2-已停发，3-已结束 */
    @NotNull(message = "状态不能为空")
    private Integer status;
}
