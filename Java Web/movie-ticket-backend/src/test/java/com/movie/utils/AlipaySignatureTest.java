package com.movie.utils;

import com.alipay.api.internal.util.AlipaySignature;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 支付宝异步通知 RSA2 验签逻辑测试：
 * 用真实生成的 RSA 密钥对模拟「支付宝签名 -> 商户验签」，并验证篡改金额后验签失败。
 */
class AlipaySignatureTest {

    @Test
    void rsa2SignShouldPassAndTamperedParamsShouldBeRejected() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        String privateKey = Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
        String publicKey = Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());

        Map<String, String> params = new LinkedHashMap<>();
        params.put("app_id", "2021000000000001");
        params.put("out_trade_no", "MT202612231350016189");
        params.put("total_amount", "90.00");
        params.put("trade_no", "2026122322001400000001");
        params.put("trade_status", "TRADE_SUCCESS");

        String sign = AlipaySignature.rsaSign(
                AlipaySignature.getSignContent(params), privateKey, "UTF-8", "RSA2");
        params.put("sign_type", "RSA2");
        params.put("sign", sign);

        // 注意：rsaCheckV1 会就地移除 map 中的 sign，因此每次验签都传入独立副本
        assertTrue(AlipaySignature.rsaCheckV1(new LinkedHashMap<>(params), publicKey, "UTF-8", "RSA2"),
                "合法 RSA2 签名应验签通过");

        Map<String, String> tampered = new LinkedHashMap<>(params);
        tampered.put("total_amount", "0.01");
        boolean tamperedVerified;
        try {
            tamperedVerified = AlipaySignature.rsaCheckV1(tampered, publicKey, "UTF-8", "RSA2");
        } catch (Exception e) {
            // SDK 对异常签名可能抛 AlipayApiException，同样视为拒绝
            tamperedVerified = false;
        }
        assertFalse(tamperedVerified, "篡改金额后应验签失败");
    }
}
