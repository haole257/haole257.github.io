package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 影院表 cinema
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("cinema")
public class Cinema extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private String address;
    private String phone;
    private BigDecimal longitude;
    private BigDecimal latitude;

    /** 影院状态：0-停业，1-营业 */
    private Integer status;
}
