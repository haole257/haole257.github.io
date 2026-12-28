package com.movie.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 管理端单座状态切换请求参数
 * seat.status 是模板状态，只允许 0-可选 与 4-维修不可售 之间切换；
 * 1/2/3 属于 schedule_seat 运行时状态，禁止写入模板表。
 */
@Data
public class SeatStatusDTO implements Serializable {

    /** 目标模板状态：0-可选，4-维修不可售 */
    @NotNull(message = "请选择目标座位状态")
    private Integer status;

    /** 是否同步到现有未开场场次的空闲座位，默认 true */
    private Boolean syncSchedule = true;

    @AssertTrue(message = "座位模板状态仅允许 0-可选 或 4-维修不可售")
    public boolean isStatusValid() {
        return Integer.valueOf(0).equals(status) || Integer.valueOf(4).equals(status);
    }
}
