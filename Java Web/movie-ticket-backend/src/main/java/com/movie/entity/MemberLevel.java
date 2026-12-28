package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 会员等级表 member_level
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("member_level")
public class MemberLevel extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 等级编码：NORMAL/SILVER/GOLD/DIAMOND */
    private String code;

    private String name;

    private Integer levelValue;

    private Integer minGrowth;

    private BigDecimal minAmount;

    private Integer minOrders;

    /** 购票折扣，10.00 表示不打折，8.50 表示 8.5 折 */
    private BigDecimal discountRate;

    private BigDecimal pointRate;

    /** 是否减免退票手续费：0-否，1-是 */
    private Integer refundFeeWaive;

    /** 是否享优先购票：0-否，1-是 */
    private Integer priorityBooking;

    private String benefits;

    private String iconUrl;

    private Integer sort;

    private Integer status;
}
