package com.movie.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 管理端影厅座位概览视图：在 A2 影厅列表基础上追加维修座位数与矩阵完整度
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SeatHallVO extends AdminHallVO implements Serializable {

    /** 维修/不可售座位数 */
    private Long repairCount = 0L;

    /** 实际座位数是否与 hall.row_count × column_count 一致 */
    private Boolean matrixComplete = false;

    /** 重置矩阵的阻断原因（为空表示可重置） */
    private String resetLockReason;
}
