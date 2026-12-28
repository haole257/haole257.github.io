package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 场次座位状态表 schedule_seat（按场次隔离座位，乐观锁防超卖）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("schedule_seat")
public class ScheduleSeat extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long scheduleId;
    private Long hallId;
    private Long seatId;
    private String seatCode;

    /** 座位状态：0-可选，1-已锁定，2-已售出，3-已退票，4-维修或不可售 */
    private Integer status;

    private Long lockUserId;
    private LocalDateTime lockExpireTime;
    private Long orderId;

    /** 乐观锁版本号 */
    private Integer version;
}
