package com.movie.controller;

import com.movie.common.Result;
import com.movie.dto.AlipayPayDTO;
import com.movie.entity.PaymentRecord;
import com.movie.service.AlipayService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.AlipayPayVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 支付宝沙箱支付接口（电脑网站支付）
 */
@Tag(name = "支付宝沙箱支付")
@RestController
@RequestMapping("/api/payments/alipay")
@RequiredArgsConstructor
public class AlipayPayController {

    private final AlipayService alipayService;

    @Operation(summary = "发起支付宝沙箱支付", description = "返回沙箱收银台 URL/表单；未配置密钥时返回本地模拟收银台路由")
    @PostMapping("/create")
    public Result<AlipayPayVO> create(@Valid @RequestBody AlipayPayDTO dto) {
        return Result.success(alipayService.createPayment(SecurityUtils.getUserId(), dto));
    }

    @Operation(summary = "支付宝异步通知", description = "RSA2 验签 + app_id/金额/状态校验 + 幂等出票，返回 success 或 fail")
    @PostMapping(value = "/notify", produces = "text/plain;charset=UTF-8")
    public String notify(HttpServletRequest request) {
        Map<String, String> params = new LinkedHashMap<>();
        request.getParameterMap().forEach((key, values) ->
                params.put(key, values != null && values.length > 0 ? values[0] : ""));
        return alipayService.handleNotify(params);
    }

    @Operation(summary = "查询交易状态", description = "alipay.trade.query；支付成功时主动补偿出票，解决本地无公网回调问题")
    @GetMapping("/query/{orderNo}")
    public Result<Map<String, Object>> query(@PathVariable String orderNo) {
        return Result.success(alipayService.queryPayment(SecurityUtils.getUserId(), orderNo));
    }

    @Operation(summary = "本地模拟收银台确认付款", description = "仅本地模拟模式可用，复用幂等出票逻辑")
    @PostMapping("/mock-cashier/pay")
    public Result<PaymentRecord> mockCashierPay(@Valid @RequestBody AlipayPayDTO dto) {
        return Result.success(alipayService.mockCashierPay(SecurityUtils.getUserId(), dto.getOrderNo()));
    }

    @Operation(summary = "查询当前支付模式")
    @GetMapping("/config")
    public Result<Map<String, Object>> config() {
        return Result.success(alipayService.modeInfo());
    }
}
