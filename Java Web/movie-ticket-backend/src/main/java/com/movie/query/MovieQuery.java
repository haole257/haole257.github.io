package com.movie.query;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 电影分页筛选查询参数
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MovieQuery extends PageQuery {

    /** 电影名称模糊搜索关键字 */
    private String name;

    private Long categoryId;

    /** 上映状态：0-待上映，1-热映中，2-已下映 */
    private Integer status;

    /** 最低评分 */
    private BigDecimal minScore;

    private LocalDate releaseStartDate;
    private LocalDate releaseEndDate;

    /** 排序字段：score、releaseDate、hot、createTime */
    private String sortBy = "score";

    /** 是否升序，默认降序 */
    private boolean ascending = false;
}
