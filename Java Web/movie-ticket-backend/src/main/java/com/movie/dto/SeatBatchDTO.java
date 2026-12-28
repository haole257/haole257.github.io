package com.movie.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端批量座位维护请求参数
 *
 * 选择范围三选一（互斥且必填其一）：
 * 1) seatIds：按座位 ID 列表；
 * 2) rowNo：按整排；
 * 3) typeScope：按当前座位类型（0-普通，1-情侣，2-VIP）。
 *
 * 变更动作二选一（互斥且必填其一）：
 * 1) status：目标模板状态（0-可选，4-维修不可售）；
 * 2) seatType：目标座位类型（0-普通，1-情侣，2-VIP）。
 */
@Data
public class SeatBatchDTO implements Serializable {

    @NotNull(message = "请选择影厅")
    private Long hallId;

    /** 范围一：指定座位 ID 列表 */
    private List<Long> seatIds;

    /** 范围二：指定排号（从 1 开始） */
    private Integer rowNo;

    /** 范围三：按当前座位类型筛选（0-普通，1-情侣，2-VIP） */
    private Integer typeScope;

    /** 目标模板状态：0-可选，4-维修不可售 */
    private Integer status;

    /** 目标座位类型：0-普通，1-情侣，2-VIP */
    private Integer seatType;

    /** 变更状态时是否同步到现有未开场场次的空闲座位，默认 true */
    private Boolean syncSchedule = true;

    private int scopeCount() {
        return (seatIds != null && !seatIds.isEmpty() ? 1 : 0)
                + (rowNo != null ? 1 : 0)
                + (typeScope != null ? 1 : 0);
    }

    private int actionCount() {
        return (status != null ? 1 : 0) + (seatType != null ? 1 : 0);
    }

    @AssertTrue(message = "座位选择范围必须且只能指定 seatIds、rowNo、typeScope 之一，且取值合法")
    public boolean isScopeValid() {
        if (scopeCount() != 1) {
            return false;
        }
        if (rowNo != null && (rowNo < 1 || rowNo > 26)) {
            return false;
        }
        if (typeScope != null && !List.of(0, 1, 2).contains(typeScope)) {
            return false;
        }
        if (seatIds != null && seatIds.size() > 500) {
            return false;
        }
        return true;
    }

    @AssertTrue(message = "必须且只能指定目标状态（0/4）或座位类型（0/1/2）之一")
    public boolean isActionValid() {
        if (actionCount() != 1) {
            return false;
        }
        return status != null
                ? List.of(0, 4).contains(status)
                : List.of(0, 1, 2).contains(seatType);
    }
}
