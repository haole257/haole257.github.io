package com.movie.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 模拟支付请求参数
 */
@Data
public class MockPayDTO implements Serializable {

    @NotBlank(message = "订单编号不能为空")
    private String orderNo;

    /** 仅用于测试支付失败与异常日志场景 */
    private Boolean simulateFail = false;
}
