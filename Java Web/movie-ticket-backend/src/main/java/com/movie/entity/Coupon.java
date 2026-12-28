package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券定义表 coupon
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("coupon")
public class Coupon extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** 券类型：1-满减券，2-折扣券，3-代金券，4-限时券 */
    private Integer couponType;

    /** 券面值 / 满减金额 / 代金抵扣金额（元） */
    private BigDecimal faceValue;

    /** 折扣率，8.50 表示 8.5 折，仅折扣券使用 */
    private BigDecimal discountRate;

    /** 使用门槛：订单原始金额达到该值方可使用（元） */
    private BigDecimal minAmount;

    /** 折扣券最高优惠金额上限（元） */
    private BigDecimal maxDiscount;

    /** 适用范围：1-全场通用，2-指定电影，3-指定影院，4-指定场次 */
    private Integer scopeType;

    /** 适用范围 ID 列表，逗号分隔，全场通用时为空 */
    private String scopeIds;

    /** 发放总量，0 表示不限量 */
    private Integer totalCount;

    /** 已领取数量，条件更新防并发超发 */
    private Integer receivedCount;

    /** 每用户领取上限 */
    private Integer perUserLimit;

    /** 有效期类型：1-固定起止时间，2-领取后 N 天内有效 */
    private Integer validType;

    /** 有效期开始时间或领取开放时间 */
    private LocalDateTime startTime;

    /** 有效期结束时间或领取截止时间 */
    private LocalDateTime endTime;

    /** 领取后有效天数，validType=2 时生效 */
    private Integer validDays;

    /** 券状态：0-草稿，1-发放中，2-已停发，3-已结束 */
    private Integer status;

    /** 使用说明 */
    private String description;
}
