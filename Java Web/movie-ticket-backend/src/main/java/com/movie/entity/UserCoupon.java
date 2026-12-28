package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 用户优惠券表 user_coupon（券包）
 * 状态流转：0-未使用 -> 1-已使用；取消/超时退回时置回 0 并清空订单号与使用时间
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_coupon")
public class UserCoupon extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long couponId;

    /** 用户券唯一编号，核销凭据 */
    private String couponNo;

    /** 券状态：0-未使用，1-已使用，2-已过期，3-已作废 */
    private Integer status;

    /** 使用订单号 */
    private String orderNo;

    private LocalDateTime receiveTime;
    private LocalDateTime useTime;
    private LocalDateTime expireTime;
}
