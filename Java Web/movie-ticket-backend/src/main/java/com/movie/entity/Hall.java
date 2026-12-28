package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 影厅表 hall
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("hall")
public class Hall extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long cinemaId;
    private String name;
    private Integer rowCount;
    private Integer columnCount;
    private String seatType;

    /** 影厅状态：0-停用，1-启用 */
    private Integer status;
}
