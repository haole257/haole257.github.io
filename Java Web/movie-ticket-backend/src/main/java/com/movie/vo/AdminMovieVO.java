package com.movie.vo;

import com.movie.entity.Movie;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 管理端电影列表视图：在电影实体基础上追加分类名称、关联统计与删除可行性
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminMovieVO extends Movie implements Serializable {

    private String categoryName;

    /** 未删除的关联场次数 */
    private Long scheduleCount;

    /** 未删除的收藏数 */
    private Long favoriteCount;

    /** 未删除的想看数 */
    private Long wishCount;

    /** 未删除的评价数 */
    private Long reviewCount;

    /** 是否允许逻辑删除 */
    private Boolean deletable;

    /** 不允许删除时的原因说明 */
    private String deleteLockReason;
}
