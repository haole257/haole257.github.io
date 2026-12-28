package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 单个座位在指定场次中的状态视图
 */
@Data
public class SeatVO implements Serializable {

    private Long seatId;
    private String seatCode;
    private Integer rowNo;
    private Integer columnNo;

    /** 座位类型：0-普通座，1-情侣座，2-VIP座 */
    private Integer seatType;

    /** 座位状态：0-可选，1-已锁定，2-已售出，3-已退票，4-维修或不可售 */
    private Integer status;

    private LocalDateTime lockExpireTime;
}
