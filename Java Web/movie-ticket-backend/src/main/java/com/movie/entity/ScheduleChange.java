package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 改签记录表 schedule_change
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("schedule_change")
public class ScheduleChange extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String changeNo;

    private String orderNo;

    private Long userId;

    private Long oldScheduleId;

    private Long newScheduleId;

    private String oldSeatIds;

    private String newSeatIds;

    private BigDecimal oldAmount = BigDecimal.ZERO;

    private BigDecimal newAmount = BigDecimal.ZERO;

    private BigDecimal diffAmount = BigDecimal.ZERO;

    /** 改签类型：1-平价改签，2-需补差价，3-需退款 */
    private Integer changeType;

    /** 差额处理状态：0-无需处理或待处理，1-已补差价，2-已退款 */
    private Integer payStatus;

    private Integer changeCount;

    /** 改签状态：1-成功，2-已撤销，3-失败 */
    private Integer status;

    private Long operatorId;

    private String remark;
}
