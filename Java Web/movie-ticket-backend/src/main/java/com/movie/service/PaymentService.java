package com.movie.service;

import com.movie.dto.MockPayDTO;
import com.movie.dto.PaymentCallbackDTO;
import com.movie.entity.PaymentRecord;

/**
 * 模拟支付与支付回调服务（支持幂等）
 */
public interface PaymentService {

    PaymentRecord mockPay(Long userId, MockPayDTO dto);

    PaymentRecord handleCallback(Long userId, PaymentCallbackDTO dto);
}
