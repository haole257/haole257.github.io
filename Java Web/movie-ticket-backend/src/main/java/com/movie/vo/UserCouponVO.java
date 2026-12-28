package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户券包 / 下单可用券视图（用户券 + 券定义）
 * 券包列表不填可用性字段；下单可用券接口由 CouponCalculator 动态填充
 */
@Data
public class UserCouponVO implements Serializable {

    /** 用户券 ID（下单时传 userCouponId） */
    private Long id;
    private Long couponId;
    private String couponNo;
    /** 券状态：0-未使用，1-已使用，2-已过期，3-已作废 */
    private Integer status;
    private String orderNo;
    private LocalDateTime receiveTime;
    private LocalDateTime useTime;
    private LocalDateTime expireTime;

    // ---- 券定义字段 ----
    private String name;
    private Integer couponType;
    private BigDecimal faceValue;
    private BigDecimal discountRate;
    private BigDecimal minAmount;
    private BigDecimal maxDiscount;
    private Integer scopeType;
    private String scopeIds;
    private String description;
    private Integer validType;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 券定义状态（内部试算用，对应 coupon.status） */
    private Integer couponStatus;
    /** 领取后有效天数（内部试算用） */
    private Integer validDays;

    // ---- 下单可用性（仅 /api/coupons/available 返回） ----
    private Boolean available;
    private String unavailableReason;
    private BigDecimal discount;
    private BigDecimal payAmount;
}
