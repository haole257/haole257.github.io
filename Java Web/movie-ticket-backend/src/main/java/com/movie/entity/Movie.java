package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 电影表 movie
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("movie")
public class Movie extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private String originalName;
    private Long categoryId;
    private String director;
    private String actors;
    private Integer duration;
    private String language;
    private String region;
    private LocalDate releaseDate;
    private String posterUrl;
    private String description;
    private BigDecimal score;

    /** 上映状态：0-待上映，1-热映中，2-已下映 */
    private Integer status;

    /** 是否热门：0-否，1-是 */
    private Integer hot;
}
