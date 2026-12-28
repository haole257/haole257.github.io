package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 收藏 / 想看列表视图（联 movie 表取展示字段）
 */
@Data
public class FavoriteVO implements Serializable {

    private Long movieId;
    private String movieName;
    private String posterUrl;
    private BigDecimal score;
    /** 上映状态：0-待上映，1-热映中，2-已下映 */
    private Integer status;
    private LocalDate releaseDate;
    private Integer duration;
    private Long categoryId;
    private Integer hot;

    /** 首次标记时间 */
    private LocalDateTime createTime;
    /** 最近一次标记（含重新收藏）时间，列表按此倒序 */
    private LocalDateTime markTime;
}
