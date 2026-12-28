package com.movie.service;

import com.movie.dto.AlipayPayDTO;
import com.movie.entity.PaymentRecord;
import com.movie.vo.AlipayPayVO;

import java.util.Map;

/**
 * 支付宝沙箱支付服务（当面付扫码 / 电脑网站支付）
 *
 * <p>三模式：配置齐备时对接 openapi-sandbox 生成站内扫码二维码（alipay.trade.precreate），
 * pay-mode=PAGE_PAY 时降级为跳转收银台，未配置密钥时降级为本地模拟二维码。
 * 三种模式最终都复用 PaymentService#handleCallback 完成幂等出票，保证不重复出票。</p>
 */
public interface AlipayService {

    /** 创建支付：返回收银台地址/表单，或本地模拟收银台路由 */
    AlipayPayVO createPayment(Long userId, AlipayPayDTO dto);

    /** 支付宝异步通知：验签 + 校验 app_id/金额/交易状态 + 幂等出票，返回 success / fail */
    String handleNotify(Map<String, String> params);

    /** 主动查询交易状态（alipay.trade.query），成功时补偿出票，解决本地无公网回调问题 */
    Map<String, Object> queryPayment(Long userId, String orderNo);

    /** 本地模拟收银台「确认付款」 */
    PaymentRecord mockCashierPay(Long userId, String orderNo);

    /** 当前支付模式信息，供前端展示 */
    Map<String, Object> modeInfo();
}
