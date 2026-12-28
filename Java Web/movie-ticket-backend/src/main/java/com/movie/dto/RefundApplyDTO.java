package com.movie.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 申请退票请求参数
 */
@Data
public class RefundApplyDTO implements Serializable {

    @NotBlank(message = "订单编号不能为空")
    private String orderNo;

    @Size(max = 500, message = "退票原因不能超过 500 个字符")
    private String reason;
}
