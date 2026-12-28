package com.movie.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 管理端排片列表视图：在公开场次视图基础上追加订单数、占用座位与可编辑性标记
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminScheduleVO extends ScheduleVO implements Serializable {

    /** 未取消订单数 */
    private Long orderCount;

    /** 已锁定/已售出/已退票座位数 */
    private Integer occupiedSeats;

    /** 已售出座位数 */
    private Integer soldSeats;

    /** 影片/影院/影厅/开场时间等核心字段是否可修改 */
    private Boolean coreEditable;

    /** 核心字段不可修改时的原因说明 */
    private String coreLockReason;
}
