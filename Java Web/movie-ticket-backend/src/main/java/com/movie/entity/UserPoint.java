package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户积分账户表 user_point
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_point")
public class UserPoint extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Integer balance;

    private Integer totalEarned;

    private Integer totalUsed;

    private Integer totalExpired;

    private Integer version;
}
