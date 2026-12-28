package com.movie.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 发起支付宝（沙箱）支付请求参数
 */
@Data
public class AlipayPayDTO implements Serializable {

    @NotBlank(message = "订单编号不能为空")
    private String orderNo;
}
