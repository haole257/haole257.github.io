package com.movie.enums;

import lombok.Getter;

/**
 * 场次状态枚举
 */
@Getter
public enum ScheduleStatusEnum {

    SELLING(1, "售票中"),
    STARTED(2, "已开场（停止售票）"),
    ENDED(3, "已结束"),
    CANCELLED(4, "已取消");

    private final int code;
    private final String desc;

    ScheduleStatusEnum(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
