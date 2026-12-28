package com.movie.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 管理端单张优惠券的领取 / 使用统计
 */
@Data
public class CouponStatsVO implements Serializable {

    private Long couponId;
    private String name;
    /** 发放总量，0 表示不限量 */
    private Integer totalCount;
    /** 已领取数量 */
    private Integer receivedCount;
    /** 已核销使用数量 */
    private Long usedCount;
    /** 未使用数量（含已过期） */
    private Long unusedCount;
    /** 已过期数量 */
    private Long expiredCount;
}
