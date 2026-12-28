package com.movie.vo;

import com.movie.entity.Seat;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 座位矩阵按排分组视图
 */
@Data
public class SeatRowVO implements Serializable {

    /** 排号，从 1 开始 */
    private Integer rowNo;

    /** 排标签，如 A、B、C */
    private String rowLabel;

    /** 该排座位列表，按列号升序 */
    private List<Seat> seats = new ArrayList<>();
}
