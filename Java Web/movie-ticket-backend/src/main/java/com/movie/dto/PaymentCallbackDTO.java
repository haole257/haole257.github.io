package com.movie.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 模拟支付回调参数（校验订单号、金额、支付状态与订单归属）
 */
@Data
public class PaymentCallbackDTO implements Serializable {

    @NotBlank(message = "订单编号不能为空")
    private String orderNo;

    @NotNull(message = "支付金额不能为空")
    @DecimalMin(value = "0.01", message = "支付金额必须大于 0")
    private BigDecimal amount;

    @NotBlank(message = "交易流水号不能为空")
    private String transactionNo;

    /** 支付状态：1-成功，2-失败 */
    @NotNull(message = "支付状态不能为空")
    private Integer payStatus;

    /** 支付渠道：MOCK / ALIPAY_SANDBOX / ALIPAY_MOCK；为空时默认 MOCK */
    private String payMethod;
}
