package com.movie.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端新增/编辑排片场次请求参数
 */
@Data
public class ScheduleSaveDTO implements Serializable {

    @NotNull(message = "请选择电影")
    private Long movieId;

    @NotNull(message = "请选择影院")
    private Long cinemaId;

    @NotNull(message = "请选择影厅")
    private Long hallId;

    @NotNull(message = "请选择开场时间")
    private LocalDateTime startTime;

    /** 结束时间可留空，按影片时长 + 15 分钟散场时间自动推算 */
    private LocalDateTime endTime;

    @NotNull(message = "请填写场次票价")
    @DecimalMin(value = "0.01", message = "场次票价必须大于 0")
    @Digits(integer = 8, fraction = 2, message = "票价最多保留 2 位小数")
    private BigDecimal price;

    @Min(value = 1, message = "场次类型不合法")
    @Max(value = 4, message = "场次类型不合法")
    private Integer scheduleType;

    @Size(max = 50, message = "语言版本不能超过 50 个字符")
    private String languageVersion;

    @Min(value = 0, message = "是否可退票不合法")
    @Max(value = 1, message = "是否可退票不合法")
    private Integer refundable;

    @Min(value = 0, message = "是否可改签不合法")
    @Max(value = 1, message = "是否可改签不合法")
    private Integer changeable;

    @Min(value = 1, message = "售票状态不合法")
    @Max(value = 3, message = "售票状态不合法")
    private Integer saleStatus;

    /** 操作说明，写入操作日志 */
    @Size(max = 200, message = "备注说明不能超过 200 个字符")
    private String reason;
}
