package com.movie.vo;

import com.movie.entity.Hall;
import com.movie.entity.Seat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端影厅列表视图：在影厅实体基础上追加关联统计、结构锁定与删除可行性。
 * seats 仅在详情接口中填充（座位矩阵只读预览），分页列表不加载以避免放大响应体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminHallVO extends Hall implements Serializable {

    private String cinemaName;

    /** 未删除的座位数 */
    private Long seatCount;

    /** 未删除的排片场次数 */
    private Long scheduleCount;

    /** 未删除的场次座位数 */
    private Long scheduleSeatCount;

    /** 是否锁定结构字段（cinemaId / rowCount / columnCount） */
    private Boolean structureLocked;

    /** 是否允许删除（物理删除并清理从属座位） */
    private Boolean deletable;

    /** 不允许删除或结构锁定时的原因说明 */
    private String deleteLockReason;

    /** 座位矩阵只读预览（仅详情接口返回） */
    private List<Seat> seats;
}
