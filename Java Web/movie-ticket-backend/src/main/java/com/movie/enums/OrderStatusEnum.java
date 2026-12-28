package com.movie.enums;

import lombok.Getter;

/**
 * 订单状态枚举
 */
@Getter
public enum OrderStatusEnum {

    PENDING_PAY(1, "待支付"),
    PAID(2, "已支付"),
    CANCELLED(3, "已取消"),
    REFUNDED(4, "已退票"),
    FINISHED(5, "已完成");

    private final int code;
    private final String desc;

    OrderStatusEnum(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
