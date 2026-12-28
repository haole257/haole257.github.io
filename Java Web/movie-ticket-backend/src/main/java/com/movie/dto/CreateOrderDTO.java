package com.movie.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 创建订单请求参数
 */
@Data
public class CreateOrderDTO implements Serializable {

    @NotNull(message = "场次不能为空")
    private Long scheduleId;

    @NotEmpty(message = "请至少选择一个座位")
    @Size(max = 6, message = "单笔订单最多购买 6 张票")
    private List<Long> seatIds;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;

    /** 选用的用户优惠券 ID（可选，不传则原价下单） */
    private Long userCouponId;
}
