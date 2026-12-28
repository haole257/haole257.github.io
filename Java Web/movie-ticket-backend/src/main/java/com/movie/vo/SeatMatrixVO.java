package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 管理端影厅座位矩阵视图
 */
@Data
public class SeatMatrixVO implements Serializable {

    private Long hallId;

    private String cinemaName;

    private String hallName;

    /** 影厅配置排数 */
    private Integer rowCount;

    /** 影厅配置每排座位数 */
    private Integer columnCount;

    /** 影厅类型：普通厅 / VIP厅 等 */
    private String seatType;

    /** 结构字段是否锁定（A2 口径） */
    private Boolean structureLocked;

    /** 座位统计 */
    private SeatStatsVO stats;

    /** 按排分组的座位矩阵 */
    private List<SeatRowVO> rows = new ArrayList<>();
}
