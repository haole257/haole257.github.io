package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 座位表 seat
 * 说明：seat.status 表示座位物理/默认可售状态；每个场次的实际状态以 schedule_seat 为准。
 * A2 新增影厅时生成矩阵，A3 座位管理直接复用本实体与 Mapper。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("seat")
public class Seat extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long hallId;

    /** 排号，从 1 开始 */
    private Integer rowNo;

    /** 列号，从 1 开始 */
    private Integer columnNo;

    /** 座位编号，如 A01 表示第 1 排 1 座 */
    private String seatCode;

    /** 座位类型：0-普通座，1-情侣座，2-VIP座 */
    private Integer seatType;

    /** 座位状态：0-可选，1-已锁定，2-已售出，3-已退票，4-维修或不可售 */
    private Integer status;
}
