package com.movie.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 电影分类表 movie_category
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("movie_category")
public class MovieCategory extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private Integer sort;

    /** 分类状态：0-禁用，1-启用 */
    private Integer status;

    /** 关联电影数量（非表字段，管理端列表展示用） */
    @TableField(exist = false)
    private Long movieCount;
}
