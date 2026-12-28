package com.movie.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 管理端场次状态调整参数：二选一
 * saleStatus：1-恢复售票，2-停售；status：4-取消场次
 */
@Data
public class ScheduleStatusDTO implements Serializable {

    @Min(value = 1, message = "售票状态不合法")
    @Max(value = 3, message = "售票状态不合法")
    private Integer saleStatus;

    @Min(value = 1, message = "场次状态不合法")
    @Max(value = 4, message = "场次状态不合法")
    private Integer status;

    private String reason;
}
