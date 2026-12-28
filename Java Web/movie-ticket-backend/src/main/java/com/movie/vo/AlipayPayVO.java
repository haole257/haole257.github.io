package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 发起支付返回结果
 */
@Data
public class AlipayPayVO implements Serializable {

    /** ALIPAY_SANDBOX-真实沙箱收银台；LOCAL_MOCK-本地模拟收银台；ALREADY_PAID-已支付幂等返回 */
    private String mode;

    private String orderNo;

    private BigDecimal amount;

    private String subject;

    /** 真实沙箱：已签名的收银台跳转地址 */
    private String payUrl;

    /** 真实沙箱：SDK 生成的自动提交表单 HTML（payUrl 不可用时使用） */
    private String payForm;

    /** 本地模拟收银台：前端路由地址（兼容字段，站内扫码模式下不再用于跳转） */
    private String cashierUrl;

    /** 站内扫码支付：二维码内容（真实沙箱为 alipay.trade.precreate 返回的 qr_code；本地模拟为约定格式的字符串） */
    private String qrCode;

    /** ALIPAY_QR-真实沙箱当面付二维码；LOCAL_QR-本地模拟二维码；PAGE_PAY-兼容降级的电脑网站支付跳转 */
    private String qrMode;

    /** 沙箱买家账号提示，未配置时为空，前端自动隐藏 */
    private String buyerAccount;

    /** 沙箱买家支付密码提示，未配置时为空，前端自动隐藏 */
    private String buyerPasswordTip;

    private String gatewayUrl;

    private String notifyUrl;

    private String tips;
}
