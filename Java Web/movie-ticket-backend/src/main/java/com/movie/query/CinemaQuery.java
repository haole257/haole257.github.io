package com.movie.query;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端影院分页筛选查询参数
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CinemaQuery extends PageQuery {

    /** 影院名称模糊搜索关键字 */
    private String name;

    /** 影院状态：0-停业，1-营业 */
    private Integer status;

    /** 排序字段：id、name、createTime */
    private String sortBy = "id";

    /** 是否升序，默认按 id 升序 */
    private boolean ascending = true;
}
