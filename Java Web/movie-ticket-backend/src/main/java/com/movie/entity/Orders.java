package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单主表 orders
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("orders")
public class Orders extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;
    private Long userId;
    private Long scheduleId;
    private BigDecimal totalAmount;
    private BigDecimal payAmount;
    private BigDecimal refundAmount;

    /** 订单原始金额（优惠前），单位：元 */
    private BigDecimal originalAmount;
    /** 使用的优惠券定义 ID */
    private Long couponId;
    /** 使用的用户券 ID */
    private Long userCouponId;
    /** 优惠券优惠金额，单位：元 */
    private BigDecimal discountAmount;
    /** 会员等级折扣减免金额，单位：元（后续会员批次使用） */
    private BigDecimal memberDiscount;
    /** 积分抵扣金额，单位：元（后续积分批次使用） */
    private BigDecimal pointDeduct;
    /** 本单消耗积分数 */
    private Integer pointUsed;
    /** 累计改签次数 */
    private Integer changeCount;
    /** 退票手续费，单位：元 */
    private BigDecimal refundFee;

    /** 订单状态：1-待支付，2-已支付，3-已取消，4-已退票，5-已完成 */
    private Integer orderStatus;

    /** 支付状态：0-未支付，1-已支付，2-已退款，3-部分退款 */
    private Integer payStatus;

    private LocalDateTime payTime;
    private LocalDateTime cancelTime;
    private LocalDateTime expireTime;
    private LocalDateTime refundTime;
    private String remark;
}
