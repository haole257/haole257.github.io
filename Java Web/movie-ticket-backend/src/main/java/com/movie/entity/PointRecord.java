package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 积分流水表 point_record
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("point_record")
public class PointRecord extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 变动类型：1-获取，2-消耗，3-过期，4-退款扣回 */
    private Integer changeType;

    /** 变动积分值，获取为正，消耗/过期/扣回为负 */
    private Integer changeValue;

    private Integer balanceAfter;

    private String bizType;

    private String bizNo;

    private LocalDateTime expireTime;

    private String remark;
}
