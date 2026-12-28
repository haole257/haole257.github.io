package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 排片场次表 schedule
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("schedule")
public class Schedule extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long movieId;
    private Long cinemaId;
    private Long hallId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BigDecimal price;

    /** 场次状态：1-售票中，2-已开场（停止售票），3-已结束，4-已取消 */
    private Integer status;

    /** 场次类型：1-普通场，2-首映场，3-IMAX，4-特惠场（V2 扩展） */
    private Integer scheduleType;

    /** 语言版本，如普通话原声、英语原声（V2 扩展） */
    private String languageVersion;

    /** 是否可退票：0-否，1-是（V2 扩展） */
    private Integer refundable;

    /** 是否可改签：0-否，1-是（V2 扩展） */
    private Integer changeable;

    /** 售票状态：1-售票中，2-停售，3-售罄（V2 扩展） */
    private Integer saleStatus;
}
