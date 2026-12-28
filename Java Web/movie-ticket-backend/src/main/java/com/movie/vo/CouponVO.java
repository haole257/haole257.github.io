package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 领券中心 / 管理端优惠券视图（券定义 + 当前用户领取状态）
 */
@Data
public class CouponVO implements Serializable {

    private Long id;
    private String name;
    private Integer couponType;
    private BigDecimal faceValue;
    private BigDecimal discountRate;
    private BigDecimal minAmount;
    private BigDecimal maxDiscount;
    private Integer scopeType;
    private String scopeIds;
    private Integer totalCount;
    private Integer receivedCount;
    private Integer perUserLimit;
    private Integer validType;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer validDays;
    private Integer status;
    private String description;

    /** 当前用户已领取数量（管理端/未登录为 0） */
    private Integer claimedCount;
    /** 剩余可领数量，null 表示不限量 */
    private Integer remainingCount;
    /** 当前用户是否可领取 */
    private Boolean canClaim;
    /** 不可领取原因 / 领取提示 */
    private String claimHint;
}
