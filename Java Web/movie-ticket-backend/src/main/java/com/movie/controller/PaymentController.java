package com.movie.controller;

import com.movie.common.Result;
import com.movie.dto.MockPayDTO;
import com.movie.dto.PaymentCallbackDTO;
import com.movie.entity.PaymentRecord;
import com.movie.service.PaymentService;
import com.movie.utils.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模拟支付与回调接口（幂等）
 */
@Tag(name = "模拟支付")
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @Operation(summary = "模拟支付", description = "不接入真实微信/支付宝；重复调用幂等返回，可设置 simulateFail 测试失败日志")
    @PostMapping("/mock")
    public Result<PaymentRecord> mockPay(@Valid @RequestBody MockPayDTO dto) {
        return Result.success(paymentService.mockPay(SecurityUtils.getUserId(), dto));
    }

    @Operation(summary = "模拟支付回调", description = "校验订单号、金额、支付状态与订单归属，失败/重复回调均记录日志")
    @PostMapping("/callback")
    public Result<PaymentRecord> callback(@Valid @RequestBody PaymentCallbackDTO dto) {
        return Result.success(paymentService.handleCallback(SecurityUtils.getUserId(), dto));
    }
}
