package com.movie.vo;

import com.movie.entity.Cinema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 管理端影院列表视图：在影院实体基础上追加关联统计与删除可行性
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminCinemaVO extends Cinema implements Serializable {

    /** 未删除的影厅数 */
    private Long hallCount;

    /** 未删除的排片场次数 */
    private Long scheduleCount;

    /** 是否允许逻辑删除 */
    private Boolean deletable;

    /** 不允许删除时的原因说明 */
    private String deleteLockReason;
}
