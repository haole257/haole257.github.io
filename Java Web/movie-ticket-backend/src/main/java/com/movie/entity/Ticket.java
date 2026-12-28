package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 电子票表 ticket
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ticket")
public class Ticket extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String ticketNo;
    private Long orderId;
    private Long orderItemId;
    private Long userId;
    private Long scheduleId;
    private Long seatId;
    private String seatCode;
    private String qrCode;

    /** 电子票状态：0-待出票，1-有效，2-已检票，3-已退票，4-已过期 */
    private Integer ticketStatus;

    private LocalDateTime checkTime;
}
