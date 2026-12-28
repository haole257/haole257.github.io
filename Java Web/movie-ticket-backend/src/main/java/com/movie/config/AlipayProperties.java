package com.movie.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 支付宝沙箱（当面付扫码 / 电脑网站支付）配置
 *
 * <p>沙箱控制台：https://open.alipay.com/develop/sandbox/app
 * 需要自行领取 APPID、生成 RSA2 应用私钥、上传应用公钥后获取支付宝公钥。
 * 三项密钥任一为空时自动降级为「本地模拟收银台」模式，保证系统无需密钥也能完整演示。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "alipay")
public class AlipayProperties {

    /** 是否启用真实支付宝沙箱；需同时配齐 app-id / private-key / alipay-public-key */
    private boolean enabled = false;

    /** 沙箱应用 APPID */
    private String appId = "";

    /** 绑定的商家账号 PID（沙箱账号，仅用于展示/核对，加签不依赖此项） */
    private String pid = "";

    /** 应用私钥（PKCS8，RSA2），用于请求签名 */
    private String privateKey = "";

    /** 支付宝公钥，用于异步通知验签 */
    private String alipayPublicKey = "";

    /** 沙箱网关（旧网关 https://openapi.alipaydev.com/gateway.do 亦可） */
    private String gatewayUrl = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";

    /** 异步通知地址，必须公网可达；本地开发可用内网穿透，或用主动查询接口补偿 */
    private String notifyUrl = "http://127.0.0.1:8080/api/payments/alipay/notify";

    /** 同步返回地址（支付完成后跳回前端） */
    private String returnUrl = "http://127.0.0.1/orders";

    private String signType = "RSA2";

    private String charset = "UTF-8";

    /** 订单标题前缀 */
    private String subjectPrefix = "烧冻鸡翅观影-电影票";

    /** 支付模式：QR_PRECREATE-当面付扫码（默认，站内弹窗二维码）；PAGE_PAY-电脑网站支付（兼容降级，跳转外部收银台） */
    private String payMode = "QR_PRECREATE";

    /** 沙箱买家账号，仅用于站内扫码弹窗的演示提示，不参与加签/验签 */
    private String buyerAccount = "";

    /** 沙箱买家支付密码提示，仅用于站内扫码弹窗的演示提示 */
    private String buyerPasswordTip = "";

    /** 是否使用当面付扫码（默认 true）；沙箱应用未开通「当面付」时可配置为 PAGE_PAY 降级 */
    public boolean isQrPrecreate() {
        return !"PAGE_PAY".equalsIgnoreCase(payMode);
    }

    /** 真实沙箱模式：开关打开且三项密钥齐备 */
    public boolean isRealSandbox() {
        return enabled
                && appId != null && !appId.isBlank()
                && privateKey != null && !privateKey.isBlank()
                && alipayPublicKey != null && !alipayPublicKey.isBlank();
    }
}
