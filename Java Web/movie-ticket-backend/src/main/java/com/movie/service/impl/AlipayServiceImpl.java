package com.movie.service.impl;

import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradePrecreateRequest;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.response.AlipayTradePagePayResponse;
import com.alipay.api.response.AlipayTradePrecreateResponse;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.movie.config.AlipayProperties;
import com.movie.dto.AlipayPayDTO;
import com.movie.dto.PaymentCallbackDTO;
import com.movie.entity.Movie;
import com.movie.entity.Orders;
import com.movie.entity.PaymentRecord;
import com.movie.entity.Schedule;
import com.movie.enums.OrderStatusEnum;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.MovieMapper;
import com.movie.mapper.OrdersMapper;
import com.movie.mapper.PaymentRecordMapper;
import com.movie.mapper.ScheduleMapper;
import com.movie.service.AlipayService;
import com.movie.service.PaymentService;
import com.movie.utils.BusinessNoGenerator;
import com.movie.vo.AlipayPayVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 支付宝沙箱（当面付扫码 / 电脑网站支付）实现
 *
 * <p>关键链路：alipay.trade.precreate 生成二维码 → 站内弹窗展示并由 alipay.trade.query 轮询 →
 * 支付宝异步通知 rsaCheckV1 验签 → 校验 app_id / out_trade_no / total_amount / trade_status →
 * 复用 PaymentService 幂等出票；本地无公网回调时主动查询同样会补偿出票。</p>
 *
 * <p>pay-mode=PAGE_PAY 时降级为原 alipay.trade.page.pay 跳转收银台链路；
 * 未配置密钥时降级为本地模拟二维码，由 mock-cashier/pay 幂等出票。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlipayServiceImpl implements AlipayService {

    private static final String MODE_SANDBOX = "ALIPAY_SANDBOX";
    private static final String MODE_LOCAL_MOCK = "LOCAL_MOCK";
    private static final String MODE_ALREADY_PAID = "ALREADY_PAID";
    private static final String QR_ALIPAY = "ALIPAY_QR";
    private static final String QR_LOCAL = "LOCAL_QR";

    private final AlipayProperties properties;
    private final OrdersMapper ordersMapper;
    private final PaymentRecordMapper paymentRecordMapper;
    private final ScheduleMapper scheduleMapper;
    private final MovieMapper movieMapper;
    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    @Override
    public AlipayPayVO createPayment(Long userId, AlipayPayDTO dto) {
        Orders order = requireOwnedOrder(userId, dto.getOrderNo());
        AlipayPayVO vo = new AlipayPayVO();
        vo.setOrderNo(order.getOrderNo());
        vo.setAmount(order.getPayAmount());
        vo.setSubject(buildSubject(order));
        vo.setGatewayUrl(properties.getGatewayUrl());
        vo.setNotifyUrl(properties.getNotifyUrl());

        // 幂等：已成功支付直接返回，不再生成收银台
        if (findSuccessPayment(order.getOrderNo()) != null) {
            vo.setMode(MODE_ALREADY_PAID);
            vo.setTips("订单已完成支付，无需重复发起");
            return vo;
        }
        if (!Integer.valueOf(OrderStatusEnum.PENDING_PAY.getCode()).equals(order.getOrderStatus())) {
            throw new BusinessException(ResultCode.PAYMENT_ALREADY_DONE, "订单状态不允许支付");
        }

        if (!properties.isRealSandbox()) {
            // 本地模拟：同样走站内扫码弹窗，二维码内容为约定格式，点击「我已完成支付」触发幂等出票
            vo.setMode(MODE_LOCAL_MOCK);
            vo.setQrMode(QR_LOCAL);
            vo.setQrCode("MOVIETICKET|PAY|" + order.getOrderNo() + "|"
                    + order.getPayAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
            vo.setCashierUrl("/alipay/cashier?orderNo=" + order.getOrderNo()
                    + "&amount=" + order.getPayAmount().toPlainString()
                    + "&subject=" + URLEncoder.encode(vo.getSubject(), StandardCharsets.UTF_8));
            vo.setTips("未配置沙箱 APPID/密钥，已启用本地模拟扫码支付；配置 alipay.enabled=true 及三项密钥后切换真实沙箱");
            log.info("本地模拟扫码支付发起: orderNo={}, amount={}", order.getOrderNo(), order.getPayAmount());
            return vo;
        }

        return properties.isQrPrecreate() ? qrPrecreate(order, vo) : pagePay(order, vo);
    }

    /** 当面付扫码：alipay.trade.precreate 生成二维码，供站内弹窗渲染 */
    private AlipayPayVO qrPrecreate(Orders order, AlipayPayVO vo) {
        try {
            AlipayTradePrecreateRequest request = new AlipayTradePrecreateRequest();
            request.setNotifyUrl(properties.getNotifyUrl());
            Map<String, Object> biz = new LinkedHashMap<>();
            biz.put("out_trade_no", order.getOrderNo());
            biz.put("total_amount", order.getPayAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
            biz.put("subject", vo.getSubject());
            biz.put("timeout_express", "10m");
            request.setBizContent(objectMapper.writeValueAsString(biz));

            AlipayTradePrecreateResponse response = client().execute(request);
            if (!response.isSuccess() || response.getQrCode() == null || response.getQrCode().isBlank()) {
                log.error("支付宝沙箱扫码下单失败: code={}, msg={}, subCode={}, subMsg={}",
                        response.getCode(), response.getMsg(), response.getSubCode(), response.getSubMsg());
                throw new BusinessException(ResultCode.BUSINESS_ERROR,
                        "支付宝沙箱扫码下单失败：" + readableGatewayError(response.getSubCode(), response.getSubMsg()));
            }
            vo.setQrCode(response.getQrCode());
            vo.setQrMode(QR_ALIPAY);
            vo.setMode(MODE_SANDBOX);
            vo.setBuyerAccount(properties.getBuyerAccount());
            vo.setBuyerPasswordTip(properties.getBuyerPasswordTip());
            vo.setTips("已生成支付宝沙箱当面付二维码，请使用沙箱买家 App 扫码付款");
            log.info("支付宝沙箱扫码下单成功: orderNo={}, amount={}, subject={}",
                    order.getOrderNo(), order.getPayAmount(), vo.getSubject());
            return vo;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("支付宝沙箱扫码下单异常: orderNo={}", order.getOrderNo(), e);
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付宝沙箱扫码下单异常：" + e.getMessage());
        }
    }

    /** 兼容降级：pay-mode=PAGE_PAY 时沿用 alipay.trade.page.pay 跳转收银台链路 */
    private AlipayPayVO pagePay(Orders order, AlipayPayVO vo) {
        try {
            AlipayTradePagePayRequest request = new AlipayTradePagePayRequest();
            request.setNotifyUrl(properties.getNotifyUrl());
            // 支付完成后跳回订单详情页，前端据此主动查询补偿
            request.setReturnUrl(joinPath(properties.getReturnUrl(), order.getOrderNo()) + "?from=alipay");
            Map<String, Object> biz = new LinkedHashMap<>();
            biz.put("out_trade_no", order.getOrderNo());
            biz.put("total_amount", order.getPayAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
            biz.put("subject", vo.getSubject());
            biz.put("product_code", "FAST_INSTANT_TRADE_PAY");
            biz.put("timeout_express", "10m");
            request.setBizContent(objectMapper.writeValueAsString(biz));

            AlipayClient client = client();
            AlipayTradePagePayResponse pageResponse = client.pageExecute(request);
            if (!pageResponse.isSuccess()) {
                log.error("支付宝沙箱下单失败: code={}, msg={}, subCode={}, subMsg={}",
                        pageResponse.getCode(), pageResponse.getMsg(),
                        pageResponse.getSubCode(), pageResponse.getSubMsg());
                throw new BusinessException(ResultCode.BUSINESS_ERROR,
                        "支付宝沙箱下单失败：" + readableGatewayError(pageResponse.getSubCode(), pageResponse.getSubMsg()));
            }
            vo.setPayForm(pageResponse.getBody());
            try {
                AlipayTradePagePayResponse sdkResponse = client.sdkExecute(request);
                vo.setPayUrl(properties.getGatewayUrl() + "?" + sdkResponse.getBody());
            } catch (Exception e) {
                log.warn("sdkExecute 生成跳转 URL 失败，将使用自动提交表单: {}", e.getMessage());
            }
            vo.setQrMode("PAGE_PAY");
            vo.setMode(MODE_SANDBOX);
            vo.setTips("已生成支付宝沙箱收银台，请使用沙箱买家账号完成付款");
            log.info("支付宝沙箱下单成功(page.pay): orderNo={}, amount={}, subject={}",
                    order.getOrderNo(), order.getPayAmount(), vo.getSubject());
            return vo;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("支付宝沙箱下单异常: orderNo={}", order.getOrderNo(), e);
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付宝沙箱下单异常：" + e.getMessage());
        }
    }

    @Override
    public String handleNotify(Map<String, String> params) {
        if (!properties.isRealSandbox()) {
            log.warn("本地模拟收银台模式收到外部支付宝通知，已忽略");
            return "fail";
        }
        try {
            // 1) RSA2 验签
            boolean verified = AlipaySignature.rsaCheckV1(params, properties.getAlipayPublicKey(),
                    properties.getCharset(), properties.getSignType());
            if (!verified) {
                log.error("支付宝异步通知验签失败: out_trade_no={}", params.get("out_trade_no"));
                return "fail";
            }
            // 2) app_id 校验
            if (!properties.getAppId().equals(params.get("app_id"))) {
                log.error("支付宝通知 app_id 不匹配: expect={}, actual={}",
                        properties.getAppId(), params.get("app_id"));
                return "fail";
            }
            String tradeStatus = params.get("trade_status");
            String orderNo = params.get("out_trade_no");
            log.info("收到支付宝异步通知: out_trade_no={}, trade_status={}, trade_no={}",
                    orderNo, tradeStatus, params.get("trade_no"));
            // 3) 交易状态校验：非成功状态仅确认接收，不触发出票
            if (!"TRADE_SUCCESS".equals(tradeStatus) && !"TRADE_FINISHED".equals(tradeStatus)) {
                log.info("非支付成功状态通知，仅记录: {}", tradeStatus);
                return "success";
            }
            // 4) 订单与金额校验
            Orders order = findOrder(orderNo);
            if (order == null) {
                log.error("支付宝通知订单不存在: {}", orderNo);
                return "fail";
            }
            BigDecimal amount = new BigDecimal(params.get("total_amount"));
            if (order.getPayAmount().compareTo(amount) != 0) {
                log.error("支付宝通知金额不一致: orderNo={}, expect={}, actual={}",
                        orderNo, order.getPayAmount(), amount);
                return "fail";
            }
            // 5) 复用幂等出票逻辑（重复通知不会重复出票）
            paymentService.handleCallback(order.getUserId(), successCallback(order, params.get("trade_no"), amount));
            log.info("支付宝异步通知处理成功: orderNo={}", orderNo);
            return "success";
        } catch (Exception e) {
            log.error("支付宝异步通知处理异常", e);
            return "fail";
        }
    }

    @Override
    public Map<String, Object> queryPayment(Long userId, String orderNo) {
        Orders order = requireOwnedOrder(userId, orderNo);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderNo", orderNo);
        result.put("orderStatus", order.getOrderStatus());
        result.put("payStatus", order.getPayStatus());
        result.put("mode", properties.isRealSandbox() ? MODE_SANDBOX : MODE_LOCAL_MOCK);

        if (!properties.isRealSandbox()) {
            String tradeStatus = Integer.valueOf(1).equals(order.getPayStatus())
                    ? "TRADE_SUCCESS" : "WAIT_BUYER_PAY";
            result.put("tradeStatus", tradeStatus);
            result.put("statusText", tradeStatusText(tradeStatus));
            result.put("gatewayError", false);
            result.put("compensated", false);
            return result;
        }
        try {
            AlipayTradeQueryRequest request = new AlipayTradeQueryRequest();
            Map<String, Object> biz = new LinkedHashMap<>();
            biz.put("out_trade_no", orderNo);
            request.setBizContent(objectMapper.writeValueAsString(biz));
            AlipayTradeQueryResponse response = client().execute(request);
            result.put("tradeStatus", response.getTradeStatus());
            result.put("tradeNo", response.getTradeNo());
            result.put("code", response.getCode());
            result.put("subCode", response.getSubCode());
            result.put("subMsg", response.getSubMsg());
            result.put("compensated", false);
            // 网关返回非成功（如交易不存在、沙箱系统异常）：给出可读状态，不触发补偿
            if (!response.isSuccess()) {
                result.put("gatewayError", true);
                result.put("statusText", gatewayErrorText(response.getSubCode(), response.getSubMsg()));
                log.warn("支付宝交易查询未成功: orderNo={}, code={}, subCode={}, subMsg={}",
                        orderNo, response.getCode(), response.getSubCode(), response.getSubMsg());
                return result;
            }
            result.put("gatewayError", false);
            result.put("statusText", tradeStatusText(response.getTradeStatus()));
            // 主动补偿：异步通知未到达（本地无公网地址）时，查询到成功即幂等出票
            if ("TRADE_SUCCESS".equals(response.getTradeStatus())
                    || "TRADE_FINISHED".equals(response.getTradeStatus())) {
                paymentService.handleCallback(userId,
                        successCallback(order, response.getTradeNo(), order.getPayAmount()));
                result.put("compensated", true);
            }
        } catch (Exception e) {
            log.error("支付宝交易查询异常: orderNo={}", orderNo, e);
            result.put("error", e.getMessage());
            result.put("gatewayError", true);
            result.put("statusText", "支付宝网关调用异常：" + e.getMessage());
        }
        return result;
    }

    /** 支付宝 trade_status → 中文可读状态，供前端直接展示支付返回状态 */
    private String tradeStatusText(String tradeStatus) {
        if (tradeStatus == null || tradeStatus.isBlank()) {
            return "暂无交易状态";
        }
        return switch (tradeStatus) {
            case "WAIT_BUYER_PAY" -> "等待买家付款";
            case "TRADE_CLOSED" -> "交易已关闭（未付款超时或已全额退款）";
            case "TRADE_SUCCESS" -> "支付成功";
            case "TRADE_FINISHED" -> "交易结束（不可退款）";
            default -> tradeStatus;
        };
    }

    /** 网关错误明细（不带前缀），供下单失败提示复用 */
    private String readableGatewayError(String subCode, String subMsg) {
        String detail = subMsg == null || subMsg.isBlank()
                ? (subCode == null || subCode.isBlank() ? "未知错误" : subCode) : subMsg;
        return "INVALID_PARAMETER".equals(subCode) ? "请求参数或签名配置有误：" + detail : detail;
    }

    /** 网关错误码 → 可读提示，便于排查沙箱返回状态 */
    private String gatewayErrorText(String subCode, String subMsg) {
        if (subCode != null && subCode.contains("TRADE_NOT_EXIST")) {
            return "支付宝侧尚无此交易（未发起支付或交易已删除）";
        }
        if (subCode != null && subCode.contains("INVALID_PARAMETER")) {
            return "请求参数或签名配置有误：" + (subMsg == null || subMsg.isBlank() ? subCode : subMsg);
        }
        String detail = subMsg == null || subMsg.isBlank()
                ? (subCode == null || subCode.isBlank() ? "未知错误" : subCode) : subMsg;
        return "支付宝网关异常：" + detail;
    }

    @Override
    public PaymentRecord mockCashierPay(Long userId, String orderNo) {
        if (properties.isRealSandbox()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前为真实沙箱模式，请前往支付宝收银台完成付款");
        }
        Orders order = requireOwnedOrder(userId, orderNo);
        log.info("本地模拟收银台确认付款: orderNo={}, amount={}", orderNo, order.getPayAmount());
        PaymentCallbackDTO callback = successCallback(order,
                BusinessNoGenerator.generate("SANDBOXTX"), order.getPayAmount());
        callback.setPayMethod("ALIPAY_MOCK");
        return paymentService.handleCallback(userId, callback);
    }

    @Override
    public Map<String, Object> modeInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("mode", properties.isRealSandbox() ? MODE_SANDBOX : MODE_LOCAL_MOCK);
        info.put("enabled", properties.isEnabled());
        info.put("appIdConfigured", properties.getAppId() != null && !properties.getAppId().isBlank());
        info.put("appId", properties.getAppId());
        info.put("pid", properties.getPid());
        info.put("gatewayUrl", properties.getGatewayUrl());
        info.put("notifyUrl", properties.getNotifyUrl());
        info.put("returnUrl", properties.getReturnUrl());
        info.put("payMode", properties.isQrPrecreate() ? "QR_PRECREATE" : "PAGE_PAY");
        info.put("buyerAccount", properties.getBuyerAccount());
        info.put("buyerPasswordTip", properties.getBuyerPasswordTip());
        return info;
    }

    private PaymentCallbackDTO successCallback(Orders order, String tradeNo, BigDecimal amount) {
        PaymentCallbackDTO dto = new PaymentCallbackDTO();
        dto.setOrderNo(order.getOrderNo());
        dto.setAmount(amount);
        dto.setTransactionNo(tradeNo == null || tradeNo.isBlank()
                ? BusinessNoGenerator.generate("ALIPAYTX") : tradeNo);
        dto.setPayStatus(1);
        dto.setPayMethod(properties.isRealSandbox() ? "ALIPAY_SANDBOX" : "ALIPAY_MOCK");
        return dto;
    }

    private AlipayClient client() {
        return new DefaultAlipayClient(properties.getGatewayUrl(), properties.getAppId(),
                properties.getPrivateKey(), "json", properties.getCharset(),
                properties.getAlipayPublicKey(), properties.getSignType());
    }

    private String buildSubject(Orders order) {
        try {
            Schedule schedule = scheduleMapper.selectById(order.getScheduleId());
            if (schedule != null) {
                Movie movie = movieMapper.selectById(schedule.getMovieId());
                if (movie != null) {
                    return properties.getSubjectPrefix() + "-" + movie.getName();
                }
            }
        } catch (Exception e) {
            log.warn("构造支付标题失败，降级使用订单号: orderNo={}", order.getOrderNo());
        }
        return properties.getSubjectPrefix() + "-" + order.getOrderNo();
    }

    private Orders requireOwnedOrder(Long userId, String orderNo) {
        Orders order = findOrder(orderNo);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在");
        }
        if (!userId.equals(order.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作他人订单");
        }
        return order;
    }

    private Orders findOrder(String orderNo) {
        return ordersMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, orderNo)
                .last("LIMIT 1"));
    }

    private PaymentRecord findSuccessPayment(String orderNo) {
        return paymentRecordMapper.selectOne(Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getOrderNo, orderNo)
                .eq(PaymentRecord::getPayStatus, 1)
                .last("LIMIT 1"));
    }

    private String joinPath(String base, String suffix) {
        return base.endsWith("/") ? base + suffix : base + "/" + suffix;
    }
}
