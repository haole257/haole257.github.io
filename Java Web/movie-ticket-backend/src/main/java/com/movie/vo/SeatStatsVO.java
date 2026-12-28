package com.movie.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 影厅座位模板统计视图
 */
@Data
public class SeatStatsVO implements Serializable {

    /** 座位总数 */
    private Long total = 0L;

    /** 可选座位数（status=0） */
    private Long available = 0L;

    /** 维修/不可售座位数（status=4） */
    private Long repair = 0L;

    /** 普通座数量（seat_type=0） */
    private Long normal = 0L;

    /** 情侣座数量（seat_type=1） */
    private Long couple = 0L;

    /** VIP 座数量（seat_type=2） */
    private Long vip = 0L;

    /** 同步操作将触及的未开场场次数 */
    private Long affectedScheduleCount = 0L;
}
