package com.movie.query;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端影厅分页筛选查询参数
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class HallQuery extends PageQuery {

    private Long cinemaId;

    /** 影厅名称模糊搜索关键字 */
    private String name;

    /** 影厅状态：0-停用，1-启用 */
    private Integer status;

    /** 影厅类型：普通厅、IMAX厅、VIP厅等 */
    private String seatType;

    /** 排序字段：id、name、seatCount、createTime */
    private String sortBy = "id";

    /** 是否升序 */
    private boolean ascending = true;
}
