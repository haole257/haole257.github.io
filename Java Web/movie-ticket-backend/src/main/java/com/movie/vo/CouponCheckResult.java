package com.movie.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 优惠券试算结果（CouponCalculator 纯函数输出）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CouponCheckResult implements Serializable {

    private boolean available;
    private String reason;
    private BigDecimal discount;
    private BigDecimal payAmount;

    public static CouponCheckResult unavailable(String reason) {
        return new CouponCheckResult(false, reason, BigDecimal.ZERO, null);
    }

    public static CouponCheckResult ok(BigDecimal discount, BigDecimal payAmount) {
        return new CouponCheckResult(true, null, discount, payAmount);
    }
}
