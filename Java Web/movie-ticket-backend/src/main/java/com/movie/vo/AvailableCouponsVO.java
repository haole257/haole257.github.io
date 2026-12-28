package com.movie.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 下单可用券视图：可用券按优惠金额降序，不可用券附带原因
 */
@Data
public class AvailableCouponsVO implements Serializable {

    private Long scheduleId;
    private Integer seatCount;
    /** 订单原始金额（票价合计） */
    private BigDecimal originalAmount;
    /** 可用券（含预计优惠与应付金额） */
    private List<UserCouponVO> usable = new ArrayList<>();
    /** 不可用券（附不可用原因） */
    private List<UserCouponVO> unusable = new ArrayList<>();
}
