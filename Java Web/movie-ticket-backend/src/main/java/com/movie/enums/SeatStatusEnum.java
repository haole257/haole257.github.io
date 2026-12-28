package com.movie.enums;

import lombok.Getter;

/**
 * 座位状态枚举（seat.status / schedule_seat.status 共用）
 */
@Getter
public enum SeatStatusEnum {

    AVAILABLE(0, "可选"),
    LOCKED(1, "已锁定"),
    SOLD(2, "已售出"),
    REFUNDED(3, "已退票"),
    DISABLED(4, "维修或不可售");

    private final int code;
    private final String desc;

    SeatStatusEnum(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static boolean isSelectable(int status) {
        return status == AVAILABLE.getCode();
    }
}
