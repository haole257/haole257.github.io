package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 场次座位矩阵视图
 */
@Data
public class SeatMapVO implements Serializable {

    private Long scheduleId;
    private Long hallId;
    private String hallName;
    private String cinemaName;
    private String movieName;
    private Integer rowCount;
    private Integer columnCount;
    private BigDecimal price;
    private List<SeatVO> seats;
}
